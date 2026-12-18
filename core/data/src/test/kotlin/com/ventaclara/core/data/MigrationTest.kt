package com.ventaclara.core.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.data.db.VentaClaraDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Una actualización de la app jamás debe perder datos: se prueba cada migración. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        VentaClaraDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun `de v1 a v2 conserva marcas y carga niveles y categorias`() {
        helper.createDatabase(DB, 1).apply {
            execSQL(
                "INSERT INTO brand (id, name, code_pattern, created_at, updated_at) VALUES " +
                    "('brand-nice','NICE','^x$',1,1), ('brand-otra','Otra marca',NULL,1,1)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 2, true)
        db.query("SELECT COUNT(*) FROM brand").use { it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(2) }
        db.query("SELECT COUNT(*) FROM discount_tier WHERE brand_id='brand-nice'").use {
            it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(5)
        }
        db.query("SELECT COUNT(*) FROM category").use { it.moveToFirst(); assertThat(it.getInt(0)).isGreaterThan(0) }
    }

    @Test
    fun `de v2 a v3 conserva productos y crea tablas de ventas`() {
        helper.createDatabase(DB, 2).apply {
            execSQL(
                "INSERT INTO product (id, brand_id, category_id, name, catalog_code, description, public_price_cents, " +
                    "discount_bp, sale_price_cents, photo_path, notes, search_text, created_at, updated_at) VALUES " +
                    "('p1', 'brand-nice', NULL, 'Collar', '1026031', NULL, 84900, NULL, NULL, NULL, NULL, 'collar', 1, 1)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 3, true)
        db.query("SELECT COUNT(*) FROM product").use { it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(1) }
        db.query("SELECT COUNT(*) FROM sale").use { it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(0) }
    }

    private companion object { const val DB = "migration-test" }

    @Test
    fun `de v3 a v4 conserva ventas y crea tablas de catalogos`() {
        helper.createDatabase(DB, 3).apply {
            execSQL(
                "INSERT INTO customer (id, number, name, name_key, phone, notes, created_at, updated_at, archived_at) " +
                    "VALUES ('c1', NULL, 'Lupita', 'lupita', NULL, NULL, 1, 1, NULL)",
            )
            close()
        }
        val db = helper.runMigrationsAndValidate(DB, 4, true)
        db.query("SELECT COUNT(*) FROM customer").use { it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(1) }
        db.query("SELECT COUNT(*) FROM catalog_item").use { it.moveToFirst(); assertThat(it.getInt(0)).isEqualTo(0) }
    }
}
