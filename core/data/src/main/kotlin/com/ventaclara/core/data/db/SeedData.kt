package com.ventaclara.core.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import com.ventaclara.core.domain.common.TextNormalizer

/**
 * Datos precargados. Todo se inserta con `INSERT OR IGNORE` y con IDs fijos para que
 * repetir la carga (o restaurar un respaldo) nunca duplique registros.
 */
internal object SeedData {
    const val NICE_BRAND_ID = "brand-nice"

    /** Formato observado en los catálogos 1026 y 1126: 6-7 dígitos y "L" opcional. */
    const val NICE_CODE_PATTERN = "^\\d{6,7}L?$"

    private const val NICE_PLAN_SOURCE = "Plan de carrera NICE (documento 2018)"

    /**
     * Niveles del "Plan de carrera NICE" compartido por el usuario (portada: año 2018).
     * El documento aclara que "el descuento aplicable dependerá de cada línea de producto",
     * por eso cada producto puede tener su propio descuento y estos valores son editables.
     */
    private val niceTiers = listOf(
        Triple("tier-nice-empresario", "Empresario", 2500) to "Adquirir el Kit de Afiliación vigente",
        Triple("tier-nice-cobre", "Cobre", 3000) to "700 puntos personales, de grupo o combinados",
        Triple("tier-nice-bronce", "Bronce", 3500) to "1,000 puntos personales, de grupo o combinados",
        Triple("tier-nice-plata", "Plata", 4000) to "2,000 puntos personales, de grupo o combinados",
        Triple("tier-nice-oro", "Oro o superior", 4500) to
            "3,000 puntos personales en 1 o 2 meses, o puntos de grupo con líneas (ver plan). " +
            "Oro Ejecutivo, Senior, Master, Diamante y Diamante Master también tienen 45 %",
    )

    /** Categorías base observadas en los catálogos; la vendedora puede agregar más. */
    private val baseCategories = listOf(
        "Aretes", "Anillos", "Collares", "Cadenas", "Pulseras", "Dijes", "Sets", "Lentes de sol", "Accesorios",
    )

    fun seedV1(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        db.execSQL(
            "INSERT OR IGNORE INTO brand (id, name, code_pattern, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>(NICE_BRAND_ID, "NICE", NICE_CODE_PATTERN, now, now),
        )
    }

    fun seedV2(db: SupportSQLiteDatabase) {
        val now = System.currentTimeMillis()
        niceTiers.forEachIndexed { index, (tier, requirement) ->
            val (id, name, bp) = tier
            db.execSQL(
                "INSERT OR IGNORE INTO discount_tier (id, brand_id, name, discount_bp, requirement, position, source, updated_at) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf<Any>(id, NICE_BRAND_ID, name, bp, requirement, index, NICE_PLAN_SOURCE, now),
            )
        }
        baseCategories.forEachIndexed { index, name ->
            db.execSQL(
                "INSERT OR IGNORE INTO category (id, name, name_key, created_at, updated_at) VALUES (?, ?, ?, ?, ?)",
                arrayOf<Any>("category-base-$index", name, TextNormalizer.normalize(name), now, now),
            )
        }
    }
}
