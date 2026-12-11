package com.inventaux.inventory.core.validation

import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Movement
import java.security.MessageDigest

/**
 * Cadena de hashes por tablet (sección 7.2, E5-4).
 *
 * `hash = SHA-256(campos del movimiento + prev_hash)`. Si alguien modifica, borra o inserta
 * un movimiento directamente en la base, la cadena de esa tablet se rompe.
 */
object MovementHashing {
    /** prev_hash del primer movimiento de cada tablet. */
    val GENESIS: String = "0".repeat(64)

    /**
     * Serialización canónica: cada campo como `longitud:valor`, para que ningún valor
     * (por ejemplo una nota con separadores) pueda hacerse pasar por otro campo.
     */
    fun canonical(m: Movement): String = (listOf(
        m.id.value,
        m.deviceId.value,
        m.deviceSeq.toString(),
        m.productId.value,
        m.type.name,
        m.reason.name,
        m.quantity.milli.toString(),
        m.unitCost?.cents?.toString(),
        m.unitPrice?.cents?.toString(),
        m.note,
        m.occurredAt.toString(),
        m.correctsId?.value,
        m.prevHash,
    ) + legacyCompatibleExtras(m)).joinToString(separator = "") { value -> if (value == null) "-;" else "${value.length}:$value;" }

    /**
     * Campos de lotes (ubicación y fecha de entrega). Solo entran en el hash si tienen valor, para que
     * los movimientos anteriores a los lotes conserven el mismo hash y la cadena siga válida.
     */
    private fun legacyCompatibleExtras(m: Movement): List<String?> =
        if (m.location == null && m.deliveredOn == null) emptyList() else listOf(m.location?.name, m.deliveredOn?.toString())

    fun compute(m: Movement): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical(m).toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /** Devuelve el movimiento con su hash calculado sobre su prev_hash. */
    fun seal(m: Movement): Movement = m.copy(hash = compute(m))

    /** Problema encontrado al verificar la cadena de una tablet. */
    sealed interface ChainProblem {
        val deviceId: DeviceId
        val deviceSeq: Long

        /** El contenido no coincide con su hash: el movimiento fue modificado. */
        data class Tampered(override val deviceId: DeviceId, override val deviceSeq: Long) : ChainProblem

        /** El prev_hash no apunta al movimiento anterior: se borró o insertó uno. */
        data class BrokenLink(override val deviceId: DeviceId, override val deviceSeq: Long) : ChainProblem

        /** Falta una secuencia: se borró un movimiento. */
        data class Gap(override val deviceId: DeviceId, override val deviceSeq: Long) : ChainProblem
    }

    /**
     * Verifica la cadena completa de una tablet.
     * @param movements movimientos de una sola tablet, en cualquier orden.
     */
    fun verifyChain(movements: List<Movement>): List<ChainProblem> {
        val sorted = movements.sortedBy { it.deviceSeq }
        val problems = mutableListOf<ChainProblem>()
        var expectedPrev = GENESIS
        var expectedSeq = 1L
        for (m in sorted) {
            require(m.deviceId == sorted.first().deviceId) { "verifyChain recibe movimientos de una sola tablet" }
            if (m.deviceSeq != expectedSeq) problems += ChainProblem.Gap(m.deviceId, m.deviceSeq)
            if (m.prevHash != expectedPrev) problems += ChainProblem.BrokenLink(m.deviceId, m.deviceSeq)
            if (compute(m) != m.hash) problems += ChainProblem.Tampered(m.deviceId, m.deviceSeq)
            expectedPrev = m.hash
            expectedSeq = m.deviceSeq + 1
        }
        return problems
    }
}
