package com.ccjd.inventario.core.domain.fake

import com.ccjd.inventario.core.domain.model.HistoryFilter
import com.ccjd.inventario.core.domain.model.MovementEntry
import com.ccjd.inventario.core.domain.model.ProductWithStock
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.CategoryRepository
import com.ccjd.inventario.core.domain.repository.IdGenerator
import com.ccjd.inventario.core.domain.repository.MovementRepository
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.domain.repository.TimeProvider
import com.ccjd.inventario.core.engine.StockState
import com.ccjd.inventario.core.model.BusinessSettings
import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import com.ccjd.inventario.core.model.Device
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.model.Movement
import com.ccjd.inventario.core.model.MovementId
import com.ccjd.inventario.core.model.MovementReason
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.ProductId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakeClock(var now: Long = 1_000L) : TimeProvider {
    override fun now(): Long = now++
}

class FakeIds : IdGenerator {
    private var next = 0
    override fun newId(): String = "id-${++next}"
}

class FakeBusinessRepository : BusinessRepository {
    val settings = MutableStateFlow<BusinessSettings?>(null)
    val devices = MutableStateFlow<List<Device>>(emptyList())

    override fun observeSettings(): Flow<BusinessSettings?> = settings
    override suspend fun settings(): BusinessSettings? = settings.value
    override suspend fun selfDevice(): Device? = devices.value.firstOrNull { it.isSelf }
    override fun observeDevices(): Flow<List<Device>> = devices
    override suspend fun initialize(settings: BusinessSettings, self: Device) {
        this.settings.value = settings
        devices.value = devices.value + self
    }
    override suspend fun updateCurrency(currency: String) {
        settings.value = settings.value?.copy(currency = currency)
    }
    override suspend fun renameSelfDevice(name: String) {
        devices.value = devices.value.map { if (it.isSelf) it.copy(name = name) else it }
    }
}

class FakeCategoryRepository : CategoryRepository {
    val items = MutableStateFlow<List<Category>>(emptyList())
    override fun observeAll(): Flow<List<Category>> = items
    override suspend fun byId(id: CategoryId) = items.value.firstOrNull { it.id == id }
    override suspend fun byPrefix(prefix: String) = items.value.firstOrNull { it.prefix == prefix }
    override suspend fun insert(category: Category) { items.value = items.value + category }
    override suspend fun update(category: Category) { items.value = items.value.map { if (it.id == category.id) category else it } }
}

class FakeMovementRepository : MovementRepository {
    val items = MutableStateFlow<List<Movement>>(emptyList())
    val stock = MutableStateFlow<Map<ProductId, StockState>>(emptyMap())

    override suspend fun movementsFor(productId: ProductId) = items.value.filter { it.productId == productId }
    override suspend fun byId(id: MovementId) = items.value.firstOrNull { it.id == id }
    override suspend fun lastOfDevice(deviceId: DeviceId) = items.value.filter { it.deviceId == deviceId }.maxByOrNull { it.deviceSeq }
    override suspend fun correctionOf(id: MovementId) = items.value.firstOrNull { it.correctsId == id }
    override suspend fun hasMovements(productId: ProductId) = items.value.any { it.productId == productId }
    override suspend fun hasSales() = items.value.any { it.reason == MovementReason.SALE }
    override suspend fun stockOf(productId: ProductId) = stock.value[productId] ?: StockState.EMPTY
    override suspend fun append(movement: Movement, newState: StockState) {
        require(items.value.none { it.deviceId == movement.deviceId && it.deviceSeq == movement.deviceSeq })
        items.value = items.value + movement
        stock.value = stock.value + (movement.productId to newState)
    }
    override fun observeHistory(filter: HistoryFilter): Flow<List<MovementEntry>> = error("no usado")
    override suspend fun devicesWithMovements() = items.value.map { it.deviceId }.distinct()
    override suspend fun movementsOfDevice(deviceId: DeviceId) = items.value.filter { it.deviceId == deviceId }
}

class FakeProductRepository(
    private val categories: FakeCategoryRepository,
    private val movements: FakeMovementRepository,
) : ProductRepository {
    val items = MutableStateFlow<List<Product>>(emptyList())
    private val sequences = mutableMapOf<String, Long>()

    override fun observeProducts(query: String, includeArchived: Boolean): Flow<List<ProductWithStock>> =
        combine(items, categories.items, movements.stock) { products, cats, stock ->
            products.filter { includeArchived || !it.archived }
                .filter { query.isEmpty() || it.name.contains(query, ignoreCase = true) || it.code.replace("-", "").contains(query.replace("-", ""), true) }
                .map { p ->
                    val c = cats.first { it.id == p.categoryId }
                    ProductWithStock(p, c.prefix, c.name, stock[p.id] ?: StockState.EMPTY)
                }
        }

    override fun observeProduct(id: ProductId) = observeProducts("", true).map { list -> list.firstOrNull { it.product.id == id } }
    override suspend fun byId(id: ProductId) = items.value.firstOrNull { it.id == id }
    override suspend fun byCode(code: String) = items.value.firstOrNull { it.code == code }
    override suspend fun byBarcode(barcode: String) = items.value.firstOrNull { it.barcode == barcode }
    override suspend fun insert(product: Product) { items.value = items.value + product }
    override suspend fun update(product: Product) { items.value = items.value.map { if (it.id == product.id) product else it } }
    override suspend fun nextSequence(key: String): Long {
        val next = (sequences[key] ?: 0L) + 1
        sequences[key] = next
        return next
    }
}

/** Conjunto de dependencias falsas listo para crear casos de uso. */
class FakeWorld {
    val clock = FakeClock()
    val ids = FakeIds()
    val business = FakeBusinessRepository()
    val categories = FakeCategoryRepository()
    val movements = FakeMovementRepository()
    val products = FakeProductRepository(categories, movements)
}
