package com.inventaux.inventory.core.validation

import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Quantity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class FieldValidatorsTest : FunSpec({

    context("nombres") {
        test("recorta y une espacios") {
            FieldValidators.productName("  Agua   600  ml ") shouldBe ValidationResult.Valid("Agua 600 ml")
        }
        test("normaliza a NFC") {
            val decomposed = "Café molido"
            FieldValidators.productName(decomposed) shouldBe ValidationResult.Valid("Café molido")
        }
        test("rechaza vacío, corto, largo y caracteres de control") {
            FieldValidators.productName("  ") shouldBe ValidationResult.Invalid(ValidationError.Required(Field.PRODUCT_NAME))
            FieldValidators.productName("A") shouldBe ValidationResult.Invalid(ValidationError.TooShort(Field.PRODUCT_NAME, 2))
            FieldValidators.productName("x".repeat(81)) shouldBe ValidationResult.Invalid(ValidationError.TooLong(Field.PRODUCT_NAME, 80))
            FieldValidators.productName("Agua\u0000") shouldBe ValidationResult.Invalid(ValidationError.InvalidCharacters(Field.PRODUCT_NAME))
        }
        test("nota vacía es null; nota larga se rechaza") {
            FieldValidators.note("   ") shouldBe ValidationResult.Valid(null)
            FieldValidators.note("x".repeat(201)) shouldBe ValidationResult.Invalid(ValidationError.TooLong(Field.NOTE, 200))
        }
    }

    context("cantidades") {
        test("enteras y decimales con coma o punto") {
            FieldValidators.quantity("3", MeasureUnit.UND) shouldBe ValidationResult.Valid(Quantity(3_000))
            FieldValidators.quantity("1,5", MeasureUnit.KG) shouldBe ValidationResult.Valid(Quantity(1_500))
            FieldValidators.quantity("0.125", MeasureUnit.LT) shouldBe ValidationResult.Valid(Quantity(125))
            FieldValidators.quantity("2.000", MeasureUnit.UND) shouldBe ValidationResult.Valid(Quantity(2_000))
        }
        test("decimales solo si la unidad lo permite, hasta 3") {
            FieldValidators.quantity("1,5", MeasureUnit.UND) shouldBe ValidationResult.Invalid(ValidationError.DecimalsNotAllowed(Field.QUANTITY))
            FieldValidators.quantity("1,2345", MeasureUnit.KG) shouldBe ValidationResult.Invalid(ValidationError.TooManyDecimals(Field.QUANTITY, 3))
        }
        test("rechaza cero, negativos, texto y excesos") {
            FieldValidators.quantity("0", MeasureUnit.UND) shouldBe ValidationResult.Invalid(ValidationError.MustBePositive(Field.QUANTITY))
            FieldValidators.quantity("-1", MeasureUnit.UND) shouldBe ValidationResult.Invalid(ValidationError.Negative(Field.QUANTITY))
            FieldValidators.quantity("1e3", MeasureUnit.UND) shouldBe ValidationResult.Invalid(ValidationError.InvalidFormat(Field.QUANTITY))
            FieldValidators.quantity("2000000", MeasureUnit.UND) shouldBe ValidationResult.Invalid(ValidationError.TooLarge(Field.QUANTITY, "1000000"))
        }
        test("el conteo físico admite cero") {
            FieldValidators.quantity("0", MeasureUnit.UND, allowZero = true) shouldBe ValidationResult.Valid(Quantity.ZERO)
        }
    }

    context("importes") {
        test("hasta dos decimales") {
            FieldValidators.money("12,5", Field.SALE_PRICE) shouldBe ValidationResult.Valid(Money(1_250))
            FieldValidators.money("0", Field.SALE_PRICE) shouldBe ValidationResult.Valid(Money(0))
            FieldValidators.money("3.999", Field.SALE_PRICE) shouldBe ValidationResult.Invalid(ValidationError.TooManyDecimals(Field.SALE_PRICE, 2))
            FieldValidators.money("-5", Field.UNIT_COST) shouldBe ValidationResult.Invalid(ValidationError.Negative(Field.UNIT_COST))
        }
    }

    context("prefijos y moneda") {
        test("tres letras, en mayúsculas") {
            FieldValidators.categoryPrefix("beb") shouldBe ValidationResult.Valid("BEB")
            FieldValidators.categoryPrefix("BE1") shouldBe ValidationResult.Invalid(ValidationError.InvalidFormat(Field.CATEGORY_PREFIX))
            FieldValidators.currency("nio") shouldBe ValidationResult.Valid("NIO")
        }
    }
})
