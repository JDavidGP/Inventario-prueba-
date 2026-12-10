package com.inventaux.inventory.core.validation

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.property.Arb
import io.kotest.property.arbitrary.char
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.pattern
import io.kotest.property.checkAll

class ProductCodesTest : FunSpec({

    test("formatea con guiones y secuencia de 4 dígitos") {
        val code = ProductCode("BEB", 'A', 42)
        code.value.substring(0, 10) shouldBe "BEB-A0042-"
        code.value.length shouldBe 11
    }

    test("pasa a 5 dígitos después de 9999") {
        ProductCode("BEB", 'A', 10_000).value.substring(0, 11) shouldBe "BEB-A10000-"
    }

    test("acepta el código con o sin guiones, en minúsculas y con espacios") {
        val code = ProductCode("FER", 'B', 7)
        val compact = code.value.replace("-", "").lowercase()
        ProductCodes.parse(" $compact ") shouldBe ValidationResult.Valid(code)
        ProductCodes.parse(code.value) shouldBe ValidationResult.Valid(code)
    }

    test("rechaza formato inválido") {
        listOf("BE-A0001-X", "BEBA001X", "BEB-10001-X", "BEB-A00001-X", "BEB-A0000-0", "").forEach { input ->
            ProductCodes.parse(input).shouldBeInstanceOf<ValidationResult.Invalid>()
        }
    }

    test("detecta cualquier error de un carácter") {
        checkAll(Arb.pattern("[A-Z]{3}"), Arb.char('A'..'Z'), Arb.int(1..9_999), Arb.int(0..8)) { prefix, letter, seq, pos ->
            val compact = ProductCode(prefix, letter, seq).value.replace("-", "")
            val original = compact[pos]
            val replacement = if (original.isDigit()) (if (original == '9') '0' else original + 1) else (if (original == 'Z') 'A' else original + 1)
            // Mantener la forma (letra por letra, dígito por dígito) para que el error llegue al verificador.
            val typo = compact.replaceRange(pos, pos + 1, replacement.toString())
            ProductCodes.parse(typo).shouldBeInstanceOf<ValidationResult.Invalid>()
        }
    }

    test("detecta el intercambio de dos caracteres vecinos distintos") {
        checkAll(Arb.pattern("[A-Z]{3}"), Arb.char('A'..'Z'), Arb.int(1..9_999), Arb.int(4..6)) { prefix, letter, seq, pos ->
            val compact = ProductCode(prefix, letter, seq).value.replace("-", "")
            if (compact[pos] != compact[pos + 1]) {
                val swapped = compact.substring(0, pos) + compact[pos + 1] + compact[pos] + compact.substring(pos + 2)
                ProductCodes.parse(swapped).shouldBeInstanceOf<ValidationResult.Invalid>()
            }
        }
    }
})
