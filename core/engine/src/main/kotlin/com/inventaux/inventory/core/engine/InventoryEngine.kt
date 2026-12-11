package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.MeasureUnit
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import java.math.BigInteger

/**
 * Motor de cálculo del inventario (docs/ARQUITECTURA.md, sección 5).
 *
 * Kotlin puro, sin base de datos ni Android, determinista: recibe datos y devuelve resultados.
 * Toda la aritmética es entera (centavos y milésimas) con redondeo half-even al final de cada operación.
 */
object InventoryEngine {

    /**
     * Orden canónico de los movimientos: fecha, luego tablet y secuencia como desempate.
     * Todas las tablets ordenan igual, así el costo promedio es el mismo en todas aunque
     * los movimientos lleguen en distinto orden por la sincronización.
     */
    val canonicalOrder: Comparator<Movement> =
        compareBy<Movement>({ it.occurredAt }, { it.deviceId.value }, { it.deviceSeq })

    /** Stock actual: suma de las cantidades. No depende del orden. */
    fun stockOf(movements: Iterable<Movement>): Quantity =
        movements.fold(Quantity.ZERO) { acc, m -> acc + m.stockDelta }

    /** Recalcula el estado completo de un producto a partir de todos sus movimientos. */
    fun replay(movements: Iterable<Movement>): StockState =
        movements.sortedWith(canonicalOrder).fold(StockState.EMPTY, ::applyMovement)

    /**
     * Cálculo incremental: aplica un movimiento al estado actual sin releer el historial.
     * Válido cuando el movimiento es posterior (en orden canónico) a los ya aplicados;
     * si llega uno anterior (sincronización), usar [replay].
     */
    fun applyMovement(state: StockState, movement: Movement): StockState {
        val lastAt = state.lastMovementAt
        return StockState(
            quantity = state.quantity + movement.stockDelta,
            averageCost = averageCost(state, movement),
            lastMovementAt = if (lastAt == null) movement.occurredAt else maxOf(lastAt, movement.occurredAt),
        )
    }

    /**
     * Costo promedio ponderado después de aplicar [movement] (D3).
     *
     * - Solo una entrada (IN) con costo unitario cambia el promedio:
     *   `(stock × promedio + cantidad × costo) / (stock + cantidad)`.
     * - Si el stock previo es cero o negativo, el promedio pasa a ser el costo de la entrada.
     * - Salidas, ajustes y entradas sin costo (p. ej. devolución) no cambian el promedio.
     */
    fun averageCost(state: StockState, movement: Movement): Money {
        val unitCost = movement.unitCost
        if (movement.type != MovementType.IN || unitCost == null || !movement.quantity.isPositive) {
            return state.averageCost
        }
        val previous = state.quantity.milli
        if (previous <= 0) return unitCost

        val incoming = movement.quantity.milli
        val numerator = previous.big() * state.averageCost.cents.big() + incoming.big() * unitCost.cents.big()
        val denominator = previous.big() + incoming.big()
        return Money(divideHalfEven(numerator, denominator))
    }

    /**
     * Valor del inventario a costo promedio y a precio de venta.
     * Los productos con stock negativo o cero no suman (no se valoriza un faltante).
     */
    fun inventoryValue(items: Iterable<ValuationItem>): InventoryValue {
        var atCost = BigInteger.ZERO
        var atPrice = BigInteger.ZERO
        for (item in items) {
            val qty = item.state.quantity.milli
            if (qty <= 0) continue
            atCost += qty.big() * item.state.averageCost.cents.big()
            atPrice += qty.big() * item.salePrice.cents.big()
        }
        val scale = Quantity.SCALE.big()
        return InventoryValue(
            atCost = Money(divideHalfEven(atCost, scale)),
            atSalePrice = Money(divideHalfEven(atPrice, scale)),
        )
    }

    /** Margen absoluto y porcentual sobre el precio de venta. */
    fun margin(price: Money, cost: Money): Margin {
        val absolute = price - cost
        val percent = if (price.cents == 0L) {
            null
        } else {
            divideHalfEven(absolute.cents.big() * 10_000L.big(), price.cents.big())
        }
        return Margin(absolute, percent)
    }

    /**
     * Diferencia entre el conteo físico y el stock calculado, para registrar un ajuste (ADJ, motivo COUNT).
     * Devuelve null si no hay diferencia.
     */
    fun adjustmentFor(counted: Quantity, current: Quantity): Quantity? {
        require(!counted.isNegative) { "El conteo físico no puede ser negativo" }
        val delta = counted - current
        return if (delta.isZero) null else delta
    }

    /** Verifica si hay stock suficiente para una salida de [requested] (cantidad positiva). */
    fun checkAvailability(state: StockState, requested: Quantity, policy: NegativeStockPolicy): Availability {
        require(requested.isPositive) { "La cantidad solicitada debe ser mayor que cero" }
        if (policy == NegativeStockPolicy.ALLOW || requested <= state.quantity) return Availability.Ok
        return Availability.InsufficientStock(available = state.quantity, requested = requested)
    }

    /**
     * Productos agotados (stock ≤ 0) o bajo su mínimo (stock ≤ mínimo, cuando el mínimo es mayor que cero).
     * Primero los agotados y luego los bajo mínimo, conservando el orden de entrada.
     */
    fun belowMinimum(levels: Iterable<StockLevel>): List<StockAlert> {
        val alerts = levels.mapNotNull { level ->
            when {
                level.quantity.milli <= 0 -> StockAlert(level.productId, StockAlertKind.OUT_OF_STOCK, level.quantity)
                level.minStock.isPositive && level.quantity <= level.minStock ->
                    StockAlert(level.productId, StockAlertKind.BELOW_MINIMUM, level.quantity)
                else -> null
            }
        }
        return alerts.sortedBy { it.kind.ordinal }
    }

    /**
     * Convierte una cantidad entre unidades compatibles (kg↔g, lt↔ml).
     * Devuelve null si las unidades no son convertibles (p. ej. UND↔KG, o CJA↔UND, que depende del producto).
     */
    fun convert(quantity: Quantity, from: MeasureUnit, to: MeasureUnit): Quantity? {
        if (from == to) return quantity
        val factor = conversionFactor(from, to) ?: return null
        return if (factor > 0) {
            Quantity(Math.multiplyExact(quantity.milli, factor))
        } else {
            Quantity(divideHalfEven(quantity.milli.big(), (-factor).big()))
        }
    }

    /** Factor positivo = multiplicar; negativo = dividir. */
    private fun conversionFactor(from: MeasureUnit, to: MeasureUnit): Long? = when (from to to) {
        MeasureUnit.KG to MeasureUnit.G, MeasureUnit.LT to MeasureUnit.ML -> 1000L
        MeasureUnit.G to MeasureUnit.KG, MeasureUnit.ML to MeasureUnit.LT -> -1000L
        else -> null
    }
}
