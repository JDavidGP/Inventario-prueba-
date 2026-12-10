package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.arbitrary
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.long
import io.kotest.property.checkAll
import kotlin.random.Random

/** Propiedades del motor que la sincronización entre tablets necesita (E3-7). */
class InventoryEnginePropertyTest : FunSpec({

    val devices = listOf(DeviceId("a"), DeviceId("b"), DeviceId("c"))

    val movementsArb: Arb<List<Movement>> = arbitrary { rs ->
        val count = Arb.int(0..40).bind()
        val seqByDevice = devices.associateWith { 0L }.toMutableMap()
        List(count) {
            val device = devices[rs.random.nextInt(devices.size)]
            val seq = seqByDevice.getValue(device) + 1
            seqByDevice[device] = seq
            val at = Arb.long(0L..1_000L).bind()
            when (rs.random.nextInt(3)) {
                0 -> movement(
                    MovementType.IN, MovementReason.PURCHASE,
                    Quantity(Arb.long(1L..50_000L).bind()), Money(Arb.long(0L..100_000L).bind()), null, at, device, seq,
                )
                1 -> movement(
                    MovementType.OUT, MovementReason.SALE,
                    Quantity(-Arb.long(1L..50_000L).bind()), null, Money(0), at, device, seq,
                )
                else -> movement(
                    MovementType.ADJ, MovementReason.COUNT,
                    Quantity(Arb.long(-5_000L..5_000L).bind().takeIf { it != 0L } ?: 1L), null, null, at, device, seq,
                )
            }
        }
    }

    test("el orden de llegada no cambia el stock final") {
        checkAll(movementsArb, Arb.long()) { movements, seed ->
            val shuffled = movements.shuffled(Random(seed))
            InventoryEngine.stockOf(shuffled) shouldBe InventoryEngine.stockOf(movements)
        }
    }

    test("replay da el mismo estado (stock y costo promedio) sin importar el orden de llegada") {
        checkAll(movementsArb, Arb.long()) { movements, seed ->
            InventoryEngine.replay(movements.shuffled(Random(seed))) shouldBe InventoryEngine.replay(movements)
        }
    }

    test("recibir dos veces el mismo lote y deduplicar por (tablet, secuencia) no cambia el resultado") {
        checkAll(movementsArb) { movements ->
            val received = (movements + movements).distinctBy { it.deviceId to it.deviceSeq }
            InventoryEngine.replay(received) shouldBe InventoryEngine.replay(movements)
        }
    }

    test("el cálculo incremental en orden canónico coincide con replay") {
        checkAll(movementsArb) { movements ->
            val incremental = movements.sortedWith(InventoryEngine.canonicalOrder)
                .fold(StockState.EMPTY, InventoryEngine::applyMovement)
            incremental shouldBe InventoryEngine.replay(movements)
        }
    }

    test("el costo promedio queda entre el mínimo y el máximo de los costos de entrada") {
        checkAll(Arb.list(Arb.long(0L..100_000L), 1..20), Arb.list(Arb.long(1L..10_000L), 20..20)) { costs, qtys ->
            val entries = costs.mapIndexed { i, cost ->
                movement(MovementType.IN, MovementReason.PURCHASE, Quantity(qtys[i]), Money(cost), null, i.toLong(), devices[0], i + 1L)
            }
            val avg = InventoryEngine.replay(entries).averageCost.cents
            (avg in costs.min()..costs.max()) shouldBe true
        }
    }

    test("ajustar al conteo físico deja el stock igual al conteo") {
        checkAll(Arb.long(-100_000L..100_000L), Arb.long(0L..100_000L)) { current, counted ->
            val delta = InventoryEngine.adjustmentFor(Quantity(counted), Quantity(current))
            (Quantity(current) + (delta ?: Quantity.ZERO)) shouldBe Quantity(counted)
        }
    }
})
