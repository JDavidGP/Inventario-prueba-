package com.inventaux.inventory.core.model

/** Identificador global (UUID) de una tablet del negocio. */
@JvmInline
value class DeviceId(val value: String)

/** Identificador global (UUID) de un producto. */
@JvmInline
value class ProductId(val value: String)

/** Identificador global (UUID) de una categoría. */
@JvmInline
value class CategoryId(val value: String)

/** Identificador global (UUID) de un movimiento. */
@JvmInline
value class MovementId(val value: String)
