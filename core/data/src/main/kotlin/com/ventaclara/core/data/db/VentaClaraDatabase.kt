package com.ventaclara.core.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos local de la app.
 *
 * Reglas para cambiar el esquema:
 * 1. Subir [version] y agregar una migración (o `AutoMigration`) probada.
 * 2. Nunca usar `fallbackToDestructiveMigration`: una actualización jamás debe borrar datos.
 * 3. Confirmar el JSON nuevo de `core/data/schemas/` en Git.
 */
@Database(
    entities = [BrandEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class VentaClaraDatabase : RoomDatabase() {
    abstract fun brandDao(): BrandDao

    companion object {
        const val NAME = "ventaclara.db"

        /** Identificador fijo de NICE para que sea el mismo en todos los teléfonos. */
        const val NICE_BRAND_ID = "brand-nice"

        /** Formato observado en los catálogos 1026 y 1126: 6-7 dígitos y "L" opcional. */
        const val NICE_CODE_PATTERN = "^\\d{6,7}L?$"

        /** Datos iniciales: se ejecuta solo al crear la base por primera vez. */
        val seedCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                val now = System.currentTimeMillis()
                db.execSQL(
                    "INSERT OR IGNORE INTO brand (id, name, code_pattern, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(NICE_BRAND_ID, "NICE", NICE_CODE_PATTERN, now, now),
                )
            }
        }
    }
}
