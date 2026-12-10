package com.inventaux.inventory.core.data.di

import android.content.Context
import com.inventaux.inventory.core.data.repository.OfflineMovementRepository
import com.inventaux.inventory.core.database.InventoryDatabase
import com.inventaux.inventory.core.database.dao.MovementDao
import com.inventaux.inventory.core.domain.repository.MovementRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): InventoryDatabase = InventoryDatabase.create(context)

    @Provides
    fun provideMovementDao(db: InventoryDatabase): MovementDao = db.movementDao()
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds
    abstract fun bindMovementRepository(impl: OfflineMovementRepository): MovementRepository
}
