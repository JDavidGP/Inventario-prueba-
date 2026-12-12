package com.ccjd.inventario.core.domain.usecase

import com.ccjd.inventario.core.domain.fake.FakeWorld
import com.ccjd.inventario.core.domain.model.DomainError
import com.ccjd.inventario.core.domain.model.Outcome
import com.ccjd.inventario.core.engine.LotEngine
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation
import com.ccjd.inventario.core.validation.Barcodes
import com.ccjd.inventario.core.validation.Field
import com.ccjd.inventario.core.validation.ValidationError
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf

private fun <T> Outcome<T>.get(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> error("Se esperaba éxito: $this")
}
private fun Outcome<*>.error(): DomainError = (this as? Outcome.Failure)?.error ?: error("Se esperaba error: $this")

class QuickStockUseCasesTest : FunSpec({

    lateinit var w: FakeWorld
    lateinit var recorder: MovementRecorder

    fun registerProduct() = RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)
    fun entry() = RegisterEntryUseCase(recorder)
    fun quickRegister() = QuickRegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock, registerProduct(), entry())
    fun quickAdd() = QuickAddStockUseCase(w.products, entry())
    fun lookup() = LookupScannedCodeUseCase(FindProductByCodeUseCase(w.products), w.movements)

    val coke = "7501055300075"

    fun form(
        barcode: String? = coke,
        name: String = "Coca-Cola 600 ml",
        price: Long = 2_500,
        cost: Long = 1_800,
        qty: Long = 24,
        at: StockLocation = StockLocation.DISPLAY,
    ) = QuickProductForm(barcode, name, Money(price), Money(cost), Quantity.units(qty), at)

    beforeTest {
        w = FakeWorld()
        recorder = MovementRecorder(w.movements, w.products, w.business, w.ids, w.clock)
        SetupBusinessUseCase(w.business, w.ids, w.clock)("Pulpería", "HNL", "Caja 1").get()
    }

    context("leer un código") {
        test("código de barras válido sin producto: pide alta") {
            lookup()(coke) shouldBe ScanLookup.New(coke)
        }
        test("texto que no es código válido") {
            lookup()("ABC-123").shouldBeInstanceOf<ScanLookup.Unreadable>()
            lookup()("7501055300076").shouldBeInstanceOf<ScanLookup.Unreadable>()
        }
        test("producto existente: trae stock y el costo de la última compra") {
            val created = quickRegister()(form()).get()
            quickAdd()(created.product.id, Quantity.units(6), Money(1_900), StockLocation.DISPLAY).get()
            val found = lookup()(coke)
            found.shouldBeInstanceOf<ScanLookup.Existing>()
            found.product.id shouldBe created.product.id
            found.stock shouldBe Quantity.units(30)
            found.lastCost shouldBe Money(1_900)
        }
        test("también encuentra por el código interno") {
            val created = quickRegister()(form()).get()
            lookup()(created.product.code).shouldBeInstanceOf<ScanLookup.Existing>()
        }
    }

    context("alta mínima") {
        test("crea el producto en Varios con su entrada y su lote") {
            val result = quickRegister()(form()).get()
            result.product.barcode shouldBe coke
            w.categories.byPrefix("VAR")!!.name shouldBe "Varios"
            result.product.code shouldStartWith "VAR-A"
            result.entry.reason shouldBe MovementReason.PURCHASE
            result.entry.unitCost shouldBe Money(1_800)
            result.entry.location shouldBe StockLocation.DISPLAY
            val ledger = LotEngine.replay(w.movements.movementsFor(result.product.id))
            ledger.quantityAt(StockLocation.DISPLAY) shouldBe Quantity.units(24)
        }
        test("reutiliza la categoría Varios") {
            quickRegister()(form()).get()
            quickRegister()(form(barcode = null, name = "Pan dulce")).get()
            w.categories.items.value shouldHaveSize 1
        }
        test("sin código de barras genera uno propio") {
            val result = quickRegister()(form(barcode = null, name = "Tortillas")).get()
            Barcodes.isInternal(result.product.barcode!!) shouldBe true
            lookup()(result.product.barcode!!).shouldBeInstanceOf<ScanLookup.Existing>()
        }
        test("el costo de compra es obligatorio y se validan todos los campos a la vez") {
            val error = quickRegister()(form(name = "", price = 0, cost = 0, qty = 0)).error()
            error.shouldBeInstanceOf<DomainError.Invalid>()
            error.errors.map { it.field } shouldContainAll listOf(Field.PRODUCT_NAME, Field.SALE_PRICE, Field.UNIT_COST, Field.QUANTITY)
            w.products.items.value shouldHaveSize 0
        }
        test("no duplica un código de barras") {
            quickRegister()(form()).get()
            val error = quickRegister()(form(name = "Otro")).error()
            error.shouldBeInstanceOf<DomainError.Invalid>()
            error.errors shouldContain ValidationError.Duplicate(Field.BARCODE)
        }
    }

    context("sumar stock") {
        test("suma la cantidad como compra con costo") {
            val p = quickRegister()(form(qty = 10)).get().product
            val m = quickAdd()(p.id, Quantity.units(5), Money(1_700), StockLocation.STORAGE).get()
            m.location shouldBe StockLocation.STORAGE
            w.movements.stockOf(p.id).quantity shouldBe Quantity.units(15)
        }
        test("pide costo y cantidad positivos") {
            val p = quickRegister()(form()).get().product
            val error = quickAdd()(p.id, Quantity.ZERO, Money.ZERO, StockLocation.DISPLAY).error()
            error.shouldBeInstanceOf<DomainError.Invalid>()
            error.errors shouldHaveSize 2
        }
        test("un producto que se vende del almacén entra al almacén") {
            val p = quickRegister()(form()).get().product
            w.products.update(p.copy(sellsFromStorage = true))
            quickAdd()(p.id, Quantity.units(2), Money(1_800), StockLocation.DISPLAY).get().location shouldBe StockLocation.STORAGE
        }
    }

    context("ajustes: moneda y caja") {
        test("la moneda se cambia antes de la primera venta y se bloquea después") {
            UpdateCurrencyUseCase(w.business, w.movements)("usd").get() shouldBe "USD"
            w.business.settings()!!.currency shouldBe "USD"
            IsCurrencyLockedUseCase(w.movements)() shouldBe false

            val p = quickRegister()(form()).get().product
            RegisterExitUseCase(recorder)(p.id, Quantity.units(1), MovementReason.SALE, Money(2_500)).get()

            IsCurrencyLockedUseCase(w.movements)() shouldBe true
            UpdateCurrencyUseCase(w.business, w.movements)("HNL").error() shouldBe DomainError.CurrencyLocked
            UpdateCurrencyUseCase(w.business, w.movements)("USD").get() shouldBe "USD"
        }
        test("valida la moneda") {
            UpdateCurrencyUseCase(w.business, w.movements)("12").error().shouldBeInstanceOf<DomainError.Invalid>()
        }
        test("renombra la caja sin cambiar letra ni id") {
            val before = w.business.selfDevice()!!
            RenameSelfDeviceUseCase(w.business)("  Caja 2 ").get() shouldBe "Caja 2"
            val after = w.business.selfDevice()!!
            after.name shouldBe "Caja 2"
            after.id shouldBe before.id
            after.letter shouldBe before.letter
        }
    }
})
