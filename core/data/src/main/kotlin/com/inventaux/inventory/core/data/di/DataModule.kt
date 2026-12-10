package com.inventaux.inventory.core.data.di

import android.content.Context
import com.inventaux.inventory.core.data.repository.OfflineBusinessRepository
import com.inventaux.inventory.core.data.repository.OfflineCategoryRepository
import com.inventaux.inventory.core.data.repository.OfflineMovementRepository
import com.inventaux.inventory.core.data.repository.OfflineProductRepository
import com.inventaux.inventory.core.database.InventoryDatabase
import com.inventaux.inventory.core.database.dao.BusinessDao
import com.inventaux.inventory.core.database.dao.CatalogDao
import com.inventaux.inventory.core.database.dao.MovementDao
import com.inventaux.inventory.core.domain.repository.BusinessRepository
import com.inventaux.inventory.core.domain.repository.CategoryRepository
import com.inventaux.inventory.core.domain.repository.IdGenerator
import com.inventaux.inventory.core.domain.repository.MovementRepository
import com.inventaux.inventory.core.domain.repository.ProductRepository
import com.inventaux.inventory.core.domain.repository.TimeProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.UUID
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): InventoryDatabase = InventoryDatabase.create(context)

    @Provides
    fun provideBusinessDao(db: InventoryDatabase): BusinessDao = db.businessDao()

    @Provides
    fun provideCatalogDao(db: InventoryDatabase): CatalogDao = db.catalogDao()

    @Provides
    fun provideMovementDao(db: InventoryDatabase): MovementDao = db.movementDao()

    @Provides
    fun provideTimeProvider(): TimeProvider = TimeProvider { System.currentTimeMillis() }

    @Provides
    fun provideIdGenerator(): IdGenerator = IdGenerator { UUID.randomUUID().toString() }
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class RepositoryModule {
    @Binds
    abstract fun bindBusinessRepository(impl: OfflineBusinessRepository): BusinessRepository

    @Binds
    abstract fun bindCategoryRepository(impl: OfflineCategoryRepository): CategoryRepository

    @Binds
    abstract fun bindProductRepository(impl: OfflineProductRepository): ProductRepository

    @Binds
    abstract fun bindMovementRepository(impl: OfflineMovementRepository): MovementRepository
}
