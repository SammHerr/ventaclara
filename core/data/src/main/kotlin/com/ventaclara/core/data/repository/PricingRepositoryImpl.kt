package com.ventaclara.core.data.repository

import com.ventaclara.core.data.db.PricingDao
import com.ventaclara.core.data.db.SellerBrandSettingsEntity
import com.ventaclara.core.domain.PricingRepository
import com.ventaclara.core.domain.pricing.BasisPoints
import com.ventaclara.core.domain.pricing.DiscountTier
import com.ventaclara.core.domain.pricing.SellerBrandSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PricingRepositoryImpl @Inject constructor(
    private val dao: PricingDao,
    private val clock: Clock,
) : PricingRepository {

    override fun observeTiers(brandId: String): Flow<List<DiscountTier>> =
        dao.observeTiers(brandId).map { list ->
            list.map { DiscountTier(it.id, it.brandId, it.name, BasisPoints(it.discountBp), it.requirement, it.position) }
        }

    override fun observeSettings(brandId: String): Flow<SellerBrandSettings?> =
        dao.observeSettings(brandId).map { it?.toDomain() }

    override suspend fun selectTier(brandId: String, tierId: String?) {
        // Elegir un nivel quita el descuento personalizado para que no haya dos fuentes de verdad.
        dao.upsertSettings(SellerBrandSettingsEntity(brandId, tierId, null, clock.now()))
    }

    override suspend fun setCustomDiscount(brandId: String, discount: BasisPoints?) {
        val current = dao.settings(brandId)
        dao.upsertSettings(
            SellerBrandSettingsEntity(
                brandId = brandId,
                tierId = if (discount != null) null else current?.tierId,
                customDiscountBp = discount?.value,
                updatedAt = clock.now(),
            ),
        )
    }

    private fun SellerBrandSettingsEntity.toDomain() =
        SellerBrandSettings(brandId, tierId, customDiscountBp?.let(::BasisPoints))
}
