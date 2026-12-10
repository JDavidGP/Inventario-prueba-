package com.inventaux.inventory.core.engine

import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity

internal val PRODUCT = ProductId("p-1")
internal val TABLET_A = DeviceId("device-a")
internal val TABLET_B = DeviceId("device-b")

private var nextSeq = 0L

internal fun entry(units: Long, costCents: Long?, at: Long = 0, device: DeviceId = TABLET_A, seq: Long = ++nextSeq) =
    movement(MovementType.IN, MovementReason.PURCHASE, Quantity.units(units), costCents?.let(::Money), null, at, device, seq)

internal fun sale(units: Long, priceCents: Long = 0, at: Long = 0, device: DeviceId = TABLET_A, seq: Long = ++nextSeq) =
    movement(MovementType.OUT, MovementReason.SALE, -Quantity.units(units), null, Money(priceCents), at, device, seq)

internal fun adjustment(milli: Long, at: Long = 0, device: DeviceId = TABLET_A, seq: Long = ++nextSeq) =
    movement(MovementType.ADJ, MovementReason.COUNT, Quantity(milli), null, null, at, device, seq)

internal fun movement(
    type: MovementType,
    reason: MovementReason,
    quantity: Quantity,
    unitCost: Money?,
    unitPrice: Money?,
    at: Long,
    device: DeviceId,
    seq: Long,
) = Movement(
    id = MovementId("${device.value}-$seq"),
    deviceId = device,
    deviceSeq = seq,
    productId = PRODUCT,
    type = type,
    reason = reason,
    quantity = quantity,
    unitCost = unitCost,
    unitPrice = unitPrice,
    occurredAt = at,
)
