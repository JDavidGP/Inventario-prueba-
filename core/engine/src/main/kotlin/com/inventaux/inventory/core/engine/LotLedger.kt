package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation

/**
 * Estado de un lote: una entrada de mercancía con sus cantidades y fechas (docs/DISENO-LOTES.md).
 *
 * @property lotId identificador del lote: el del movimiento de entrada que lo creó.
 * @property deliveredOn fecha de entrega (día calendario en milisegundos UTC, o la fecha del movimiento).
 * @property displayedSince cuándo pasó a exhibición por primera vez; null si nunca se exhibió.
 * @property soldOutAt cuándo quedó en cero; null si aún queda mercancía.
 */
data class LotState(
    val lotId: MovementId,
    val deliveredOn: Long,
    val unitCost: Money?,
    val received: Quantity,
    val storage: Quantity,
    val display: Quantity,
    val sold: Quantity,
    val lost: Quantity,
    val adjusted: Quantity,
    val displayedSince: Long?,
    val soldOutAt: Long?,
) {
    val remaining: Quantity get() = storage + display
    fun at(location: StockLocation): Quantity = if (location == StockLocation.STORAGE) storage else display
}

/**
 * Resultado de reproducir los movimientos de un producto por lotes.
 *
 * @property lots lotes del más antiguo al más nuevo (orden PEPS).
 * @property shortfall mercancía que un movimiento pedía mover y no existía (solo tras sincronizar).
 */
data class LotLedger(val lots: List<LotState>, val shortfall: Quantity) {
    fun quantityAt(location: StockLocation): Quantity =
        lots.fold(Quantity.ZERO) { acc, lot -> acc + lot.at(location) }

    val total: Quantity get() = quantityAt(StockLocation.STORAGE) + quantityAt(StockLocation.DISPLAY)

    companion object {
        val EMPTY = LotLedger(emptyList(), Quantity.ZERO)
    }
}

/**
 * Reparte las existencias de un producto en lotes y ubicaciones, reproduciendo sus movimientos en orden canónico.
 *
 * - Una entrada crea un lote. Una salida descuenta del lote más antiguo con mercancía en su ubicación (PEPS).
 * - Un traslado mueve mercancía entre almacén y exhibición, también del lote más antiguo.
 * - Un conteo suma al lote más nuevo o resta del más antiguo.
 * - Una corrección deshace exactamente lo que hizo el movimiento corregido, en los mismos lotes.
 * - Los movimientos sin ubicación (anteriores a los lotes) cuentan como exhibición.
 *
 * El resultado es determinista: todas las tablets obtienen el mismo reparto con los mismos movimientos.
 */
object LotEngine {

    private enum class Counter { SOLD, LOST, ADJUSTED, RECEIVED, NONE }

    /** Cambio aplicado a la cantidad de un lote en una ubicación, para poder deshacerlo en una corrección. */
    private data class Change(val lot: MutableLot, val location: StockLocation, val delta: Long, val counter: Counter)

    private class MutableLot(
        val lotId: MovementId,
        val order: Int,
        val deliveredOn: Long,
        val unitCost: Money?,
    ) {
        var received = 0L
        var storage = 0L
        var display = 0L
        var sold = 0L
        var lost = 0L
        var adjusted = 0L
        var displayedSince: Long? = null
        var soldOutAt: Long? = null

        val remaining get() = storage + display
        fun at(location: StockLocation) = if (location == StockLocation.STORAGE) storage else display
        fun add(location: StockLocation, delta: Long) {
            if (location == StockLocation.STORAGE) storage += delta else display += delta
        }

        fun toState() = LotState(
            lotId, deliveredOn, unitCost, Quantity(received), Quantity(storage), Quantity(display),
            Quantity(sold), Quantity(lost), Quantity(adjusted), displayedSince, soldOutAt,
        )
    }

