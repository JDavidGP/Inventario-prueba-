package com.inventaux.inventory.core.validation

/**
 * Códigos de barras GS1 (EAN-8, UPC-A, EAN-13, GTIN-14) y código interno EAN-13 con prefijo 20 (D2).
 */
object Barcodes {
    private val ALLOWED_LENGTHS = setOf(8, 12, 13, 14)

    /** Dígito verificador GS1 (módulo 10, pesos 3 y 1 desde la derecha) para los dígitos de datos. */
    fun checkDigit(data: String): Int {
        require(data.isNotEmpty() && data.all { it in '0'..'9' }) { "Solo dígitos" }
        var sum = 0
        data.reversed().forEachIndexed { i, c -> sum += (c - '0') * if (i % 2 == 0) 3 else 1 }
        return (10 - sum % 10) % 10
    }

    fun validate(input: String): ValidationResult<String> {
        val code = input.trim()
        if (code.isEmpty()) return invalid(ValidationError.Required(Field.BARCODE))
        if (!code.all { it in '0'..'9' }) return invalid(ValidationError.InvalidCharacters(Field.BARCODE))
        if (code.length !in ALLOWED_LENGTHS) return invalid(ValidationError.InvalidFormat(Field.BARCODE))
        if (checkDigit(code.dropLast(1)) != code.last() - '0') return invalid(ValidationError.InvalidCheckDigit(Field.BARCODE))
        return valid(code)
    }

    /**
     * EAN-13 interno de circulación restringida: `2 0 D NNNNNNNNN C`.
     * @param deviceNumber número de tablet 0–9 (A = 0, B = 1…).
     * @param sequence secuencia de 9 dígitos por tablet.
     */
    fun internalEan13(deviceNumber: Int, sequence: Long): String {
        require(deviceNumber in 0..9) { "El código interno admite tablets 0–9" }
        require(sequence in 1..999_999_999L) { "Secuencia fuera de rango" }
        val data = "20$deviceNumber" + sequence.toString().padStart(9, '0')
        return data + checkDigit(data)
    }

    fun isInternal(code: String): Boolean = code.length == 13 && code.startsWith("20")
}
