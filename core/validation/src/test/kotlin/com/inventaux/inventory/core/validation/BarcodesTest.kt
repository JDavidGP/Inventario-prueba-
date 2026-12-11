package com.inventaux.inventory.core.validation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class BarcodesTest : FunSpec({

    test("acepta EAN-13, UPC-A, EAN-8 y GTIN-14 válidos") {
        listOf("4006381333931", "036000291452", "96385074", "10614141000415").forEach {
            Barcodes.validate(it) shouldBe ValidationResult.Valid(it)
        }
    }

    test("rechaza verificador incorrecto, letras y longitudes no GS1") {
        Barcodes.validate("4006381333932") shouldBe ValidationResult.Invalid(ValidationError.InvalidCheckDigit(Field.BARCODE))
        Barcodes.validate("40063A1333931") shouldBe ValidationResult.Invalid(ValidationError.InvalidCharacters(Field.BARCODE))
        Barcodes.validate("12345") shouldBe ValidationResult.Invalid(ValidationError.InvalidFormat(Field.BARCODE))
        Barcodes.validate(" ") shouldBe ValidationResult.Invalid(ValidationError.Required(Field.BARCODE))
    }

    test("genera EAN-13 interno con prefijo 20, número de tablet y verificador válido") {
        val code = Barcodes.internalEan13(deviceNumber = 1, sequence = 42)
        code.length shouldBe 13
        code.substring(0, 12) shouldBe "201000000042"
        Barcodes.validate(code) shouldBe ValidationResult.Valid(code)
        Barcodes.isInternal(code) shouldBe true
    }
})
