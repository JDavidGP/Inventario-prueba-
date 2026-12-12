package com.ccjd.inventario.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ccjd.inventario.core.database.entity.AppSettingEntity
import com.ccjd.inventario.core.database.entity.CategoryEntity
import com.ccjd.inventario.core.database.entity.DeviceEntity
import com.ccjd.inventario.core.database.entity.MovementEntity
import com.ccjd.inventario.core.database.entity.ProductEntity
import com.ccjd.inventario.core.database.entity.ProductStockEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

internal val HASH_A = "a".repeat(64)
internal val HASH_B = "b".repeat(64)

internal fun testMovement(seq: Long, quantity: Long, product: String = "p-1", correctsId: String? = null) = MovementEntity(
    id = "m-$seq", deviceId = "dev-a", deviceSeq = seq, productId = product,
    type = when {
        correctsId != null -> "ADJ"
        quantity > 0 -> "IN"
        else -> "OUT"
    },
    reason = when {
        correctsId != null -> "CORRECTION"
        quantity > 0 -> "PURCHASE"
        else -> "SALE"
    },
    quantity = quantity, unitCost = 1_000, unitPrice = null,
    note = null, occurredAt = seq, prevHash = HASH_A, hash = HASH_B, correctsId = correctsId,
)

@RunWith(AndroidJUnit4::class)
class InventoryDatabaseTest {

    private lateinit var db: InventoryDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = InventoryDatabase.configure(Room.inMemoryDatabaseBuilder(context, InventoryDatabase::class.java))
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seedCatalog() {
        db.businessDao().initialize(
            DeviceEntity(id = "dev-a", letter = "A", name = "Caja 1", isSelf = true, pairedAt = 0),
            listOf(AppSettingEntity("business_name", "Pulpería"), AppSettingEntity("currency", "NIO")),
        )
        db.catalogDao().insertCategory(CategoryEntity(id = "cat-beb", prefix = "BEB", name = "Bebidas", updatedAt = 0, updatedBy = "dev-a"))
        db.catalogDao().insertProduct(product())
    }

    private fun product(id: String = "p-1", code: String = "BEB-A0001-X", name: String = "Agua 600 ml", barcode: String? = null) =
        ProductEntity(
            id = id, code = code, barcode = barcode, name = name, categoryId = "cat-beb",
            unit = "UND", salePrice = 1_500, createdAt = 0, updatedAt = 0, updatedBy = "dev-a",
        )

    private fun assertRejected(block: suspend () -> Unit) {
        assertThrows(SQLiteConstraintException::class.java) { runBlocking { block() } }
    }

    @Test
    fun storesMovementsWithStockInOneTransaction() = runTest {
        seedCatalog()
        db.movementDao().insertWithStock(testMovement(1, 10_000), ProductStockEntity("p-1", 10_000, 1_000, 1))
        db.movementDao().insertWithStock(testMovement(2, -3_000), ProductStockEntity("p-1", 7_000, 1_000, 2))

        assertEquals(listOf(10_000L, -3_000L), db.movementDao().forProduct("p-1").map { it.quantity })
        assertEquals(2L, db.movementDao().lastOfDevice("dev-a")?.deviceSeq)
        assertEquals(7_000L, db.movementDao().stockOf("p-1")?.quantity)
        assertEquals("dev-a", db.businessDao().selfDevice()?.id)
        val row = db.catalogDao().observeProduct("p-1").first()
        assertEquals(7_000L, row?.stockQuantity)
        assertEquals("BEB", row?.categoryPrefix)
    }

    @Test
    fun detectsFirstSaleAndRenamesSelfDevice() = runTest {
        seedCatalog()
        db.movementDao().insertWithStock(testMovement(1, 10_000), ProductStockEntity("p-1", 10_000, 1_000, 1))
        assertFalse(db.movementDao().hasSales())
        db.movementDao().insertWithStock(testMovement(2, -1_000), ProductStockEntity("p-1", 9_000, 1_000, 2))
        assertTrue(db.movementDao().hasSales())

        db.businessDao().renameSelf("Caja 2")
        assertEquals("Caja 2", db.businessDao().selfDevice()?.name)
        assertEquals("A", db.businessDao().selfDevice()?.letter)
    }

    @Test
    fun rejectsDuplicateDeviceSequence() = runTest {
        seedCatalog()
        db.movementDao().insert(testMovement(1, 10_000))
        assertRejected { db.movementDao().insert(testMovement(1, 5_000).copy(id = "otro-id")) }
    }

    @Test
    fun enforcesForeignKeys() = runTest {
        seedCatalog()
        assertRejected { db.movementDao().insert(testMovement(1, 10_000, product = "no-existe")) }
    }

