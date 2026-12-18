package com.ventaclara.core.data.repository

import com.ventaclara.core.data.db.BrandDao
import com.ventaclara.core.data.db.CategoryDao
import com.ventaclara.core.data.db.CategoryEntity
import com.ventaclara.core.domain.CatalogSetupRepository
import com.ventaclara.core.domain.common.TextNormalizer
import com.ventaclara.core.domain.product.Brand
import com.ventaclara.core.domain.product.Category
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class CatalogSetupRepositoryImpl @Inject constructor(
    private val brandDao: BrandDao,
    private val categoryDao: CategoryDao,
    private val clock: Clock,
    private val ids: IdGenerator,
) : CatalogSetupRepository {

    override fun observeBrands(): Flow<List<Brand>> =
        brandDao.observeActive().map { list -> list.map { Brand(it.id, it.name) } }

    override fun observeCategories(): Flow<List<Category>> =
        categoryDao.observeActive().map { list -> list.map { Category(it.id, it.name) } }

    override suspend fun upsertCategory(name: String): Category {
        val clean = name.trim().replace(Regex("\\s+"), " ")
        require(clean.isNotEmpty()) { "El nombre de la categoría es obligatorio" }
        val key = TextNormalizer.normalize(clean)
        categoryDao.findByKey(key)?.let { return Category(it.id, it.name) }
        val now = clock.now()
        val entity = CategoryEntity(ids.newId(), clean, key, now, now)
        categoryDao.insert(entity)
        return Category(entity.id, entity.name)
    }
}
