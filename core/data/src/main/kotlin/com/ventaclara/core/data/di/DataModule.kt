package com.ventaclara.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.ventaclara.core.data.db.BrandDao
import com.ventaclara.core.data.db.VentaClaraDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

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
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("user_preferences") }
}
