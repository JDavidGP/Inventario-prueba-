package com.inventaux.inventory.core.engine

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/** División entera con redondeo bancario (half-even). Se usa solo al final de cada operación. */
internal fun divideHalfEven(numerator: BigInteger, denominator: BigInteger): Long {
    require(denominator.signum() != 0) { "División entre cero" }
    return BigDecimal(numerator)
        .divide(BigDecimal(denominator), 0, RoundingMode.HALF_EVEN)
        .longValueExact()
}

internal fun Long.big(): BigInteger = BigInteger.valueOf(this)
