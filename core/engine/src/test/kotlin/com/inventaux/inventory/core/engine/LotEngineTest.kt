package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val DAY = 86_400_000L

private var seq = 1000L

private fun receive(units: Long, at: Long, deliveredOn: Long? = null, cost: Long = 1_000, to: StockLocation = StockLocation.STORAGE) =
    entry(units, cost, at = at, seq = ++seq).copy(location = to, deliveredOn = deliveredOn)

private fun move(units: Long, at: Long, to: StockLocation) =
    movement(MovementType.TRANSFER, MovementReason.RELOCATE, Quantity.units(units), null, null, at, TABLET_A, ++seq).copy(location = to)

private fun sell(units: Long, at: Long, from: StockLocation = StockLocation.DISPLAY) =
    sale(units, priceCents = 2_000, at = at, seq = ++seq).copy(location = from)

private fun correct(original: Movement, at: Long): Movement {
    val type = if (original.type == MovementType.TRANSFER) MovementType.TRANSFER else MovementType.ADJ
    val quantity = if (type == MovementType.TRANSFER) original.quantity else -original.quantity
    val location = if (type == MovementType.TRANSFER) {
        if (original.location == StockLocation.DISPLAY) StockLocation.STORAGE else StockLocation.DISPLAY
    } else {
        original.location
    }
    return movement(type, MovementReason.CORRECTION, quantity, null, null, at, TABLET_A, ++seq)
        .copy(correctsId = original.id, location = location)
}

