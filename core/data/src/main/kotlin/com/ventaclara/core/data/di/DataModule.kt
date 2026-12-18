package com.ventaclara.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.ventaclara.core.data.db.BrandDao
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.repository.CatalogSetupRepositoryImpl
import com.ventaclara.core.data.repository.CustomerRepositoryImpl
import com.ventaclara.core.data.repository.SalesRepositoryImpl
import com.ventaclara.core.data.repository.Clock
import com.ventaclara.core.data.repository.IdGenerator
import com.ventaclara.core.data.repository.InventoryRepositoryImpl
import com.ventaclara.core.data.repository.PricingRepositoryImpl
import com.ventaclara.core.data.repository.ProductRepositoryImpl
import com.ventaclara.core.data.repository.SystemClock
import com.ventaclara.core.data.repository.UuidGenerator
import com.ventaclara.core.domain.CatalogSetupRepository
import com.ventaclara.core.domain.CustomerRepository
import com.ventaclara.core.domain.SalesRepository
import com.ventaclara.core.domain.InventoryRepository
import com.ventaclara.core.domain.PricingRepository
import com.ventaclara.core.domain.ProductRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import com.ventaclara.core.data.catalog.AndroidPdfReaderFactory
import com.ventaclara.core.data.catalog.CatalogRepositoryImpl
import com.ventaclara.core.data.catalog.PdfReaderFactory
import com.ventaclara.core.domain.catalog.CatalogRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Alcance de la aplicación para trabajos que deben seguir aunque se cierre la pantalla. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VentaClaraDatabase =
        Room.databaseBuilder(context, VentaClaraDatabase::class.java, VentaClaraDatabase.NAME)
            .addCallback(VentaClaraDatabase.seedCallback)
            .build()

    @Provides
    fun provideBrandDao(db: VentaClaraDatabase): BrandDao = db.brandDao()

    @Provides
    fun provideCategoryDao(db: VentaClaraDatabase) = db.categoryDao()

    @Provides
    fun providePricingDao(db: VentaClaraDatabase) = db.pricingDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("user_preferences") }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds abstract fun clock(impl: SystemClock): Clock
    @Binds abstract fun ids(impl: UuidGenerator): IdGenerator
    @Binds @Singleton abstract fun catalogSetup(impl: CatalogSetupRepositoryImpl): CatalogSetupRepository
    @Binds @Singleton abstract fun pricing(impl: PricingRepositoryImpl): PricingRepository
    @Binds @Singleton abstract fun products(impl: ProductRepositoryImpl): ProductRepository
    @Binds @Singleton abstract fun inventory(impl: InventoryRepositoryImpl): InventoryRepository
    @Binds @Singleton abstract fun customers(impl: CustomerRepositoryImpl): CustomerRepository
    @Binds @Singleton abstract fun sales(impl: SalesRepositoryImpl): SalesRepository
    @Binds @Singleton abstract fun catalogs(impl: CatalogRepositoryImpl): CatalogRepository
    @Binds abstract fun pdfReaders(impl: AndroidPdfReaderFactory): PdfReaderFactory
}
