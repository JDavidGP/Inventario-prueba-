package com.inventaux.inventory.core.data.repository

import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.Quantity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MovementMappingTest {

    @Test
    fun mapsEntityToModel() {
        val entity = MovementEntity(
            id = "m-1", deviceId = "dev-a", deviceSeq = 7, productId = "p-1", type = "OUT", reason = "SALE",
            quantity = -2_500, unitCost = null, unitPrice = 1_800, note = "venta", occurredAt = 1_000,
            prevHash = "abc", hash = "def",
        )
        val model = entity.toModel()

        assertEquals(MovementType.OUT, model.type)
        assertEquals(MovementReason.SALE, model.reason)
        assertEquals(Quantity(-2_500), model.quantity)
        assertEquals(Money(1_800), model.unitPrice)
        assertNull(model.unitCost)
        assertEquals(7L, model.deviceSeq)
        assertEquals("dev-a", model.deviceId.value)
    }
}