class LotEngineTest : FunSpec({

    test("una entrada crea un lote en el almacén con su fecha de entrega") {
        val ledger = LotEngine.replay(listOf(receive(10, at = 5 * DAY, deliveredOn = 2 * DAY)))
        ledger.lots.size shouldBe 1
        val lot = ledger.lots.single()
        lot.deliveredOn shouldBe 2 * DAY
        lot.storage shouldBe Quantity.units(10)
        lot.display shouldBe Quantity.ZERO
        lot.displayedSince shouldBe null
    }

    test("sin fecha de entrega se usa la fecha del movimiento") {
        LotEngine.replay(listOf(receive(1, at = 7 * DAY))).lots.single().deliveredOn shouldBe 7 * DAY
    }

    test("un traslado mueve a exhibición y marca desde cuándo se exhibe, sin cambiar el total") {
        val movements = listOf(receive(10, at = DAY), move(4, at = 3 * DAY, to = StockLocation.DISPLAY))
        val ledger = LotEngine.replay(movements)
        ledger.quantityAt(StockLocation.STORAGE) shouldBe Quantity.units(6)
        ledger.quantityAt(StockLocation.DISPLAY) shouldBe Quantity.units(4)
        ledger.lots.single().displayedSince shouldBe 3 * DAY
        InventoryEngine.stockOf(movements) shouldBe Quantity.units(10)
    }

    test("las ventas descuentan de exhibición, del lote más antiguo primero") {
        val a = receive(5, at = DAY)
        val b = receive(5, at = 2 * DAY)
        val ledger = LotEngine.replay(
            listOf(
                a, b,
                move(5, at = 3 * DAY, to = StockLocation.DISPLAY), // PEPS: pasa el lote a
                move(5, at = 3 * DAY + 1, to = StockLocation.DISPLAY), // y luego el b
                sell(7, at = 4 * DAY),
            ),
        )
        val (first, second) = ledger.lots
        first.remaining shouldBe Quantity.ZERO
        first.sold shouldBe Quantity.units(5)
        first.soldOutAt shouldBe 4 * DAY
        second.display shouldBe Quantity.units(3)
        second.sold shouldBe Quantity.units(2)
        second.soldOutAt shouldBe null
        ledger.shortfall shouldBe Quantity.ZERO
    }

    test("la merma cuenta como pérdida y no como venta") {
        val loss = movement(MovementType.OUT, MovementReason.LOSS, -Quantity.units(2), null, null, 3 * DAY, TABLET_A, ++seq)
            .copy(location = StockLocation.DISPLAY)
        val ledger = LotEngine.replay(listOf(receive(5, at = DAY, to = StockLocation.DISPLAY), loss))
        ledger.lots.single().lost shouldBe Quantity.units(2)
        ledger.lots.single().sold shouldBe Quantity.ZERO
    }

    test("los movimientos sin ubicación (anteriores a los lotes) cuentan como exhibición") {
        val legacyIn = entry(10, 1_000, at = DAY, seq = ++seq)
        val legacyOut = sale(4, at = 2 * DAY, seq = ++seq)
        val ledger = LotEngine.replay(listOf(legacyIn, legacyOut))
        ledger.quantityAt(StockLocation.DISPLAY) shouldBe Quantity.units(6)
        ledger.lots.single().displayedSince shouldBe DAY
    }

    test("corregir una venta devuelve la mercancía a los mismos lotes") {
        val a = receive(5, at = DAY, to = StockLocation.DISPLAY)
        val b = receive(5, at = 2 * DAY, to = StockLocation.DISPLAY)
        val s = sell(7, at = 3 * DAY)
        val ledger = LotEngine.replay(listOf(a, b, s, correct(s, at = 4 * DAY)))
        ledger.lots.map { it.display } shouldBe listOf(Quantity.units(5), Quantity.units(5))
        ledger.lots.map { it.sold } shouldBe listOf(Quantity.ZERO, Quantity.ZERO)
        ledger.lots.map { it.soldOutAt } shouldBe listOf(null, null)
    }

    test("corregir un traslado lo revierte") {
        val r = receive(10, at = DAY)
        val t = move(4, at = 2 * DAY, to = StockLocation.DISPLAY)
        val ledger = LotEngine.replay(listOf(r, t, correct(t, at = 3 * DAY)))
        ledger.quantityAt(StockLocation.STORAGE) shouldBe Quantity.units(10)
        ledger.quantityAt(StockLocation.DISPLAY) shouldBe Quantity.ZERO
        ledger.lots.single().displayedSince shouldBe null
    }

    test("corregir una entrada quita el lote") {
        val r = receive(10, at = DAY)
        val ledger = LotEngine.replay(listOf(r, correct(r, at = 2 * DAY)))
        ledger.total shouldBe Quantity.ZERO
        ledger.lots.single().received shouldBe Quantity.ZERO
    }

    test("un conteo positivo suma al lote más nuevo y uno negativo resta del más antiguo") {
        val a = receive(5, at = DAY, to = StockLocation.DISPLAY)
        val b = receive(5, at = 2 * DAY, to = StockLocation.DISPLAY)
        val plus = adjustment(2_000, at = 3 * DAY, seq = ++seq).copy(location = StockLocation.DISPLAY)
        val minus = adjustment(-6_000, at = 4 * DAY, seq = ++seq).copy(location = StockLocation.DISPLAY)
        val ledger = LotEngine.replay(listOf(a, b, plus, minus))
        ledger.lots[0].display shouldBe Quantity.ZERO
        ledger.lots[1].display shouldBe Quantity.units(6)
    }

    test("lo que no alcanza queda como faltante y no deja cantidades negativas") {
        val ledger = LotEngine.replay(listOf(receive(2, at = DAY, to = StockLocation.DISPLAY), sell(5, at = 2 * DAY)))
        ledger.shortfall shouldBe Quantity.units(3)
        ledger.total shouldBe Quantity.ZERO
    }

    test("el reparto no depende del orden en que llegan los movimientos") {
        val movements = listOf(
            receive(5, at = DAY), receive(5, at = 2 * DAY),
            move(10, at = 3 * DAY, to = StockLocation.DISPLAY), sell(6, at = 4 * DAY),
        )
        LotEngine.replay(movements) shouldBe LotEngine.replay(movements.reversed())
    }

    context("seguimiento de rotación") {
        val policy = RotationPolicy(slowAfterDays = 30, minSoldBasisPoints = 5_000)

        test("un lote agotado informa días hasta exhibir y hasta agotarse") {
            val ledger = LotEngine.replay(
                listOf(
                    receive(10, at = DAY, deliveredOn = 0, cost = 500),
                    move(10, at = 2 * DAY, to = StockLocation.DISPLAY),
                    sell(10, at = 12 * DAY),
                ),
            )
            val r = RotationAnalyzer.analyze(ledger.lots.single(), now = 40 * DAY, policy = policy)
            r.status shouldBe LotStatus.SOLD_OUT
            r.daysToDisplay shouldBe 2
            r.daysOnDisplay shouldBe 10
            r.daysToSellOut shouldBe 12
            r.soldBasisPoints shouldBe 10_000
            r.soldMilliPerDay shouldBe 1_000
            r.tiedCapital shouldBe Money(0)
        }

        test("un lote exhibido mucho tiempo con pocas ventas es lento y muestra el capital detenido") {
            val ledger = LotEngine.replay(
                listOf(
                    receive(10, at = 0, cost = 500, deliveredOn = 0),
                    move(10, at = 0, to = StockLocation.DISPLAY),
                    sell(2, at = 5 * DAY),
                ),
            )
            val r = RotationAnalyzer.analyze(ledger.lots.single(), now = 40 * DAY, policy = policy)
            r.status shouldBe LotStatus.SLOW
            r.soldBasisPoints shouldBe 2_000
            r.tiedCapital shouldBe Money(4_000) // 8 u × 5,00
        }

        test("un lote con buenas ventas o reciente se considera en venta") {
            val ledger = LotEngine.replay(
                listOf(
                    receive(10, at = 0, deliveredOn = 0),
                    move(10, at = 0, to = StockLocation.DISPLAY),
                    sell(8, at = 10 * DAY),
                ),
            )
            RotationAnalyzer.analyze(ledger.lots.single(), now = 40 * DAY, policy = policy).status shouldBe LotStatus.SELLING
            val young = LotEngine.replay(listOf(receive(10, at = 0, deliveredOn = 0), move(10, at = 0, to = StockLocation.DISPLAY)))
            RotationAnalyzer.analyze(young.lots.single(), now = 10 * DAY, policy = policy).status shouldBe LotStatus.SELLING
        }

        test("la mercancía que nunca se exhibe queda atascada en almacén pasado el plazo") {
            val ledger = LotEngine.replay(listOf(receive(10, at = 0, deliveredOn = 0)))
            RotationAnalyzer.analyze(ledger.lots.single(), now = 10 * DAY, policy = policy).status shouldBe LotStatus.IN_STORAGE
            RotationAnalyzer.analyze(ledger.lots.single(), now = 31 * DAY, policy = policy).status shouldBe LotStatus.STUCK_IN_STORAGE
        }
    }
})
