package com.inventaux.inventory.core.validation

/**
 * Base del módulo de validación (docs/ARQUITECTURA.md, sección 7).
 * Las reglas concretas (códigos, GS1, nombres, cantidades, precios) llegan en Fase 1 (E5-1).
 * Los errores son tipados para que la UI muestre mensajes en español desde strings.xml.
 */
sealed interface ValidationError {
    val field: String
}

sealed interface ValidationResult<out T> {
    data class Valid<T>(val value: T) : ValidationResult<T>
    data class Invalid(val errors: List<ValidationError>) : ValidationResult<Nothing> {
        init {
            require(errors.isNotEmpty()) { "Invalid requiere al menos un error" }
        }
    }
}
