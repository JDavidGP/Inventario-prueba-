package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Quantity

/**
 * Criterios para decidir que un lote "no se mueve".
 *
 * @property slowAfterDays días en exhibición (o sin exhibirse) a partir de los cuales se evalúa el lote.
 * @property minSoldBasisPoints porcentaje mínimo vendido pasado ese plazo, en centésimas de punto (5000 = 50 %).
 */
data class RotationPolicy(
    val slowAfterDays: Int = 30,
    val minSoldBasisPoints: Long = 5_000,
)

enum class LotStatus {
    /** Ya no queda mercancía del lote. */
    SOLD_OUT,

    /** Está en exhibición y se vende a buen ritmo, o aún es pronto para juzgarlo. */
    SELLING,

    /** Lleva el plazo en exhibición y vendió menos de lo esperado. */
    SLOW,

    /** Sigue en almacén y todavía no pasa el plazo. */
    IN_STORAGE,

    /** Pasó el plazo desde la entrega y nunca se exhibió. */
    STUCK_IN_STORAGE,
}

/**
 * Seguimiento de un lote (docs/DISENO-LOTES.md, sección 3).
 *
 * @property daysToDisplay días entre la entrega y el inicio de la exhibición; null si no se exhibió.
 * @property daysOnDisplay días en exhibición hasta agotarse (o hasta hoy); null si no se exhibió.
 * @property soldMilliPerDay milésimas vendidas por día de exhibición.
 * @property soldBasisPoints porcentaje vendido de lo recibido, en centésimas de punto.
 * @property tiedCapital costo de lo que queda sin vender; null si el lote no tiene costo.
 */
data class LotRotation(
    val lot: LotState,
    val status: LotStatus,
    val daysToDisplay: Long?,
    val daysOnDisplay: Long?,
    val daysToSellOut: Long?,
    val soldMilliPerDay: Long,
    val soldBasisPoints: Long,
    val tiedCapital: Money?,
)

object RotationAnalyzer {
    private const val DAY_MS = 86_400_000L

    private fun days(from: Long, to: Long) = ((to - from) / DAY_MS).coerceAtLeast(0)

    fun analyze(lot: LotState, now: Long, policy: RotationPolicy = RotationPolicy()): LotRotation {
        val shown = lot.displayedSince
        val end = lot.soldOutAt ?: now
        val daysOnDisplay = shown?.let { days(it, end) }
        val received = lot.received.milli
        val soldBp = if (received <= 0) 0L else divideHalfEven(lot.sold.milli.big() * 10_000L.big(), received.big())
        val perDay = if (daysOnDisplay == null) 0L else lot.sold.milli / maxOf(1L, daysOnDisplay)
        val status = when {
            lot.remaining.milli <= 0 -> LotStatus.SOLD_OUT
            shown == null ->
                if (days(lot.deliveredOn, now) >= policy.slowAfterDays) LotStatus.STUCK_IN_STORAGE else LotStatus.IN_STORAGE
            daysOnDisplay!! >= policy.slowAfterDays && soldBp < policy.minSoldBasisPoints -> LotStatus.SLOW
            else -> LotStatus.SELLING
        }
        val capital = lot.unitCost?.let { cost ->
            Money(divideHalfEven(lot.remaining.milli.coerceAtLeast(0).big() * cost.cents.big(), Quantity.SCALE.big()))
        }
        return LotRotation(
            lot = lot,
            status = status,
            daysToDisplay = shown?.let { days(lot.deliveredOn, it) },
            daysOnDisplay = daysOnDisplay,
            daysToSellOut = if (lot.soldOutAt != null) days(lot.deliveredOn, lot.soldOutAt) else null,
            soldMilliPerDay = perDay,
            soldBasisPoints = soldBp,
            tiedCapital = capital,
        )
    }

    fun analyze(ledger: LotLedger, now: Long, policy: RotationPolicy = RotationPolicy()): List<LotRotation> =
        ledger.lots.map { analyze(it, now, policy) }
}
