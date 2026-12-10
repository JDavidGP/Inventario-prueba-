package com.inventaux.inventory.core.domain.repository

/** Hora actual (epoch ms). Se inyecta para poder probar con un reloj fijo. */
fun interface TimeProvider {
    fun now(): Long
}

/** Generador de identificadores globales (UUID). */
fun interface IdGenerator {
    fun newId(): String
}