    @Test
    fun movementsAreImmutable() = runTest {
        seedCatalog()
        db.movementDao().insert(testMovement(1, 10_000))
        assertRejected { db.openHelper.writableDatabase.execSQL("UPDATE movement SET quantity = 1 WHERE id = 'm-1'") }
        assertRejected { db.openHelper.writableDatabase.execSQL("DELETE FROM movement WHERE id = 'm-1'") }
        assertEquals(10_000L, db.movementDao().byId("m-1")?.quantity)
    }

    @Test
    fun rejectsInconsistentMovements() = runTest {
        seedCatalog()
        assertRejected { db.movementDao().insert(testMovement(1, 0)) }
        assertRejected { db.movementDao().insert(testMovement(1, -5).copy(type = "IN")) }
        assertRejected { db.movementDao().insert(testMovement(1, 5).copy(reason = "GIFT")) }
        assertRejected { db.movementDao().insert(testMovement(1, 5).copy(hash = "corto")) }
        assertRejected { db.movementDao().insert(testMovement(1, 5).copy(unitCost = -1)) }
    }

    @Test
    fun aMovementIsCorrectedOnlyOnce() = runTest {
        seedCatalog()
        db.movementDao().insert(testMovement(1, 10_000))
        db.movementDao().insert(testMovement(2, -10_000, correctsId = "m-1"))
        assertEquals("m-2", db.movementDao().correctionOf("m-1")?.id)
        assertRejected { db.movementDao().insert(testMovement(3, -10_000, correctsId = "m-1")) }
        val history = db.movementDao().observeHistory(null, null, null, null, null, 10).first()
        assertTrue(history.first { it.movement.id == "m-1" }.corrected)
        assertFalse(history.first { it.movement.id == "m-2" }.corrected)
    }

    @Test
    fun productCodeAndCategoryPrefixAreImmutable() = runTest {
        seedCatalog()
        assertRejected { db.catalogDao().updateProduct(product(code = "BEB-A0002-Y")) }
        assertRejected { db.catalogDao().updateProduct(product().copy(salePrice = -1)) }
        assertRejected {
            db.catalogDao().updateCategory(CategoryEntity(id = "cat-beb", prefix = "BEV", name = "Bebidas", updatedAt = 1, updatedBy = "dev-a"))
        }
        assertRejected {
            db.catalogDao().insertCategory(CategoryEntity(id = "c2", prefix = "B1", name = "Mal", updatedAt = 0, updatedBy = "dev-a"))
        }
        db.catalogDao().updateProduct(product(name = "Agua 1 L"))
        assertEquals("Agua 1 L", db.catalogDao().productById("p-1")?.name)
    }

    @Test
    fun searchesByNameCodeAndBarcode() = runTest {
        seedCatalog()
        db.catalogDao().insertProduct(product(id = "p-2", code = "BEB-A0002-Y", name = "Jugo de naranja", barcode = "4006381333931"))
        suspend fun search(q: String) = db.catalogDao().observeProducts(q, q.replace("-", "").uppercase(), false).first().map { it.product.id }
        assertEquals(listOf("p-1", "p-2"), search(""))
        assertEquals(listOf("p-2"), search("naran"))
        assertEquals(listOf("p-2"), search("BEBA0002"))
        assertEquals(listOf("p-2"), search("400638"))
    }

    @Test
    fun sequencesAreConsecutivePerKey() = runTest {
        assertEquals(1L, db.catalogDao().nextSequence("CODE:BEB-A"))
        assertEquals(2L, db.catalogDao().nextSequence("CODE:BEB-A"))
        assertEquals(1L, db.catalogDao().nextSequence("CODE:LIM-A"))
    }

    /**
     * El esquema exportado (versionado en git) debe coincidir con las entidades.
     * Si se cambia una entidad sin subir la versión ni exportar el esquema, esta prueba falla.
     */
    @Test
    fun exportedSchemaMatchesEntities() {
        val schema = File("schemas/${InventoryDatabase::class.java.name}/${InventoryDatabase.VERSION}.json")
        assertTrue("No existe el esquema exportado ${schema.absolutePath}", schema.exists())
        val exportedHash = Regex("\"identityHash\"\\s*:\\s*\"([0-9a-f]+)\"").find(schema.readText())?.groupValues?.get(1)

        val cursor = db.openHelper.readableDatabase.query("SELECT identity_hash FROM room_master_table WHERE id = 42")
        val actualHash = cursor.use { it.moveToFirst(); it.getString(0) }
        assertEquals(exportedHash, actualHash)
    }
}
