package com.ccjd.inventario.core.data.repository

import com.ccjd.inventario.core.database.dao.HistoryRow
import com.ccjd.inventario.core.database.dao.ProductRow
import com.ccjd.inventario.core.database.entity.CategoryEntity
import com.ccjd.inventario.core.database.entity.DeviceEntity
import com.ccjd.inventario.core.database.entity.MovementEntity
import com.ccjd.inventario.core.database.entity.ProductEntity
import com.ccjd.inventario.core.database.entity.ProductStockEntity
import com.ccjd.inventario.core.domain.model.MovementEntry
import com.ccjd.inventario.core.domain.model.ProductWithStock
import com.ccjd.inventario.core.engine.StockState
import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import com.ccjd.inventario.core.model.Device
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.model.MeasureUnit
import com.ccjd.inventario.core.model.Money
import com.ccjd.inventario.core.model.Movement
import com.ccjd.inventario.core.model.MovementId
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.MovementType
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.model.Quantity
import com.ccjd.inventario.core.model.StockLocation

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
    correctsId = correctsId?.let(::MovementId),
    location = location?.let(StockLocation::valueOf),
    deliveredOn = deliveredOn,
    prevHash = prevHash,
    hash = hash,
)

internal fun Movement.toEntity() = MovementEntity(
    id = id.value,
    deviceId = deviceId.value,
    deviceSeq = deviceSeq,
    productId = productId.value,
    type = type.name,
    reason = reason.name,
    quantity = quantity.milli,
    unitCost = unitCost?.cents,
    unitPrice = unitPrice?.cents,
    note = note,
    occurredAt = occurredAt,
    prevHash = prevHash,
    hash = hash,
    correctsId = correctsId?.value,
    location = location?.name,
    deliveredOn = deliveredOn,
)

internal fun ProductEntity.toModel() = Product(
    id = ProductId(id),
    code = code,
    barcode = barcode,
    name = name,
    categoryId = CategoryId(categoryId),
    unit = MeasureUnit.valueOf(unit),
    salePrice = Money(salePrice),
    minStock = Quantity(minStock),
    archived = archived,
    sellsFromStorage = sellsFromStorage,
    createdAt = createdAt,
    updatedAt = updatedAt,
    updatedBy = DeviceId(updatedBy),
)

internal fun Product.toEntity() = ProductEntity(
    id = id.value,
    code = code,
    barcode = barcode,
    name = name,
    categoryId = categoryId.value,
    unit = unit.name,
    salePrice = salePrice.cents,
    minStock = minStock.milli,
    archived = archived,
    sellsFromStorage = sellsFromStorage,
    createdAt = createdAt,
    updatedAt = updatedAt,
    updatedBy = updatedBy.value,
)

internal fun ProductRow.toModel() = ProductWithStock(
    product = product.toModel(),
    categoryPrefix = categoryPrefix,
    categoryName = categoryName,
    stock = StockState(Quantity(stockQuantity), Money(stockAvgCost), stockLastMovementAt),
)

internal fun ProductStockEntity.toState() = StockState(Quantity(quantity), Money(avgCost), lastMovementAt)

internal fun StockState.toEntity(productId: ProductId, fallbackAt: Long) = ProductStockEntity(
    productId = productId.value,
    quantity = quantity.milli,
    avgCost = averageCost.cents,
    lastMovementAt = lastMovementAt ?: fallbackAt,
)

internal fun CategoryEntity.toModel() = Category(CategoryId(id), prefix, name, updatedAt, DeviceId(updatedBy))
internal fun Category.toEntity() = CategoryEntity(id.value, prefix, name, updatedAt, updatedBy.value)

internal fun DeviceEntity.toModel() = Device(DeviceId(id), letter.single(), name, isSelf, pairedAt)
internal fun Device.toEntity() = DeviceEntity(id.value, letter.toString(), name, isSelf, pairedAt)

internal fun HistoryRow.toModel() = MovementEntry(
    movement = movement.toModel(),
    productName = productName,
    productCode = productCode,
    unit = MeasureUnit.valueOf(productUnit),
    deviceLetter = deviceLetter.single(),
    deviceName = deviceName,
    corrected = corrected,
)
