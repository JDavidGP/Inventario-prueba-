package com.inventaux.inventory.core.domain.usecase

import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.model.DeviceId
import com.inventaux.inventory.core.model.Money
import com.inventaux.inventory.core.model.Movement
import com.inventaux.inventory.core.model.MovementId
import com.inventaux.inventory.core.model.MovementReason
import com.inventaux.inventory.core.model.MovementType
import com.inventaux.inventory.core.model.ProductId
import com.inventaux.inventory.core.model.Quantity
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class GetStockUseCaseTest : FunSpec({
    val product = ProductId("p")
    val device = DeviceId("a")

    fun m(seq: Long, type: MovementType, reason: MovementReason, qty: Long, cost: Long? = null) = Movement(
        id = MovementId("m$seq"), deviceId = device, deviceSeq = seq, productId = product,
        type = type, reason = reason, quantity = Quantity(qty), unitCost = cost?.let(::Money), occurredAt = seq,
    )

    test("calcula stock y costo con el motor a partir del repositorio") {
        val repo = object : MovementRepository {
            override suspend fun movementsFor(productId: ProductId) = listOf(
                m(1, MovementType.IN, MovementReason.PURCHASE, 4_000, cost = 250),
                m(2, MovementType.OUT, MovementReason.SALE, -1_000),
            )
        }
        val state = GetStockUseCase(repo)(product)
        state.quantity shouldBe Quantity(3_000)
        state.averageCost shouldBe Money(250)
    }
})
