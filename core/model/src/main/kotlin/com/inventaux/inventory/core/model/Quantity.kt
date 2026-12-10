package com.inventaux.inventory.core.model

/**
 * Cantidad en milésimas de la unidad del producto (entero). 1,5 kg = Quantity(1500).
 * Puede ser negativa cuando representa un delta de salida o un stock negativo tras sincronizar.
 */
@JvmInline
value class Quantity(val milli: Long) : Comparable<Quantity> {
    operator fun plus(other: Quantity) = Quantity(Math.addExact(milli, other.milli))
    operator fun minus(other: Quantity) = Quantity(Math.subtractExact(milli, other.milli))
    operator fun unaryMinus() = Quantity(Math.negateExact(milli))
    override fun compareTo(other: Quantity) = milli.compareTo(other.milli)
    override fun toString() = "Quantity($milli)"

    val isPositive get() = milli > 0
    val isNegative get() = milli < 0
    val isZero get() = milli == 0L

    companion object {
        const val SCALE = 1000L
        val ZERO = Quantity(0)

        /** Cantidad de unidades enteras: units(3) = Quantity(3000). */
        fun units(units: Long) = Quantity(Math.multiplyExact(units, SCALE))
    }
}
