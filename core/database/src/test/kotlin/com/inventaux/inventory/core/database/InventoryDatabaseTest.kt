package com.inventaux.inventory.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.inventaux.inventory.core.database.entity.CategoryEntity
import com.inventaux.inventory.core.database.entity.DeviceEntity
import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.database.entity.ProductEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class InventoryDatabaseTest {

    private lateinit var db: InventoryDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, InventoryDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seedCatalog() {
        db.deviceDao().insert(DeviceEntity(id = "dev-a", letter = "A", name = "Caja 1", isSelf = true, pairedAt = 0))
        db.catalogDao().insertCategory(CategoryEntity(id = "cat-beb", prefix = "BEB", name = "Bebidas", updatedAt = 0, updatedBy = "dev-a"))
        db.catalogDao().insertProduct(
            ProductEntity(
                id = "p-1", code = "BEB-A0001-X", barcode = null, name = "Agua 600 ml", categoryId = "cat-beb",
                unit = "UND", salePrice = 1_500, createdAt = 0, updatedAt = 0, updatedBy = "dev-a",
            ),
        )
    }

    private fun movement(seq: Long, quantity: Long, product: String = "p-1") = MovementEntity(
        id = "m-$seq", deviceId = "dev-a", deviceSeq = seq, productId = product, type = if (quantity > 0) "IN" else "OUT",
        reason = if (quantity > 0) "PURCHASE" else "SALE", quantity = quantity, unitCost = 1_000, unitPrice = null,
        note = null, occurredAt = seq, prevHash = "", hash = "h$seq",
    )

    @Test
    fun createsDatabaseAndStoresMovements() = runTest {
        seedCatalog()
        db.movementDao().insert(movement(1, 10_000))
        db.movementDao().insert(movement(2, -3_000))

        val stored = db.movementDao().forProduct("p-1")
        assertEquals(listOf(10_000L, -3_000L), stored.map { it.quantity })
        assertEquals(2L, db.movementDao().maxSeq("dev-a"))
        assertEquals("dev-a", db.deviceDao().self()?.id)
    }

    @Test
    fun rejectsDuplicateDeviceSequence() = runTest {
        seedCatalog()
        db.movementDao().insert(movement(1, 10_000))
        val duplicate = movement(1, 5_000).copy(id = "otro-id")
        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking { db.movementDao().insert(duplicate) }
        }
    }

    @Test
    fun enforcesForeignKeys() = runTest {
        seedCatalog()
        assertThrows(SQLiteConstraintException::class.java) {
            kotlinx.coroutines.runBlocking { db.movementDao().insert(movement(1, 10_000, product = "no-existe")) }
        }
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
