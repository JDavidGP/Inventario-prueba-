package com.inventaux.inventory.core.model

/**
 * Producto del catálogo.
 *
 * @property code código interno `PPP-LNNNN-C` (formato y verificador llegan en Fase 1, E2-2).
 * @property barcode código de barras del fabricante o interno, si existe.
 * @property sellsFromStorage true si el producto se vende directo del almacén, sin pasar por exhibición.
 */
data class Product(
    val id: ProductId,
    val code: String,
    val barcode: String?,
    val name: String,
    val categoryId: CategoryId,
    val unit: MeasureUnit,
    val salePrice: Money,
    val minStock: Quantity,
    val archived: Boolean = false,
    val sellsFromStorage: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val updatedBy: DeviceId,
)