    fun replay(movements: Iterable<Movement>): LotLedger {
        val sorted = movements.sortedWith(InventoryEngine.canonicalOrder)
        val byId = sorted.associateBy { it.id }
        val lots = ArrayList<MutableLot>()
        val changes = HashMap<MovementId, List<Change>>()
        var shortfall = 0L

        fun fifo(): List<MutableLot> = lots.sortedWith(compareBy({ it.deliveredOn }, { it.order }))

        fun newLot(m: Movement): MutableLot =
            MutableLot(m.id, lots.size, m.deliveredOn ?: m.occurredAt, m.unitCost).also { lots += it }

        fun apply(change: Change, at: Long) {
            val lot = change.lot
            lot.add(change.location, change.delta)
            when (change.counter) {
                Counter.SOLD -> lot.sold -= change.delta
                Counter.LOST -> lot.lost -= change.delta
                Counter.ADJUSTED -> lot.adjusted += change.delta
                Counter.RECEIVED -> lot.received += change.delta
                Counter.NONE -> Unit
            }
            if (change.location == StockLocation.DISPLAY && change.delta > 0 && lot.displayedSince == null) {
                lot.displayedSince = at
            }
            lot.soldOutAt = if (lot.remaining <= 0 && lot.received > 0) lot.soldOutAt ?: at else null
        }

        /** Descuenta de los lotes más antiguos; lo que no alcanza se anota como faltante. */
        fun take(location: StockLocation, amount: Long, counter: Counter, at: Long): List<Change> {
            var left = amount
            val out = ArrayList<Change>()
            for (lot in fifo()) {
                if (left == 0L) break
                val available = lot.at(location)
                if (available <= 0) continue
                val x = minOf(available, left)
                val change = Change(lot, location, -x, counter)
                apply(change, at)
                out += change
                left -= x
            }
            shortfall += left
            return out
        }

        for (m in sorted) {
            val location = m.location ?: StockLocation.DISPLAY
            val q = m.quantity.milli
            val original = m.correctsId?.let { byId[it] }
            val undo = original?.let { changes[it.id] }
            if (original != null && undo != null) {
                // Corrección: se deshace lo que hizo el movimiento original, en los mismos lotes.
                for (c in undo.reversed()) {
                    val size = kotlin.math.abs(c.delta)
                    val room = if (c.delta > 0) minOf(c.delta, c.lot.at(c.location).coerceAtLeast(0)) else size
                    if (room < size) shortfall += size - room
                    val inverse = if (c.delta > 0) -room else room
                    if (inverse != 0L) apply(Change(c.lot, c.location, inverse, c.counter), m.occurredAt)
                    if (original.type == MovementType.TRANSFER && c.location == StockLocation.DISPLAY && c.delta > 0 &&
                        c.lot.display == 0L && c.lot.sold == 0L
                    ) {
                        c.lot.displayedSince = null
                    }
                }
                continue
            }
            when (m.type) {
                MovementType.IN -> {
                    val lot = newLot(m)
                    val change = Change(lot, location, q, Counter.RECEIVED)
                    apply(change, m.occurredAt)
                    changes[m.id] = listOf(change)
                }
                MovementType.OUT -> {
                    val counter = if (m.reason == MovementReason.SALE) Counter.SOLD else Counter.LOST
                    changes[m.id] = take(location, -q, counter, m.occurredAt)
                }
                MovementType.TRANSFER -> {
                    val source = if (location == StockLocation.DISPLAY) StockLocation.STORAGE else StockLocation.DISPLAY
                    val moved = take(source, q, Counter.NONE, m.occurredAt)
                    val arrived = moved.map { Change(it.lot, location, -it.delta, Counter.NONE).also { c -> apply(c, m.occurredAt) } }
                    changes[m.id] = moved + arrived
                }
                MovementType.ADJ -> {
                    if (q > 0) {
                        val lot = fifo().lastOrNull() ?: newLot(m)
                        val counter = if (lot.lotId == m.id) Counter.RECEIVED else Counter.ADJUSTED
                        val change = Change(lot, location, q, counter)
                        apply(change, m.occurredAt)
                        changes[m.id] = listOf(change)
                    } else {
                        changes[m.id] = take(location, -q, Counter.ADJUSTED, m.occurredAt)
                    }
                }
            }
        }
        return LotLedger(fifo().map { it.toState() }, Quantity(shortfall))
    }
}
