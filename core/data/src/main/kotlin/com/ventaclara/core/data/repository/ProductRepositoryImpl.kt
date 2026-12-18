package com.ventaclara.core.data.repository

import androidx.room.withTransaction
import com.ventaclara.core.data.db.BrandDao
import com.ventaclara.core.data.db.InventoryMovementEntity
import com.ventaclara.core.data.db.ProductEntity
import com.ventaclara.core.data.db.ProductListRow
import com.ventaclara.core.data.db.VariantEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.domain.Outcome
import com.ventaclara.core.domain.ProductRepository
import com.ventaclara.core.domain.common.TextNormalizer
import com.ventaclara.core.domain.inventory.MovementType
import com.ventaclara.core.domain.money.Money
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.product.Brand
import com.ventaclara.core.domain.product.Category
import com.ventaclara.core.domain.product.Product
import com.ventaclara.core.domain.product.ProductDraft
import com.ventaclara.core.domain.product.ProductError
import com.ventaclara.core.domain.product.ProductListItem
import com.ventaclara.core.domain.product.ProductQuery
import com.ventaclara.core.domain.product.StockStatus
import com.ventaclara.core.domain.product.Variant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class ProductRepositoryImpl @Inject constructor(
    private val db: VentaClaraDatabase,
    private val clock: Clock,
    private val ids: IdGenerator,
) : ProductRepository {

    private val productDao = db.productDao()
    private val variantDao = db.variantDao()
    private val movementDao = db.movementDao()
    private val brandDao: BrandDao = db.brandDao()
    private val categoryDao = db.categoryDao()

    override fun observeProducts(query: ProductQuery): Flow<List<ProductListItem>> =
        productDao.observeList(TextNormalizer.normalize(query.text), query.filter.name, query.categoryId)
            .map { rows -> rows.map { it.toDomain() } }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProduct(id: String): Flow<Product?> =
        productDao.observeById(id).flatMapLatest { entity ->
            if (entity == null) {
                flowOf(null)
            } else {
                combine(
                    variantDao.observeByProduct(id),
                    brandDao.observeActive(),
                    categoryDao.observeActive(),
                ) { variants, brands, categories ->
                    entity.toDomain(
                        brand = brands.firstOrNull { it.id == entity.brandId }?.let { Brand(it.id, it.name) },
                        category = categories.firstOrNull { it.id == entity.categoryId }?.let { Category(it.id, it.name) },
                        variants = variants,
                    )
                }
            }
        }

    override suspend fun save(draft: ProductDraft): Outcome<String, ProductError> {
        val errors = draft.validate()
        if (errors.isNotEmpty()) return Outcome.Failure(errors)

        val code = draft.catalogCode.trim().uppercase().ifEmpty { null }
        val productId = draft.id ?: ids.newId()
        if (code != null && productDao.findIdByCode(draft.brandId, code, productId) != null) {
            return Outcome.Failure(listOf(ProductError.DuplicateCode))
        }

        db.withTransaction {
            val now = clock.now()
            val brandName = draft.brandId?.let { id -> brandDao.observeActive().first().firstOrNull { it.id == id }?.name }
            val categoryName = draft.categoryId?.let { id -> categoryDao.observeActive().first().firstOrNull { it.id == id }?.name }
            val existing = draft.id?.let { productDao.getById(it) }
            val entity = ProductEntity(
                id = productId,
                brandId = draft.brandId,
                categoryId = draft.categoryId,
                name = draft.name.trim(),
                catalogCode = code,
                description = draft.description.trim().ifEmpty { null },
                publicPriceCents = draft.publicPrice?.centavos,
                discountBp = draft.discount?.value,
                salePriceCents = draft.customSalePrice?.centavos,
                photoPath = draft.photoPath,
                notes = draft.notes.trim().ifEmpty { null },
                searchText = TextNormalizer.normalize(listOfNotNull(draft.name, code, brandName, categoryName).joinToString(" ")),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
            )
            if (existing == null) productDao.insert(entity) else productDao.update(entity)

            val currentVariants = if (existing == null) emptyList() else variantDao.allByProduct(productId)
            draft.variants.forEachIndexed { index, v ->
                val label = v.label.trim().ifEmpty { ProductDraft.DEFAULT_VARIANT }
                val current = v.id?.let { id -> currentVariants.firstOrNull { it.id == id } }
                if (current == null) {
                    val variantId = ids.newId()
                    variantDao.insert(
                        VariantEntity(
                            id = variantId, productId = productId, label = label,
                            labelKey = TextNormalizer.normalize(label), stock = 0, minStock = v.minStock,
                            costCents = v.cost?.centavos, position = index, createdAt = now, updatedAt = now,
                        ),
                    )
                    if (v.initialStock > 0) {
                        // El inventario inicial también queda en el libro de movimientos.
                        movementDao.insert(
                            InventoryMovementEntity(
                                id = ids.newId(), variantId = variantId, type = MovementType.INITIAL.name,
                                quantity = v.initialStock, unitCostCents = v.cost?.centavos,
                                reason = null, occurredAt = now, createdAt = now,
                            ),
                        )
                        variantDao.applyMovement(variantId, v.initialStock, v.cost?.centavos, now)
                    }
                } else {
                    // Al editar no se tocan existencias: se cambian con entradas o ajustes.
                    variantDao.update(
                        current.copy(
                            label = label, labelKey = TextNormalizer.normalize(label), minStock = v.minStock,
                            costCents = v.cost?.centavos, position = index, updatedAt = now, archivedAt = null,
                        ),
                    )
                }
            }
            // Variantes quitadas en el formulario: se archivan solo si no tienen existencias.
            val keptIds = draft.variants.mapNotNull { it.id }.toSet()
            currentVariants.filter { it.id !in keptIds && it.archivedAt == null }.forEach { removed ->
                if (removed.stock == 0) variantDao.update(removed.copy(archivedAt = now, updatedAt = now))
            }
        }
        return Outcome.Success(productId)
    }

    override suspend fun archive(id: String) = productDao.archive(id, clock.now())

    private fun ProductListRow.toDomain() = ProductListItem(
        id = id, name = name, catalogCode = catalogCode, brandName = brandName, categoryName = categoryName,
        photoPath = photoPath, salePrice = salePriceCents?.let(::Money), totalStock = totalStock,
        variantCount = variantCount,
        status = when {
            totalStock <= 0 -> StockStatus.OUT
            lowVariants > 0 -> StockStatus.LOW
            else -> StockStatus.AVAILABLE
        },
    )

    private fun ProductEntity.toDomain(brand: Brand?, category: Category?, variants: List<VariantEntity>) = Product(
        id = id, brand = brand, category = category, name = name, catalogCode = catalogCode,
        description = description, publicPrice = publicPriceCents?.let(::Money),
        discount = discountBp?.let(::BasisPoints), customSalePrice = salePriceCents?.let(::Money),
        photoPath = photoPath, notes = notes,
        variants = variants.map { Variant(it.id, it.productId, it.label, it.stock, it.minStock, it.costCents?.let(::Money)) },
        archived = archivedAt != null,
    )
}
