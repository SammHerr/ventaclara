package com.ventaclara.core.data

import com.google.common.truth.Truth.assertThat
import com.ventaclara.core.data.db.BrandEntity
import com.ventaclara.core.data.db.VentaClaraDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VentaClaraDatabaseTest {

    private lateinit var db: VentaClaraDatabase

    @Before
    fun setUp() {
        db = inMemoryDatabase()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun `la base nueva incluye la marca NICE`() = runTest {
        val brands = db.brandDao().observeActive().first()
        assertThat(brands.map { it.name }).containsExactly("NICE")
        assertThat(brands.single().codePattern).isEqualTo(VentaClaraDatabase.NICE_CODE_PATTERN)
    }

    @Test
    fun `la base nueva incluye niveles NICE y categorias base`() = runTest {
        val tiers = db.pricingDao().tiers(VentaClaraDatabase.NICE_BRAND_ID)
        assertThat(tiers.map { it.name to it.discountBp }).containsExactly(
            "Empresario" to 2500, "Cobre" to 3000, "Bronce" to 3500, "Plata" to 4000, "Oro o superior" to 4500,
        ).inOrder()
        assertThat(db.categoryDao().observeActive().first().map { it.name }).contains("Aretes")
    }

    @Test
    fun `no se duplican marcas con el mismo nombre`() = runTest {
        db.brandDao().insertIfAbsent(BrandEntity("otro-id", "NICE", null, 0, 0))
        assertThat(db.brandDao().observeActive().first()).hasSize(1)
    }

    @Test
    fun `el patron de NICE reconoce los codigos de los catalogos`() {
        val regex = Regex(VentaClaraDatabase.NICE_CODE_PATTERN)
        listOf("1026031", "1026032L", "926256", "1126191L", "426483").forEach {
            assertThat(regex.matches(it)).isTrue()
        }
        listOf("*1026045", "$849", "60 cm").forEach { assertThat(regex.matches(it)).isFalse() }
    }
}
