package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class InventoryEngineTest : FunSpec({

    context("stockOf") {
        test("sin movimientos el stock es cero") {
            InventoryEngine.stockOf(emptyList()) shouldBe Quantity.ZERO
        }
        test("suma entradas, salidas y ajustes") {
            val movements = listOf(entry(10, 500), sale(3), adjustment(-1_500), entry(2, 600))
            InventoryEngine.stockOf(movements) shouldBe Quantity(7_500)
        }
    }

    context("averageCost / costo promedio ponderado") {
        test("la primera entrada fija el costo") {
            val state = InventoryEngine.applyMovement(StockState.EMPTY, entry(10, 1_000))
            state.averageCost shouldBe Money(1_000)
        }
        test("pondera por cantidad") {
            // 10 u a 10,00 + 30 u a 12,00 = 460,00 / 40 = 11,50
            val state = InventoryEngine.replay(listOf(entry(10, 1_000, at = 1), entry(30, 1_200, at = 2)))
            state.averageCost shouldBe Money(1_150)
            state.quantity shouldBe Quantity.units(40)
        }
        test("redondea half-even") {
            // (1 × 1 + 1 × 2) / 2 = 1,5 -> 2 ; (1 × 2 + 1 × 3) / 2 = 2,5 -> 2
            InventoryEngine.replay(listOf(entry(1, 1, at = 1), entry(1, 2, at = 2))).averageCost shouldBe Money(2)
            InventoryEngine.replay(listOf(entry(1, 2, at = 1), entry(1, 3, at = 2))).averageCost shouldBe Money(2)
        }
        test("las salidas no cambian el promedio") {
            val state = InventoryEngine.replay(listOf(entry(10, 1_000, at = 1), sale(4, 1_500, at = 2)))
            state.averageCost shouldBe Money(1_000)
            state.quantity shouldBe Quantity.units(6)
        }
        test("una entrada sin costo (devolución) no cambia el promedio") {
            val returned = movement(
                MovementType.IN, MovementReason.RETURN, Quantity.units(2), null, null, 3, TABLET_A, 999,
            )
            val state = InventoryEngine.replay(listOf(entry(10, 1_000, at = 1), returned))
            state.averageCost shouldBe Money(1_000)
            state.quantity shouldBe Quantity.units(12)
        }
        test("con stock previo negativo el promedio pasa al costo de la entrada") {
            val state = InventoryEngine.replay(listOf(sale(2, at = 1), entry(5, 800, at = 2)))
            state.averageCost shouldBe Money(800)
            state.quantity shouldBe Quantity.units(3)
        }
        test("cantidades con decimales (1,5 kg a 20,00 + 0,5 kg a 24,00 = 21,00)") {
            val a = movement(MovementType.IN, MovementReason.PURCHASE, Quantity(1_500), Money(2_000), null, 1, TABLET_A, 1)
            val b = movement(MovementType.IN, MovementReason.PURCHASE, Quantity(500), Money(2_400), null, 2, TABLET_A, 2)
            InventoryEngine.replay(listOf(a, b)).averageCost shouldBe Money(2_100)
        }
    }

    context("applyMovement / incremental") {
        test("da el mismo resultado que replay cuando los movimientos llegan en orden") {
            val movements = listOf(entry(10, 1_000, at = 1), sale(3, at = 2), entry(5, 1_300, at = 3), adjustment(-500, at = 4))
            val incremental = movements.fold(StockState.EMPTY, InventoryEngine::applyMovement)
            incremental shouldBe InventoryEngine.replay(movements)
            incremental.lastMovementAt shouldBe 4
        }
        test("replay ordena por fecha y desempata por tablet y secuencia") {
            val fromB = entry(10, 2_000, at = 5, device = TABLET_B, seq = 1)
            val fromA = entry(10, 1_000, at = 5, device = TABLET_A, seq = 7)
            InventoryEngine.replay(listOf(fromB, fromA)) shouldBe InventoryEngine.replay(listOf(fromA, fromB))
        }
    }

    context("inventoryValue") {
        test("valoriza a costo y a precio, ignorando stock negativo") {
            val items = listOf(
                ValuationItem(ProductId("a"), StockState(Quantity.units(10), Money(1_150), 0), Money(1_500)),
                ValuationItem(ProductId("b"), StockState(Quantity(2_500), Money(2_000), 0), Money(2_600)),
                ValuationItem(ProductId("c"), StockState(Quantity.units(-3), Money(999), 0), Money(1_200)),
            )
            InventoryEngine.inventoryValue(items) shouldBe InventoryValue(atCost = Money(16_500), atSalePrice = Money(21_500))
        }
        test("redondea una sola vez al final") {
            // 0,001 u × 5,00 = 0,5 centavos por producto; redondeando al final, 3 × 0,5 = 1,5 -> 2 (por producto daría 0 + 0 + 0)
            val item = ValuationItem(ProductId("x"), StockState(Quantity(1), Money(500), 0), Money(0))
            InventoryEngine.inventoryValue(List(3) { item }).atCost shouldBe Money(2)
        }
    }

    context("margin") {
        test("margen absoluto y porcentual sobre el precio") {
            InventoryEngine.margin(price = Money(2_000), cost = Money(1_500)) shouldBe Margin(Money(500), 2_500)
        }
        test("margen negativo") {
            InventoryEngine.margin(price = Money(1_000), cost = Money(1_250)) shouldBe Margin(Money(-250), -2_500)
        }
        test("precio cero no tiene porcentaje") {
            InventoryEngine.margin(price = Money.ZERO, cost = Money(100)).percentBasisPoints.shouldBeNull()
        }
    }

    context("adjustmentFor") {
        test("devuelve la diferencia con signo") {
            InventoryEngine.adjustmentFor(counted = Quantity.units(8), current = Quantity.units(10)) shouldBe Quantity.units(-2)
            InventoryEngine.adjustmentFor(counted = Quantity.units(12), current = Quantity.units(10)) shouldBe Quantity.units(2)
            InventoryEngine.adjustmentFor(counted = Quantity.units(5), current = Quantity.units(-1)) shouldBe Quantity.units(6)
        }
        test("sin diferencia no hay ajuste") {
            InventoryEngine.adjustmentFor(Quantity.units(10), Quantity.units(10)).shouldBeNull()
        }
        test("rechaza un conteo negativo") {
            shouldThrow<IllegalArgumentException> { InventoryEngine.adjustmentFor(Quantity(-1), Quantity.ZERO) }
        }
    }

    context("checkAvailability") {
        val state = StockState(Quantity.units(5), Money(100), 0)
        test("permite salir hasta el stock disponible") {
            InventoryEngine.checkAvailability(state, Quantity.units(5), NegativeStockPolicy.BLOCK) shouldBe Availability.Ok
        }
        test("bloquea si no alcanza") {
            val result = InventoryEngine.checkAvailability(state, Quantity.units(6), NegativeStockPolicy.BLOCK)
            result.shouldBeInstanceOf<Availability.InsufficientStock>()
            result.available shouldBe Quantity.units(5)
        }
        test("con política ALLOW (sincronización) siempre acepta") {
            InventoryEngine.checkAvailability(state, Quantity.units(6), NegativeStockPolicy.ALLOW) shouldBe Availability.Ok
        }
        test("rechaza cantidades no positivas") {
            shouldThrow<IllegalArgumentException> {
                InventoryEngine.checkAvailability(state, Quantity.ZERO, NegativeStockPolicy.BLOCK)
            }
        }
    }

    context("belowMinimum") {
        test("separa agotados y bajo mínimo, agotados primero") {
            val levels = listOf(
                StockLevel(ProductId("ok"), Quantity.units(10), Quantity.units(5)),
                StockLevel(ProductId("low"), Quantity.units(5), Quantity.units(5)),
                StockLevel(ProductId("zero"), Quantity.ZERO, Quantity.ZERO),
                StockLevel(ProductId("neg"), Quantity.units(-1), Quantity.units(2)),
                StockLevel(ProductId("noMin"), Quantity.units(1), Quantity.ZERO),
            )
            InventoryEngine.belowMinimum(levels).map { it.productId.value to it.kind } shouldContainExactly listOf(
                "zero" to StockAlertKind.OUT_OF_STOCK,
                "neg" to StockAlertKind.OUT_OF_STOCK,
                "low" to StockAlertKind.BELOW_MINIMUM,
            )
        }
    }

    context("convert") {
        test("kg a g y g a kg") {
            InventoryEngine.convert(Quantity(1_500), MeasureUnit.KG, MeasureUnit.G) shouldBe Quantity(1_500_000)
            InventoryEngine.convert(Quantity(250_000), MeasureUnit.G, MeasureUnit.KG) shouldBe Quantity(250)
        }
        test("lt a ml y ml a lt con redondeo half-even") {
            InventoryEngine.convert(Quantity(2_000), MeasureUnit.LT, MeasureUnit.ML) shouldBe Quantity(2_000_000)
            InventoryEngine.convert(Quantity(1_500), MeasureUnit.ML, MeasureUnit.LT) shouldBe Quantity(2)
            InventoryEngine.convert(Quantity(2_500), MeasureUnit.ML, MeasureUnit.LT) shouldBe Quantity(2)
        }
        test("misma unidad no cambia") {
            InventoryEngine.convert(Quantity(7), MeasureUnit.UND, MeasureUnit.UND) shouldBe Quantity(7)
        }
        test("unidades incompatibles devuelven null") {
            InventoryEngine.convert(Quantity(1_000), MeasureUnit.UND, MeasureUnit.KG).shouldBeNull()
            InventoryEngine.convert(Quantity(1_000), MeasureUnit.CJA, MeasureUnit.UND).shouldBeNull()
        }
    }
})
