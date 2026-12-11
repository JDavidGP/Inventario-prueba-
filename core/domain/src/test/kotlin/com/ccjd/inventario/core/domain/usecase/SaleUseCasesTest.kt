package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.fake.FakeWorld
import com.ccjd.inventario.core.domain.model.Cart
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.domain.model.SaleLine
import com.ccjd.inventario.core.domain.model.SaleMath
import com.ccjd.inventario.core.model.MeasureUnit
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.MovementType
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.validation.MovementHashing
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

class SaleUseCasesTest : FunSpec({

    lateinit var w: FakeWorld
    lateinit var recorder: MovementRecorder
    lateinit var sell: RegisterSaleUseCase

    suspend fun product(name: String, price: Long, unit: MeasureUnit = MeasureUnit.UND): Product {
        val cat = w.categories.items.value.firstOrNull()
            ?: (CreateCategoryUseCase(w.categories, w.business, w.ids, w.clock)("BEB", "Bebidas") as Outcome.Success).value
        val result = RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)(
            ProductForm(name, cat.id, unit, Money(price), Quantity.ZERO),
        )
        return (result as Outcome.Success).value
    }

    suspend fun stockOnDisplay(id: ProductId, units: Long) {
        RegisterEntryUseCase(recorder)(id, Quantity.units(units), MovementReason.PURCHASE, Money(500), arriveAt = StockLocation.DISPLAY)
            .shouldBeInstanceOf<Outcome.Success<*>>()
    }

    beforeTest {
        w = FakeWorld()
        recorder = MovementRecorder(w.movements, w.products, w.business, w.ids, w.clock)
        sell = RegisterSaleUseCase(recorder, w.products, w.business)
        SetupBusinessUseCase(w.business, w.ids, w.clock)("Pulpería La Esquina", "nio", "Caja 1")
    }

    context("carrito y calculadora") {
        test("suma subtotales y total; agregar el mismo producto suma la cantidad") {
            val a = ProductId("a"); val b = ProductId("b")
            val cart = Cart()
                .add(a, Quantity.units(2), Money(1_500))
                .add(b, Quantity(1_250), Money(4_000))
                .add(a, Quantity.units(1), Money(1_500))
            cart.lines shouldHaveSize 2
            cart.lines[0].quantity shouldBe Quantity.units(3)
            cart.lines[0].subtotal shouldBe Money(4_500)
            cart.lines[1].subtotal shouldBe Money(5_000)
            cart.total shouldBe Money(9_500)
        }
        test("editar y quitar líneas recalcula el total") {
            val a = ProductId("a"); val b = ProductId("b")
            val cart = Cart().add(a, Quantity.units(1), Money(1_000)).add(b, Quantity.units(1), Money(200))
                .setQuantity(a, Quantity.units(4)).setPrice(b, Money(250)).remove(a)
            cart.total shouldBe Money(250)
            cart.clear().isEmpty shouldBe true
        }
        test("redondea al centavo medio hacia arriba") {
            // 0,335 kg × 10,01 = 3,35335 → 3,35; 0,5 × 0,01 = 0,005 → 0,01
            SaleMath.lineTotal(Quantity(335), Money(1_001)) shouldBe Money(335)
            SaleMath.lineTotal(Quantity(500), Money(1)) shouldBe Money(1)
        }
        test("vuelto") {
            SaleMath.change(Money(9_500), Money(10_000)) shouldBe Money(500)
            SaleMath.change(Money(9_500), Money(9_000)).shouldBeNull()
        }
    }

    context("registrar venta") {
        test("una venta de varios productos crea una salida por línea con precio, nota y cadena de hashes") {
            val agua = product("Agua", 1_500); val pan = product("Pan", 300)
            stockOnDisplay(agua.id, 10); stockOnDisplay(pan.id, 20)

            val receipt = (sell(listOf(SaleLine(agua.id, Quantity.units(3), Money(1_500)), SaleLine(pan.id, Quantity.units(5), Money(300)))) as Outcome.Success).value

            receipt.number shouldBe "A-1"
            receipt.total shouldBe Money(6_000)
            val sales = w.movements.items.value.filter { it.reason == MovementReason.SALE }
            sales shouldHaveSize 2
            sales.forEach {
                it.type shouldBe MovementType.OUT
                it.note shouldBe "Venta A-1"
                it.location shouldBe StockLocation.DISPLAY
            }
            sales.first { it.productId == agua.id }.quantity shouldBe Quantity.units(-3)
            sales.first { it.productId == pan.id }.unitPrice shouldBe Money(300)
            w.movements.stockOf(agua.id).quantity shouldBe Quantity.units(7)
            w.movements.stockOf(pan.id).quantity shouldBe Quantity.units(15)
            MovementHashing.verifyChain(w.movements.items.value).shouldBeEmpty()
        }
        test("numera las ventas de forma consecutiva") {
            val agua = product("Agua", 1_500); stockOnDisplay(agua.id, 10)
            (sell(listOf(SaleLine(agua.id, Quantity.units(1), Money(1_500)))) as Outcome.Success).value.number shouldBe "A-1"
            (sell(listOf(SaleLine(agua.id, Quantity.units(1), Money(1_500)))) as Outcome.Success).value.number shouldBe "A-2"
        }
        test("si una línea no tiene existencias no se guarda ninguna y se indica el producto") {
            val agua = product("Agua", 1_500); val pan = product("Pan", 300)
            stockOnDisplay(agua.id, 10); stockOnDisplay(pan.id, 2)
            val before = w.movements.items.value.size

            val error = (sell(listOf(SaleLine(agua.id, Quantity.units(3), Money(1_500)), SaleLine(pan.id, Quantity.units(5), Money(300)))) as Outcome.Failure).error

            error.shouldBeInstanceOf<DomainError.LineFailed>()
            error.productId shouldBe pan.id
            error.cause shouldBe DomainError.InsufficientStock(available = Quantity.units(2), requested = Quantity.units(5))
            w.movements.items.value.size shouldBe before
            w.movements.stockOf(agua.id).quantity shouldBe Quantity.units(10)
        }
        test("valida existencias en exhibición, no solo el total") {
            val agua = product("Agua", 1_500)
            RegisterEntryUseCase(recorder)(agua.id, Quantity.units(10), MovementReason.PURCHASE, Money(500))
            val error = (sell(listOf(SaleLine(agua.id, Quantity.units(1), Money(1_500)))) as Outcome.Failure).error
            (error as DomainError.LineFailed).cause.shouldBeInstanceOf<DomainError.InsufficientStockAt>()
        }
        test("junta líneas repetidas del mismo producto") {
            val agua = product("Agua", 1_500); stockOnDisplay(agua.id, 10)
            val receipt = (sell(listOf(SaleLine(agua.id, Quantity.units(1), Money(1_500)), SaleLine(agua.id, Quantity.units(2), Money(1_500)))) as Outcome.Success).value
            receipt.lines shouldHaveSize 1
            receipt.total shouldBe Money(4_500)
            w.movements.stockOf(agua.id).quantity shouldBe Quantity.units(7)
        }
        test("venta vacía o con cantidad cero") {
            (sell(emptyList()) as Outcome.Failure).error shouldBe DomainError.EmptySale
            val agua = product("Agua", 1_500); stockOnDisplay(agua.id, 10)
            (sell(listOf(SaleLine(agua.id, Quantity.ZERO, Money(1_500)))) as Outcome.Failure).error
                .shouldBeInstanceOf<DomainError.LineFailed>()
        }
        test("cantidades con decimales en productos por peso") {
            val queso = product("Queso", 12_000, MeasureUnit.KG); stockOnDisplay(queso.id, 5)
            val receipt = (sell(listOf(SaleLine(queso.id, Quantity(750), Money(12_000)))) as Outcome.Success).value
            receipt.total shouldBe Money(9_000)
            w.movements.stockOf(queso.id).quantity shouldBe Quantity(4_250)
        }
    }
})
