package com.ventaclara.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Marca de catálogo (NICE, y otras en el futuro).
 *
 * Las reglas de cada marca (formato de códigos, descuentos) se guardan como datos,
 * no como código, para poder agregar marcas sin modificar la app.
 */
@Entity(
    tableName = "brand",
    indices = [Index(value = ["name"], unique = true)],
)
data class BrandEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** Expresión regular de sus códigos de catálogo; null si no se conoce. */
    @ColumnInfo(name = "code_pattern") val codePattern: String?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
    @ColumnInfo(name = "archived_at") val archivedAt: Long? = null,
)
