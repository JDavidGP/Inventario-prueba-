package com.ccjd.inventario.core.data.repository

import com.ccjd.inventario.core.database.dao.BusinessDao
import com.ccjd.inventario.core.database.dao.CatalogDao
import com.ccjd.inventario.core.database.dao.MovementDao
import com.ccjd.inventario.core.database.entity.AppSettingEntity
import com.ccjd.inventario.core.domain.model.HistoryFilter
import com.ccjd.inventario.core.domain.model.MovementEntry
import com.ccjd.inventario.core.domain.model.ProductWithStock
import com.ccjd.inventario.core.domain.repository.BusinessRepository
import com.ccjd.inventario.core.domain.repository.CategoryRepository
import com.ccjd.inventario.core.domain.repository.MovementRepository
import com.ccjd.inventario.core.domain.repository.ProductRepository
import com.ccjd.inventario.core.engine.StockState
import com.ccjd.inventario.core.model.BusinessSettings
import com.ccjd.inventario.core.model.Category
import com.ccjd.inventario.core.model.CategoryId
import com.ccjd.inventario.core.model.Device
import com.ccjd.inventario.core.model.DeviceId
import com.ccjd.inventario.core.model.Movement
import com.ccjd.inventario.core.model.MovementId
import com.ccjd.inventario.core.model.Product
import com.ccjd.inventario.core.model.ProductId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

internal object SettingKeys {
    const val BUSINESS_NAME = "business_name"
    const val CURRENCY = "currency"
}

private fun List<AppSettingEntity>.toSettings(): BusinessSettings? {
    val map = associate { it.key to it.value }
    val name = map[SettingKeys.BUSINESS_NAME] ?: return null
    val currency = map[SettingKeys.CURRENCY] ?: return null
    return BusinessSettings(name, currency)
}

internal class OfflineBusinessRepository @Inject constructor(private val dao: BusinessDao) : BusinessRepository {
    override fun observeSettings(): Flow<BusinessSettings?> = dao.observeSettings().map { it.toSettings() }.distinctUntilChanged()
    override suspend fun settings(): BusinessSettings? = dao.settings().toSettings()
    override suspend fun selfDevice(): Device? = dao.selfDevice()?.toModel()
    override fun observeDevices(): Flow<List<Device>> = dao.observeDevices().map { list -> list.map { it.toModel() } }
    override suspend fun initialize(settings: BusinessSettings, self: Device) = dao.initialize(
        self.toEntity(),
        listOf(AppSettingEntity(SettingKeys.BUSINESS_NAME, settings.name), AppSettingEntity(SettingKeys.CURRENCY, settings.currency)),
    )
}

internal class OfflineCategoryRepository @Inject constructor(private val dao: CatalogDao) : CategoryRepository {
    override fun observeAll(): Flow<List<Category>> = dao.observeCategories().map { list -> list.map { it.toModel() } }
    override suspend fun byId(id: CategoryId): Category? = dao.categoryById(id.value)?.toModel()
    override suspend fun byPrefix(prefix: String): Category? = dao.categoryByPrefix(prefix)?.toModel()
    override suspend fun insert(category: Category) = dao.insertCategory(category.toEntity())
    override suspend fun update(category: Category) = dao.updateCategory(category.toEntity())
}

internal class OfflineProductRepository @Inject constructor(private val dao: CatalogDao) : ProductRepository {
    override fun observeProducts(query: String, includeArchived: Boolean): Flow<List<ProductWithStock>> {
        val escaped = escapeLike(query)
        val compact = escapeLike(query.uppercase().filterNot { it == '-' || it.isWhitespace() })
        return dao.observeProducts(escaped, compact, includeArchived).map { rows -> rows.map { it.toModel() } }
    }

    override fun observeProduct(id: ProductId): Flow<ProductWithStock?> = dao.observeProduct(id.value).map { it?.toModel() }
    override suspend fun byId(id: ProductId): Product? = dao.productById(id.value)?.toModel()
    override suspend fun byCode(code: String): Product? = dao.productByCode(code)?.toModel()
    override suspend fun byBarcode(barcode: String): Product? = dao.productByBarcode(barcode)?.toModel()
    override suspend fun insert(product: Product) = dao.insertProduct(product.toEntity())
    override suspend fun update(product: Product) = dao.updateProduct(product.toEntity())
    override suspend fun nextSequence(key: String): Long = dao.nextSequence(key)

    companion object {
        /** Escapa los comodines de LIKE para buscar el texto tal cual. */
        fun escapeLike(text: String): String = buildString {
            text.forEach { c ->
                if (c == '\\' || c == '%' || c == '_') append('\\')
                append(c)
            }
        }
    }
}

internal class OfflineMovementRepository @Inject constructor(private val dao: MovementDao) : MovementRepository {
    override suspend fun movementsFor(productId: ProductId): List<Movement> = dao.forProduct(productId.value).map { it.toModel() }
    override suspend fun byId(id: MovementId): Movement? = dao.byId(id.value)?.toModel()
    override suspend fun lastOfDevice(deviceId: DeviceId): Movement? = dao.lastOfDevice(deviceId.value)?.toModel()
    override suspend fun correctionOf(id: MovementId): Movement? = dao.correctionOf(id.value)?.toModel()
    override suspend fun hasMovements(productId: ProductId): Boolean = dao.hasMovements(productId.value)
    override suspend fun stockOf(productId: ProductId): StockState = dao.stockOf(productId.value)?.toState() ?: StockState.EMPTY

    override suspend fun append(movement: Movement, newState: StockState) =
        dao.insertWithStock(movement.toEntity(), newState.toEntity(movement.productId, movement.occurredAt))

    override suspend fun appendAll(entries: List<Pair<Movement, StockState>>) = dao.insertAllWithStock(
        movements = entries.map { (movement, _) -> movement.toEntity() },
        stocks = entries.map { (movement, state) -> state.toEntity(movement.productId, movement.occurredAt) },
    )

    override fun observeHistory(filter: HistoryFilter): Flow<List<MovementEntry>> = dao.observeHistory(
        from = filter.from,
        to = filter.to,
        productId = filter.productId?.value,
        type = filter.type?.name,
        deviceId = filter.deviceId?.value,
        limit = filter.limit,
    ).map { rows -> rows.map { it.toModel() } }

    override suspend fun devicesWithMovements(): List<DeviceId> = dao.devicesWithMovements().map(::DeviceId)
    override suspend fun movementsOfDevice(deviceId: DeviceId): List<Movement> = dao.ofDevice(deviceId.value).map { it.toModel() }
}
