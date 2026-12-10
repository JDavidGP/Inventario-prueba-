package com.inventaux.inventory.core.model

/** Tipo de movimiento. El signo de la cantidad lo determina el tipo (ADJ admite ambos). */
enum class MovementType { IN, OUT, ADJ }

/** Motivo del movimiento y tipos con los que es compatible. */
enum class MovementReason(val allowedTypes: Set<MovementType>) {
    PURCHASE(setOf(MovementType.IN)),
    RETURN(setOf(MovementType.IN)),
    SALE(setOf(MovementType.OUT)),
    LOSS(setOf(MovementType.OUT)),
    COUNT(setOf(MovementType.ADJ)),
    CORRECTION(setOf(MovementType.ADJ)),
}

/**
 * Movimiento de inventario. Inmutable: nunca se edita ni se borra; un error se corrige con otro movimiento.
 *
 * @property deviceSeq número de secuencia propio de la tablet que lo creó (1, 2, 3…).
 * @property quantity delta con signo, en milésimas (IN > 0, OUT < 0, ADJ ≠ 0).
 * @property unitCost costo unitario en entradas (por unidad entera del producto).
 * @property unitPrice precio unitario en salidas por venta.
 * @property occurredAt fecha y hora local, epoch en milisegundos.
 * @property correctsId movimiento que este corrige (solo en motivo CORRECTION).
 * @property prevHash hash del movimiento anterior de la misma tablet.
 * @property hash SHA-256 de este movimiento (ver MovementHashing en :core:validation).
 */
data class Movement(
    val id: MovementId,
    val deviceId: DeviceId,
    val deviceSeq: Long,
    val productId: ProductId,
    val type: MovementType,
    val reason: MovementReason,
    val quantity: Quantity,
    val unitCost: Money? = null,
    val unitPrice: Money? = null,
    val note: String? = null,
    val occurredAt: Long,
    val correctsId: MovementId? = null,
    val prevHash: String = "",
    val hash: String = "",
)
