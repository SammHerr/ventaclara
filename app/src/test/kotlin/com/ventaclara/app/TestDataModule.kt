package com.ventaclara.app

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.room.Room
import com.ventaclara.core.data.db.BrandDao
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.di.DataModule
import dagger.Module
import dagger.Provides
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.hilt.testing.TestInstallIn
import java.io.File
import java.util.UUID
import javax.inject.Singleton

/** Base de datos en memoria para las pruebas de pantallas: cada prueba empieza vacía. */
@Module
@TestInstallIn(components = [SingletonComponent::class], replaces = [DataModule::class])
object TestDataModule {
    @Provides
    @Singleton
    fun db(@ApplicationContext context: Context): VentaClaraDatabase =
        Room.inMemoryDatabaseBuilder(context, VentaClaraDatabase::class.java)
            .addCallback(VentaClaraDatabase.seedCallback)
            .allowMainThreadQueries()
            .build()

    @Provides fun brandDao(db: VentaClaraDatabase): BrandDao = db.brandDao()
    @Provides fun categoryDao(db: VentaClaraDatabase) = db.categoryDao()
    @Provides fun pricingDao(db: VentaClaraDatabase) = db.pricingDao()

    @Provides
    @Singleton
    fun dataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { File(context.cacheDir, "prefs-${UUID.randomUUID()}.preferences_pb") }
}
