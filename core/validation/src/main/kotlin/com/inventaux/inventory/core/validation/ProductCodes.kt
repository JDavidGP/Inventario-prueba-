package com.inventaux.inventory.core.validation

/**
 * Código interno de producto `PPP-LNNNN-C` (docs/ARQUITECTURA.md, sección 8.1, decisión D1).
 *
 * - PPP: prefijo de categoría, 3 letras.
 * - L: letra de la tablet que lo creó (A–Z).
 * - NNNN: secuencia por prefijo y tablet; pasa a 5 dígitos después de 9999.
 * - C: carácter verificador Luhn mod 36 sobre "PPPLNNNN".
 */
data class ProductCode(
    val prefix: String,
    val deviceLetter: Char,
    val sequence: Int,
) {
    init {
        require(PREFIX.matches(prefix)) { "Prefijo inválido: $prefix" }
        require(deviceLetter in 'A'..'Z') { "Letra de tablet inválida: $deviceLetter" }
        require(sequence in 1..MAX_SEQUENCE) { "Secuencia fuera de rango: $sequence" }
    }

    private val body: String get() = prefix + deviceLetter + sequence.toString().padStart(4, '0')

    val checkChar: Char get() = ProductCodes.checkChar(body)

    /** Forma canónica con guiones, la que se guarda en la base: BEB-A0042-7. */
    val value: String get() = "$prefix-$deviceLetter${sequence.toString().padStart(4, '0')}-$checkChar"

    override fun toString() = value

    companion object {
        const val MAX_SEQUENCE = 99_999
        internal val PREFIX = Regex("^[A-Z]{3}$")
    }
}

object ProductCodes {
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val N = 36
    private val COMPACT = Regex("^([A-Z]{3})([A-Z])(\\d{4,5})([0-9A-Z])$")

    /** Quita guiones y espacios y pasa a mayúsculas: " beb-a0042-7 " -> "BEBA00427". */
    fun normalize(input: String): String =
        input.trim().uppercase().filterNot { it == '-' || it.isWhitespace() }

    /** Carácter verificador Luhn mod 36. */
    fun checkChar(body: String): Char {
        var factor = 2
        var sum = 0
        for (i in body.indices.reversed()) {
            val codePoint = ALPHABET.indexOf(body[i])
            require(codePoint >= 0) { "Carácter no permitido en el código: ${body[i]}" }
            var addend = factor * codePoint
            factor = if (factor == 2) 1 else 2
            addend = addend / N + addend % N
            sum += addend
        }
        return ALPHABET[(N - sum % N) % N]
    }

    /** Valida un código escrito a mano (con o sin guiones) y devuelve su forma canónica. */
    fun parse(input: String): ValidationResult<ProductCode> {
        val compact = normalize(input)
        if (compact.isEmpty()) return invalid(ValidationError.Required(Field.PRODUCT_CODE))
        val match = COMPACT.matchEntire(compact) ?: return invalid(ValidationError.InvalidFormat(Field.PRODUCT_CODE))
        val (prefix, letter, digits, check) = match.destructured
        val sequence = digits.toInt()
        // 5 dígitos solo cuando la secuencia supera 9999; "00042" no es una forma válida.
        if (sequence == 0 || (digits.length == 5 && sequence <= 9_999)) {
            return invalid(ValidationError.InvalidFormat(Field.PRODUCT_CODE))
        }
        val code = ProductCode(prefix, letter.single(), sequence)
        if (code.checkChar != check.single()) return invalid(ValidationError.InvalidCheckDigit(Field.PRODUCT_CODE))
        return valid(code)
    }
}
