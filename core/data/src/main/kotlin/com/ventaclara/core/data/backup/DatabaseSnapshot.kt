package com.ventaclara.core.data.backup

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.util.Base64

/**
 * Exporta e importa las tablas del negocio como JSON genérico (columna → valor).
 *
 * Es independiente de las entidades: si en el futuro una tabla gana columnas, un
 * respaldo viejo se restaura igual (las columnas nuevas toman su valor por defecto).
 */
internal object DatabaseSnapshot {

    /** Orden de padres a hijos (para insertar); se borra en orden inverso. */
    val TABLES = listOf(
        "brand", "category", "discount_tier", "seller_brand_settings",
        "product", "product_variant", "inventory_movement",
        "customer", "sale", "sale_line", "payment", "payment_allocation",
    )

    /**
     * Tablas que no entran al respaldo: los catálogos importados se recuperan
     * volviendo a importar el PDF, y sus fotos y el PDF pesarían decenas de MB
     * (ADR-037). Restaurar no las toca.
     */
    val EXCLUDED = listOf("catalog", "catalog_item")

    fun export(db: SupportSQLiteDatabase): JsonObject = JsonObject(
        TABLES.associateWith { table ->
            db.query("SELECT * FROM `$table`").use { cursor -> JsonArray(cursor.rows()) }
        },
    )

    fun count(data: JsonObject, table: String): Int = data[table]?.jsonArray?.size ?: 0

    /** Reemplaza todo el contenido de las tablas por el del respaldo. Debe llamarse dentro de una transacción. */
    fun replaceAll(db: SupportSQLiteDatabase, data: JsonObject) {
        db.execSQL("PRAGMA defer_foreign_keys = ON")
        TABLES.asReversed().forEach { db.execSQL("DELETE FROM `$it`") }
        TABLES.forEach { table ->
            val columns = columnsOf(db, table)
            data[table]?.jsonArray?.forEach { row ->
                val values = ContentValues()
                row.jsonObject.forEach { (column, value) -> if (column in columns) values.put(column, value) }
                db.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
            }
        }
    }

    private fun columnsOf(db: SupportSQLiteDatabase, table: String): Set<String> =
        db.query("PRAGMA table_info(`$table`)").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
        }

    private fun Cursor.rows(): List<JsonObject> = buildList {
        while (moveToNext()) {
            add(
                JsonObject(
                    (0 until columnCount).associate { i ->
                        getColumnName(i) to when (getType(i)) {
                            Cursor.FIELD_TYPE_NULL -> JsonNull
                            Cursor.FIELD_TYPE_INTEGER -> JsonPrimitive(getLong(i))
                            Cursor.FIELD_TYPE_FLOAT -> JsonPrimitive(getDouble(i))
                            Cursor.FIELD_TYPE_BLOB -> JsonObject(mapOf("blob" to JsonPrimitive(Base64.getEncoder().encodeToString(getBlob(i)))))
                            else -> JsonPrimitive(getString(i))
                        }
                    },
                ),
            )
        }
    }

    private fun ContentValues.put(column: String, value: JsonElement) {
        when {
            value is JsonNull -> putNull(column)
            value is JsonObject -> put(column, Base64.getDecoder().decode((value["blob"] as JsonPrimitive).content))
            value is JsonPrimitive && value.isString -> put(column, value.content)
            value is JsonPrimitive -> value.longOrNull?.let { put(column, it) }
                ?: value.doubleOrNull?.let { put(column, it) }
                ?: value.booleanOrNull?.let { put(column, if (it) 1L else 0L) }
                ?: putNull(column)
            else -> putNull(column)
        }
    }

    val json = Json { prettyPrint = false }
}
