package com.inventaux.inventory.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.inventaux.inventory.core.database.dao.BusinessDao
import com.inventaux.inventory.core.database.dao.CatalogDao
import com.inventaux.inventory.core.database.dao.MovementDao
import com.inventaux.inventory.core.database.entity.AppSettingEntity
import com.inventaux.inventory.core.database.entity.CategoryEntity
import com.inventaux.inventory.core.database.entity.CodeSequenceEntity
import com.inventaux.inventory.core.database.entity.DeviceEntity
import com.inventaux.inventory.core.database.entity.MovementEntity
import com.inventaux.inventory.core.database.entity.ProductEntity
import com.inventaux.inventory.core.database.entity.ProductStockEntity
import com.inventaux.inventory.core.database.entity.SyncStateEntity

/**
 * Base de datos local (docs/ARQUITECTURA.md, sección 4).
 * El esquema se exporta a core/database/schemas y se versiona: cada cambio sube [version]
 * y añade una migración con su prueba.
 */
@Database(
    entities = [
        DeviceEntity::class,
        CategoryEntity::class,
        ProductEntity::class,
        MovementEntity::class,
        ProductStockEntity::class,
        SyncStateEntity::class,
        CodeSequenceEntity::class,
        AppSettingEntity::class,
    ],
    version = InventoryDatabase.VERSION,
    exportSchema = true,
)
abstract class InventoryDatabase : RoomDatabase() {
    abstract fun businessDao(): BusinessDao
    abstract fun catalogDao(): CatalogDao
    abstract fun movementDao(): MovementDao

    companion object {
        const val VERSION = 3
        const val NAME = "inventory.db"

        fun create(context: Context): InventoryDatabase =
            configure(Room.databaseBuilder(context, InventoryDatabase::class.java, NAME)).build()

        /**
         * Migraciones y triggers de integridad. Se usa también en las pruebas.
         * Sin fallbackToDestructiveMigration: nunca se borran datos por un cambio de esquema.
         */
        fun configure(builder: RoomDatabase.Builder<InventoryDatabase>): RoomDatabase.Builder<InventoryDatabase> = builder
            .addMigrations(*DatabaseIntegrity.ALL_MIGRATIONS)
            .addCallback(
                object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        DatabaseIntegrity.installTriggers(db)
                    }
                },
            )
    }
}
