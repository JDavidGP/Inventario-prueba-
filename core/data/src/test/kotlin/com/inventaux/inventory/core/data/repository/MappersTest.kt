package com.inventaux.inventory.core.data.repository

import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import com.inventaux.inventory.core.model.StockLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MappersTest {

    private val entity = MovementEntity(
        id = "m-2", deviceId = "dev-a", deviceSeq = 7, productId = "p-1", type = "ADJ", reason = "CORRECTION",
        quantity = -2_500, unitCost = null, unitPrice = 1_800, note = "venta", occurredAt = 1_000,
        prevHash = "abc", hash = "def", correctsId = "m-1",
    )

    @Test
    fun mapsMovementBothWays() {
        val model = entity.toModel()
        assertEquals(MovementType.ADJ, model.type)
        assertEquals(MovementReason.CORRECTION, model.reason)
        assertEquals(Quantity(-2_500), model.quantity)
        assertEquals(Money(1_800), model.unitPrice)
        assertNull(model.unitCost)
        assertEquals(MovementId("m-1"), model.correctsId)
        assertEquals(entity, model.toEntity())
    }

    @Test
    fun mapsLocationAndDeliveryDate() {
        val transfer = entity.copy(type = "TRANSFER", reason = "RELOCATE", quantity = 1_000, correctsId = null, location = "DISPLAY", deliveredOn = 86_400_000L)
        val model = transfer.toModel()
        assertEquals(MovementType.TRANSFER, model.type)
        assertEquals(StockLocation.DISPLAY, model.location)
        assertEquals(86_400_000L, model.deliveredOn)
        assertEquals(Quantity.ZERO, model.stockDelta)
        assertEquals(transfer, model.toEntity())
        assertNull(entity.toModel().location)
    }

    @Test
    fun escapesLikeWildcards() {
        assertEquals("100\\%\\_a\\\\b", OfflineProductRepository.escapeLike("100%_a\\b"))
    }
}
