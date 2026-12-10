package com.inventaux.inventory.core.data.repository

import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity

internal fun MovementEntity.toModel() = Movement(
    id = MovementId(id),
    deviceId = DeviceId(deviceId),
    deviceSeq = deviceSeq,
    productId = ProductId(productId),
    type = MovementType.valueOf(type),
    reason = MovementReason.valueOf(reason),
    quantity = Quantity(quantity),
    unitCost = unitCost?.let(::Money),
    unitPrice = unitPrice?.let(::Money),
    note = note,
    occurredAt = occurredAt,
    prevHash = prevHash,
    hash = hash,
)
