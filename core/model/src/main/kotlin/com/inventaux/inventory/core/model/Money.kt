package com.inventaux.inventory.core.model

/**
 * Importe en centavos (entero, sin coma flotante). 12,50 = Money(1250).
 */
@JvmInline
value class Money(val cents: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(Math.addExact(cents, other.cents))
    operator fun minus(other: Money) = Money(Math.subtractExact(cents, other.cents))
    operator fun unaryMinus() = Money(Math.negateExact(cents))
    override fun compareTo(other: Money) = cents.compareTo(other.cents)
    override fun toString() = "Money($cents)"

    companion object {
        val ZERO = Money(0)
    }
}
