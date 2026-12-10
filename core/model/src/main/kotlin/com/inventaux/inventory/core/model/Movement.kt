package com.inventaux.inventory.core.model

/**
 * Tipo de movimiento. El signo de la cantidad lo determina el tipo (ADJ admite ambos).
 * TRANSFER (traslado entre almacén y exhibición) lleva la cantidad movida en positivo y no cambia el stock total.
 */
enum class MovementType { IN, OUT, ADJ, TRANSFER }

/** Dónde está la mercancía: guardada en el almacén o a la venta en exhibición. */
enum class StockLocation { STORAGE, DISPLAY }

/** Motivo del movimiento y tipos con los que es compatible. */
enum class MovementReason(val allowedTypes: Set<MovementType>) {
    PURCHASE(setOf(MovementType.IN)),
    RETURN(setOf(MovementType.IN)),
    SALE(setOf(MovementType.OUT)),
    LOSS(setOf(MovementType.OUT)),
    COUNT(setOf(MovementType.ADJ)),
    RELOCATE(setOf(MovementType.TRANSFER)),
    CORRECTION(setOf(MovementType.ADJ, MovementType.TRANSFER)),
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
 * @property location ubicación del movimiento: dónde llega una entrada, de dónde sale una salida o a dónde va un
 *   traslado. null en movimientos anteriores a los lotes: se tratan como exhibición.
 * @property deliveredOn fecha de entrega de una entrada (día calendario, medianoche UTC en milisegundos).
 *   null = la fecha del movimiento.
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
    val location: StockLocation? = null,
    val deliveredOn: Long? = null,
    val prevHash: String = "",
    val hash: String = "",
) {
    /** Efecto en el stock total del producto: un traslado solo cambia de lugar la mercancía. */
    val stockDelta: Quantity get() = if (type == MovementType.TRANSFER) Quantity.ZERO else quantity
}
