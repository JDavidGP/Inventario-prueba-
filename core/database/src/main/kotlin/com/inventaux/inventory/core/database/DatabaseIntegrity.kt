package com.inventaux.inventory.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Segunda barrera de integridad en SQLite (docs/ARQUITECTURA.md, sección 7.2, E5-3).
 *
 * Room no permite declarar CHECK en las entidades, así que las reglas se imponen con triggers:
 * - Los movimientos son inmutables: no se pueden actualizar ni borrar.
 * - Reglas de tipo, motivo, signo, importes y hashes al insertar un movimiento.
 * - Productos: precio y mínimo no negativos, unidad conocida y código interno inmutable.
 * - Categorías: prefijo de 3 letras A–Z e inmutable. Tablets: letra A–Z.
 */
object DatabaseIntegrity {

    val TRIGGERS: List<String> = listOf(
        """
        CREATE TRIGGER IF NOT EXISTS movement_no_update BEFORE UPDATE ON movement
        BEGIN SELECT RAISE(ABORT, 'movement is immutable'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS movement_no_delete BEFORE DELETE ON movement
        BEGIN SELECT RAISE(ABORT, 'movement is immutable'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS movement_check BEFORE INSERT ON movement
        WHEN NEW.quantity = 0
          OR NEW.type NOT IN ('IN', 'OUT', 'ADJ', 'TRANSFER')
          OR NEW.reason NOT IN ('PURCHASE', 'RETURN', 'SALE', 'LOSS', 'COUNT', 'RELOCATE', 'CORRECTION')
          OR (NEW.type = 'IN' AND NEW.quantity < 0)
          OR (NEW.type = 'OUT' AND NEW.quantity > 0)
          OR (NEW.type = 'TRANSFER' AND (NEW.quantity < 0 OR NEW.location IS NULL))
          OR (NEW.location IS NOT NULL AND NEW.location NOT IN ('STORAGE', 'DISPLAY'))
          OR (NEW.delivered_on IS NOT NULL AND NEW.type <> 'IN')
          OR NEW.device_seq < 1
          OR (NEW.unit_cost IS NOT NULL AND NEW.unit_cost < 0)
          OR (NEW.unit_price IS NOT NULL AND NEW.unit_price < 0)
          OR length(NEW.hash) <> 64
          OR length(NEW.prev_hash) <> 64
        BEGIN SELECT RAISE(ABORT, 'movement check failed'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS product_check_insert BEFORE INSERT ON product
        WHEN NEW.sale_price < 0 OR NEW.min_stock < 0
          OR NEW.unit NOT IN ('UND', 'KG', 'G', 'LT', 'ML', 'MT', 'CJA')
          OR length(trim(NEW.name)) < 2
        BEGIN SELECT RAISE(ABORT, 'product check failed'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS product_check_update BEFORE UPDATE ON product
        WHEN NEW.sale_price < 0 OR NEW.min_stock < 0
          OR NEW.unit NOT IN ('UND', 'KG', 'G', 'LT', 'ML', 'MT', 'CJA')
          OR length(trim(NEW.name)) < 2
          OR NEW.code <> OLD.code
        BEGIN SELECT RAISE(ABORT, 'product check failed'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS category_check_insert BEFORE INSERT ON category
        WHEN length(NEW.prefix) <> 3 OR NEW.prefix NOT GLOB '[A-Z][A-Z][A-Z]'
        BEGIN SELECT RAISE(ABORT, 'category check failed'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS category_check_update BEFORE UPDATE ON category
        WHEN NEW.prefix <> OLD.prefix
        BEGIN SELECT RAISE(ABORT, 'category prefix is immutable'); END
        """,
        """
        CREATE TRIGGER IF NOT EXISTS device_check BEFORE INSERT ON device
        WHEN length(NEW.letter) <> 1 OR NEW.letter NOT GLOB '[A-Z]'
        BEGIN SELECT RAISE(ABORT, 'device check failed'); END
        """,
    ).map { it.trimIndent() }

    fun installTriggers(db: SupportSQLiteDatabase) {
        TRIGGERS.forEach(db::execSQL)
    }

    /** v1 → v2: columna corrects_id (correcciones) y triggers de integridad. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `movement` ADD COLUMN `corrects_id` TEXT")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_movement_corrects_id` ON `movement` (`corrects_id`)")
            installTriggers(db)
        }
    }

    /**
     * v2 → v3: almacén, exhibición y lotes. Movimientos con ubicación y fecha de entrega, traslados y productos
     * que se venden desde el almacén. Los movimientos existentes quedan sin ubicación (cuentan como exhibición)
     * y conservan su hash. Se recrea movement_check para aceptar traslados.
     */
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `movement` ADD COLUMN `location` TEXT")
            db.execSQL("ALTER TABLE `movement` ADD COLUMN `delivered_on` INTEGER")
            db.execSQL("ALTER TABLE `product` ADD COLUMN `sells_from_storage` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("DROP TRIGGER IF EXISTS movement_check")
            installTriggers(db)
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
