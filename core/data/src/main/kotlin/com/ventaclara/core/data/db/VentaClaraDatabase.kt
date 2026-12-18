package com.ventaclara.core.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Base de datos local de la app.
 *
 * Reglas para cambiar el esquema:
 * 1. Subir [version] y agregar una migración (o `AutoMigration`) probada.
 * 2. Nunca usar `fallbackToDestructiveMigration`: una actualización jamás debe borrar datos.
 * 3. Confirmar el JSON nuevo de `core/data/schemas/` en Git.
 *
 * Historial: v1 (Fase 0) marcas · v2 (Fase 1) categorías, niveles de descuento,
 * productos, variantes y movimientos de inventario · v3 (Fase 2) clientas, ventas,
 * líneas de venta, pagos y asignaciones de pago · v4 (Fase 4) catálogos importados
 * y sus productos detectados.
 */
@Database(
    entities = [
        BrandEntity::class,
        CategoryEntity::class,
        DiscountTierEntity::class,
        SellerBrandSettingsEntity::class,
        ProductEntity::class,
        VariantEntity::class,
        InventoryMovementEntity::class,
        CustomerEntity::class,
        SaleEntity::class,
        SaleLineEntity::class,
        PaymentEntity::class,
        PaymentAllocationEntity::class,
        CatalogEntity::class,
        CatalogItemEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [
        AutoMigration(from = 1, to = 2, spec = VentaClaraDatabase.Migration1To2::class),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
    ],
)
abstract class VentaClaraDatabase : RoomDatabase() {
    abstract fun brandDao(): BrandDao
    abstract fun categoryDao(): CategoryDao
    abstract fun pricingDao(): PricingDao
    abstract fun productDao(): ProductDao
    abstract fun variantDao(): VariantDao
    abstract fun movementDao(): MovementDao
    abstract fun customerDao(): CustomerDao
    abstract fun saleDao(): SaleDao
    abstract fun paymentDao(): PaymentDao
    abstract fun catalogDao(): CatalogDao

    /** Al pasar de v1 a v2 se cargan los niveles de NICE y las categorías base. */
    class Migration1To2 : AutoMigrationSpec {
        override fun onPostMigrate(db: SupportSQLiteDatabase) {
            SeedData.seedV2(db)
        }
    }

    companion object {
        const val NAME = "ventaclara.db"
        const val NICE_BRAND_ID = SeedData.NICE_BRAND_ID
        const val NICE_CODE_PATTERN = SeedData.NICE_CODE_PATTERN

        /** Datos iniciales: se ejecuta solo al crear la base por primera vez. */
        val seedCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                SeedData.seedV1(db)
                SeedData.seedV2(db)
            }
        }
    }
}
