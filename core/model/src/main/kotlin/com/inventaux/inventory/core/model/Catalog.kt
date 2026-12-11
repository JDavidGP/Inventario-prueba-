package com.inventaux.inventory.core.model

/** Categoría con su prefijo de 3 letras (se usa en el código interno). */
data class Category(
    val id: CategoryId,
    val prefix: String,
    val name: String,
    val updatedAt: Long,
    val updatedBy: DeviceId,
)

/** Tablet del negocio. La letra (A–Z) identifica a la tablet en los códigos. */
data class Device(
    val id: DeviceId,
    val letter: Char,
    val name: String,
    val isSelf: Boolean,
    val pairedAt: Long,
) {
    /** Número de tablet para el código de barras interno: A = 0, B = 1… */
    val number: Int get() = letter - 'A'
}

/** Configuración del negocio (E1-1). */
data class BusinessSettings(
    val name: String,
    val currency: String,
)
