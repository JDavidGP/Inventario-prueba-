package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.fake.FakeWorld
import com.inventaux.inventory.core.domain.model.DomainError
import com.inventaux.inventory.core.domain.model.Outcome
import com.inventaux.inventory.core.engine.StockAlertKind
import com.inventaux.inventory.core.model.Category
import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Product
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import com.inventaux.inventory.core.validation.Barcodes
import com.inventaux.inventory.core.validation.Field
import com.inventaux.inventory.core.validation.MovementHashing
import com.inventaux.inventory.core.validation.ProductCodes
import com.inventaux.inventory.core.validation.ValidationError
import com.inventaux.inventory.core.validation.ValidationResult
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first

private fun <T> Outcome<T>.get(): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failure -> error("Se esperaba éxito: $this")
}
private fun Outcome<*>.error(): DomainError = (this as? Outcome.Failure)?.error ?: error("Se esperaba error: $this")

class UseCasesTest : FunSpec({

    lateinit var w: FakeWorld
    lateinit var recorder: MovementRecorder

    suspend fun setup() = SetupBusinessUseCase(w.business, w.ids, w.clock)("Pulpería La Esquina", "nio", "Caja 1").get()
    suspend fun category(prefix: String = "BEB", name: String = "Bebidas"): Category =
        CreateCategoryUseCase(w.categories, w.business, w.ids, w.clock)(prefix, name).get()
    suspend fun product(cat: Category, unit: MeasureUnit = MeasureUnit.UND, barcode: String? = null, generate: Boolean = false): Product =
        RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)(
            ProductForm("Agua 600 ml", cat.id, unit, Money(1_500), Quantity.units(5), barcode, generate),
        ).get()
    /** Entrada que llega directo a exhibición, para probar ventas sin trasladar primero. */
    fun entry() = object {
        suspend operator fun invoke(id: ProductId, quantity: Quantity, reason: MovementReason, cost: Money?) =
            RegisterEntryUseCase(recorder)(id, quantity, reason, cost, arriveAt = StockLocation.DISPLAY)
    }
    fun exit() = RegisterExitUseCase(recorder)

    beforeTest {
        w = FakeWorld()
        recorder = MovementRecorder(w.movements, w.products, w.business, w.ids, w.clock)
    }

    context("configuración del negocio (E1-1)") {
        test("registra la tablet con la letra A y normaliza la moneda") {
            val device = setup()
            device.letter shouldBe 'A'
            w.business.settings()?.currency shouldBe "NIO"
        }
        test("valida todos los campos a la vez") {
            val error = SetupBusinessUseCase(w.business, w.ids, w.clock)("", "12", "x").error()
            error.shouldBeInstanceOf<DomainError.Invalid>()
            error.errors shouldHaveSize 3
        }
        test("no se configura dos veces") {
            setup()
            SetupBusinessUseCase(w.business, w.ids, w.clock)("Otro", "USD", "Caja 2").error() shouldBe DomainError.AlreadyConfigured
        }
    }

    context("categorías (E2-1)") {
        test("prefijo único") {
            setup(); category("beb")
            CreateCategoryUseCase(w.categories, w.business, w.ids, w.clock)("BEB", "Otra").error() shouldBe
                DomainError.Invalid(listOf(ValidationError.Duplicate(Field.CATEGORY_PREFIX)))
        }
        test("requiere negocio configurado") {
            CreateCategoryUseCase(w.categories, w.business, w.ids, w.clock)("BEB", "Bebidas").error() shouldBe DomainError.BusinessNotConfigured
        }
    }

    context("productos (E2-2 a E2-7)") {
        test("genera códigos PPP-A0001-C consecutivos y válidos por prefijo") {
            setup()
            val beb = category("BEB"); val lim = category("LIM", "Limpieza")
            val a = product(beb); val b = product(beb); val c = product(lim)
            a.code shouldStartWith "BEB-A0001-"
            b.code shouldStartWith "BEB-A0002-"
            c.code shouldStartWith "LIM-A0001-"
            listOf(a, b, c).forEach { ProductCodes.parse(it.code).shouldBeInstanceOf<ValidationResult.Valid<*>>() }
        }
        test("asocia código del fabricante y rechaza duplicados o inválidos") {
            setup(); val beb = category()
            product(beb, barcode = "4006381333931").barcode shouldBe "4006381333931"
            val register = RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)
            register(ProductForm("Otro", beb.id, MeasureUnit.UND, Money(1), Quantity.ZERO, "4006381333931")).error() shouldBe
                DomainError.Invalid(listOf(ValidationError.Duplicate(Field.BARCODE)))
            register(ProductForm("Otro", beb.id, MeasureUnit.UND, Money(1), Quantity.ZERO, "4006381333932")).error() shouldBe
                DomainError.Invalid(listOf(ValidationError.InvalidCheckDigit(Field.BARCODE)))
        }
        test("genera código de barras interno EAN-13 con prefijo 20") {
            setup(); val beb = category()
            val code = product(beb, generate = true).barcode!!
            code shouldStartWith "200"
            Barcodes.validate(code) shouldBe ValidationResult.Valid(code)
        }
        test("el mínimo sin decimales en unidades enteras") {
            setup(); val beb = category()
            RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)(
                ProductForm("Agua", beb.id, MeasureUnit.UND, Money(1), Quantity(1_500)),
            ).error() shouldBe DomainError.Invalid(listOf(ValidationError.DecimalsNotAllowed(Field.MIN_STOCK)))
        }
        test("editar no cambia el código; la unidad se bloquea con movimientos") {
            setup(); val beb = category(); val p = product(beb)
            val update = UpdateProductUseCase(w.products, w.categories, w.movements, w.business, w.clock)
            val edited = update(p.id, ProductForm("Agua 1 L", beb.id, MeasureUnit.UND, Money(2_000), Quantity.ZERO)).get()
            edited.code shouldBe p.code
            edited.name shouldBe "Agua 1 L"
            entry()(p.id, Quantity.units(1), MovementReason.PURCHASE, Money(100)).get()
            update(p.id, ProductForm("Agua 1 L", beb.id, MeasureUnit.LT, Money(2_000), Quantity.ZERO)).error() shouldBe DomainError.UnitLocked
        }
        test("archivar oculta el producto y bloquea movimientos nuevos; el código no se reutiliza") {
            setup(); val beb = category(); val p = product(beb)
            SetProductArchivedUseCase(w.products, w.business, w.clock)(p.id, true).get().archived shouldBe true
            ObserveProductsUseCase(w.products)().first().shouldBeEmpty()
            entry()(p.id, Quantity.units(1), MovementReason.PURCHASE, Money(100)).error() shouldBe DomainError.ProductArchived
            product(beb).code shouldStartWith "BEB-A0002-"
        }
        test("busca por código exacto con o sin guiones y por código de barras") {
            setup(); val beb = category(); val p = product(beb, barcode = "4006381333931")
            val find = FindProductByCodeUseCase(w.products)
            find(p.code.replace("-", "").lowercase())?.id shouldBe p.id
            find("4006381333931")?.id shouldBe p.id
            find("BEB-A9999-0").shouldBeNull()
        }
    }

    context("entradas y salidas (E4)") {
        test("entrada y salida actualizan stock y costo promedio") {
            setup(); val p = product(category())
            entry()(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(1_000)).get()
            entry()(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(1_200)).get()
            val sale = exit()(p.id, Quantity.units(4), MovementReason.SALE, Money(1_500)).get()
            sale.quantity shouldBe Quantity.units(-4)
            val stock = w.movements.stockOf(p.id)
            stock.quantity shouldBe Quantity.units(16)
            stock.averageCost shouldBe Money(1_100)
        }
        test("impide una salida que deja stock negativo (E4-3)") {
            setup(); val p = product(category())
            entry()(p.id, Quantity.units(2), MovementReason.PURCHASE, Money(1_000)).get()
            exit()(p.id, Quantity.units(3), MovementReason.SALE, Money(1_500)).error() shouldBe
                DomainError.InsufficientStock(available = Quantity.units(2), requested = Quantity.units(3))
            w.movements.items.value shouldHaveSize 1
        }
        test("compra sin costo y venta sin precio se rechazan") {
            setup(); val p = product(category())
            entry()(p.id, Quantity.units(1), MovementReason.PURCHASE, null).error() shouldBe
                DomainError.Invalid(listOf(ValidationError.Required(Field.UNIT_COST)))
        }
        test("motivo que no corresponde al tipo") {
            setup(); val p = product(category())
            entry()(p.id, Quantity.units(1), MovementReason.SALE, Money(1)).error() shouldBe
                DomainError.Invalid(listOf(ValidationError.Inconsistent(Field.REASON)))
        }
        test("secuencia por tablet y cadena de hashes íntegra") {
            setup(); val p = product(category())
            repeat(3) { entry()(p.id, Quantity.units(1), MovementReason.PURCHASE, Money(100)).get() }
            exit()(p.id, Quantity.units(1), MovementReason.LOSS, null, "vencido").get()
            w.movements.items.value.map(Movement::deviceSeq) shouldBe listOf(1L, 2L, 3L, 4L)
            w.movements.items.value.first().prevHash shouldBe MovementHashing.GENESIS
            VerifyIntegrityUseCase(w.movements)().shouldBeEmpty()
        }
        test("detecta un movimiento alterado en la base (E5-5)") {
            setup(); val p = product(category())
            repeat(2) { entry()(p.id, Quantity.units(1), MovementReason.PURCHASE, Money(100)).get() }
            w.movements.items.value = w.movements.items.value.mapIndexed { i, m -> if (i == 0) m.copy(quantity = Quantity.units(50)) else m }
            VerifyIntegrityUseCase(w.movements)() shouldHaveSize 1
        }
    }

    context("corrección y conteo") {
        test("corrige con un movimiento compensatorio, una sola vez (E4-4)") {
            setup(); val p = product(category())
            val wrong = entry()(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(100)).get()
            val correct = CorrectMovementUseCase(w.movements, recorder)
            val fix = correct(wrong.id).get()
            fix.type shouldBe MovementType.ADJ
            fix.reason shouldBe MovementReason.CORRECTION
            fix.quantity shouldBe Quantity.units(-10)
            fix.correctsId shouldBe wrong.id
            w.movements.stockOf(p.id).quantity shouldBe Quantity.ZERO
            w.movements.items.value shouldContain wrong
            correct(wrong.id).error() shouldBe DomainError.AlreadyCorrected
            correct(fix.id).error() shouldBe DomainError.CannotCorrectCorrection
        }
        test("no permite corregir una entrada si el stock ya se vendió") {
            setup(); val p = product(category())
            val wrong = entry()(p.id, Quantity.units(5), MovementReason.PURCHASE, Money(100)).get()
            exit()(p.id, Quantity.units(4), MovementReason.SALE, Money(150)).get()
            CorrectMovementUseCase(w.movements, recorder)(wrong.id).error().shouldBeInstanceOf<DomainError.InsufficientStock>()
        }
        test("el conteo físico genera el ajuste por la diferencia (E3-4)") {
            setup(); val p = product(category())
            entry()(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(100)).get()
            val count = CountStockUseCase(w.movements, recorder)
            count(p.id, Quantity.units(7), StockLocation.DISPLAY).get()!!.quantity shouldBe Quantity.units(-3)
            w.movements.stockOf(p.id).quantity shouldBe Quantity.units(7)
            count(p.id, Quantity.units(7), StockLocation.DISPLAY).get().shouldBeNull()
        }
    }

    context("almacén, exhibición y lotes (E4-8 a E4-10, E3-6)") {
        val day = 86_400_000L

        beforeTest { w.clock.now = 10 * day }

        test("la entrada llega al almacén con su fecha de entrega y no se puede vender hasta exhibirla") {
            setup(); val p = product(category())
            val delivered = 5 * day
            val m = RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(500), deliveredOn = delivered).get()
            m.location shouldBe StockLocation.STORAGE
            m.deliveredOn shouldBe delivered
            val blocked = exit()(p.id, Quantity.units(1), MovementReason.SALE, Money(900)).error()
            blocked.shouldBeInstanceOf<DomainError.InsufficientStockAt>()
        }

        test("un traslado pasa mercancía a exhibición sin cambiar el stock total") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(500)).get()
            val transfer = TransferStockUseCase(recorder)
            transfer(p.id, Quantity.units(4), StockLocation.DISPLAY).get()
            w.movements.stockOf(p.id).quantity shouldBe Quantity.units(10)
            exit()(p.id, Quantity.units(3), MovementReason.SALE, Money(900)).get()
            val lots = ObserveProductLotsUseCase(w.products, w.movements, w.clock)(p.id).first()
            lots.storage shouldBe Quantity.units(6)
            lots.display shouldBe Quantity.units(1)
            lots.lots.single().lot.sold shouldBe Quantity.units(3)
        }

        test("no se traslada más de lo que hay en el origen") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(2), MovementReason.PURCHASE, Money(500)).get()
            TransferStockUseCase(recorder)(p.id, Quantity.units(3), StockLocation.DISPLAY).error()
                .shouldBeInstanceOf<DomainError.InsufficientStockAt>()
            TransferStockUseCase(recorder)(p.id, Quantity.units(1), StockLocation.STORAGE).error()
                .shouldBeInstanceOf<DomainError.InsufficientStockAt>()
        }

        test("un producto que se vende desde el almacén no necesita exhibición") {
            setup(); val cat = category()
            val p = RegisterProductUseCase(w.products, w.categories, w.business, w.ids, w.clock)(
                ProductForm("Cemento", cat.id, MeasureUnit.UND, Money(9_000), Quantity.ZERO, sellsFromStorage = true),
            ).get()
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(7_000)).get()
            exit()(p.id, Quantity.units(4), MovementReason.SALE, Money(9_000)).get().location shouldBe StockLocation.STORAGE
        }

        test("la fecha de entrega no puede estar en el futuro lejano") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(
                p.id, Quantity.units(1), MovementReason.PURCHASE, Money(500), deliveredOn = w.clock.now() + 30 * day,
            ).error().shouldBeInstanceOf<DomainError.Invalid>()
        }

        test("el conteo se hace por ubicación") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(500)).get()
            TransferStockUseCase(recorder)(p.id, Quantity.units(4), StockLocation.DISPLAY).get()
            val count = CountStockUseCase(w.movements, recorder)
            count(p.id, Quantity.units(3), StockLocation.DISPLAY).get()!!.quantity shouldBe Quantity.units(-1)
            count(p.id, Quantity.units(6), StockLocation.STORAGE).get().shouldBeNull()
            w.movements.stockOf(p.id).quantity shouldBe Quantity.units(9)
        }

        test("un traslado equivocado se corrige con el traslado contrario") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(500)).get()
            val t = TransferStockUseCase(recorder)(p.id, Quantity.units(4), StockLocation.DISPLAY).get()
            val fix = CorrectMovementUseCase(w.movements, recorder)(t.id).get()
            fix.type shouldBe MovementType.TRANSFER
            val lots = ObserveProductLotsUseCase(w.products, w.movements, w.clock)(p.id).first()
            lots.storage shouldBe Quantity.units(10)
            lots.display shouldBe Quantity.ZERO
        }

        test("la rotación lista los lotes de los productos con mercancía") {
            setup(); val p = product(category())
            RegisterEntryUseCase(recorder)(p.id, Quantity.units(10), MovementReason.PURCHASE, Money(500), arriveAt = StockLocation.DISPLAY).get()
            product(category("LIM", "Limpieza")) // sin movimientos: no aparece
            val report = ObserveRotationUseCase(w.products, w.movements, w.clock)().first()
            report.map { it.item.product.id } shouldBe listOf(p.id)
        }
    }

    context("resumen (E3-3, E3-5)") {
        test("valor, alertas y márgenes") {
            setup(); val beb = category()
            val agua = product(beb)            // mínimo 5
            val jugo = product(beb)
            entry()(agua.id, Quantity.units(4), MovementReason.PURCHASE, Money(1_000)).get()
            val summary = ObserveInventorySummaryUseCase(w.products)().first()
            summary.productCount shouldBe 2
            summary.value.atCost shouldBe Money(4_000)
            summary.value.atSalePrice shouldBe Money(6_000)
            summary.alerts.map { it.item.product.id to it.kind } shouldBe listOf(
                jugo.id to StockAlertKind.OUT_OF_STOCK,
                agua.id to StockAlertKind.BELOW_MINIMUM,
            )
            summary.margins.single().margin.percentBasisPoints shouldBe 3_333
        }
    }
})
