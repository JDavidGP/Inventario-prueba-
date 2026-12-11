package com.inventaux.inventory.core.database

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Pruebas de migración: crea una base con el esquema exportado de la versión anterior,
 * con datos, y la abre con la versión actual. Room valida que el esquema migrado
 * coincida con las entidades; si no, falla al abrir.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun createDatabaseAtVersion(name: String, version: Int, seed: SQLiteDatabase.() -> Unit) {
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        val schema = JSONObject(File("schemas/${InventoryDatabase::class.java.name}/$version.json").readText())
            .getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.seed()
            db.version = version
        }
    }

    @Test
    fun migrates1To2KeepingDataAndAddingIntegrityRules() {
        val name = "migration-1-2.db"
        createDatabaseAtVersion(name, 1) {
            execSQL("INSERT INTO device (id, letter, name, is_self, paired_at) VALUES ('dev-a', 'A', 'Caja 1', 1, 0)")
            execSQL("INSERT INTO category (id, prefix, name, updated_at, updated_by) VALUES ('cat-beb', 'BEB', 'Bebidas', 0, 'dev-a')")
            execSQL(
                "INSERT INTO product (id, code, barcode, name, category_id, unit, sale_price, min_stock, archived, created_at, updated_at, updated_by) " +
                    "VALUES ('p-1', 'BEB-A0001-X', NULL, 'Agua', 'cat-beb', 'UND', 1500, 0, 0, 0, 0, 'dev-a')",
            )
            execSQL(
                "INSERT INTO movement (id, device_id, device_seq, product_id, type, reason, quantity, unit_cost, unit_price, note, occurred_at, prev_hash, hash, user_id) " +
                    "VALUES ('m-1', 'dev-a', 1, 'p-1', 'IN', 'PURCHASE', 10000, 1000, NULL, NULL, 1, '$HASH_A', '$HASH_B', NULL)",
            )
        }

        val db = InventoryDatabase.configure(Room.databaseBuilder(context, InventoryDatabase::class.java, name))
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val migrated = db.movementDao().byId("m-1")
                assertEquals(10_000L, migrated?.quantity)
                assertNull(migrated?.correctsId)
                db.movementDao().insert(testMovement(2, -10_000, correctsId = "m-1"))
            }
            assertThrows(SQLiteConstraintException::class.java) {
                db.openHelper.writableDatabase.execSQL("DELETE FROM movement WHERE id = 'm-1'")
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }

    @Test
    fun migrates2To3KeepingMovementsAndAcceptingTransfers() {
        val name = "migration-2-3.db"
        createDatabaseAtVersion(name, 2) {
            execSQL("INSERT INTO device (id, letter, name, is_self, paired_at) VALUES ('dev-a', 'A', 'Caja 1', 1, 0)")
            execSQL("INSERT INTO category (id, prefix, name, updated_at, updated_by) VALUES ('cat-beb', 'BEB', 'Bebidas', 0, 'dev-a')")
            execSQL(
                "INSERT INTO product (id, code, barcode, name, category_id, unit, sale_price, min_stock, archived, created_at, updated_at, updated_by) " +
                    "VALUES ('p-1', 'BEB-A0001-X', NULL, 'Agua', 'cat-beb', 'UND', 1500, 0, 0, 0, 0, 'dev-a')",
            )
            execSQL(
                "INSERT INTO movement (id, device_id, device_seq, product_id, type, reason, quantity, unit_cost, unit_price, note, occurred_at, corrects_id, prev_hash, hash, user_id) " +
                    "VALUES ('m-1', 'dev-a', 1, 'p-1', 'IN', 'PURCHASE', 10000, 1000, NULL, NULL, 1, NULL, '$HASH_A', '$HASH_B', NULL)",
            )
        }

        val db = InventoryDatabase.configure(Room.databaseBuilder(context, InventoryDatabase::class.java, name))
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val migrated = db.movementDao().byId("m-1")
                assertEquals(10_000L, migrated?.quantity)
                assertNull(migrated?.location)
                assertNull(migrated?.deliveredOn)
                assertEquals(false, db.catalogDao().productById("p-1")?.sellsFromStorage)
                // Un traslado con destino y una entrada con fecha de entrega ya se aceptan.
                db.movementDao().insert(testMovement(2, 4_000).copy(type = "TRANSFER", reason = "RELOCATE", location = "DISPLAY", unitCost = null))
                db.movementDao().insert(testMovement(3, 5_000).copy(location = "STORAGE", deliveredOn = 86_400_000L))
            }
            // Un traslado sin destino, o con un destino desconocido, se rechaza.
            assertThrows(SQLiteConstraintException::class.java) {
                runBlocking { db.movementDao().insert(testMovement(4, 1_000).copy(type = "TRANSFER", reason = "RELOCATE", unitCost = null)) }
            }
            assertThrows(SQLiteConstraintException::class.java) {
                runBlocking { db.movementDao().insert(testMovement(5, 1_000).copy(location = "BODEGA")) }
            }
        } finally {
            db.close()
            context.deleteDatabase(name)
        }
    }
}
