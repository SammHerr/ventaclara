package com.ventaclara.core.data.catalog

import android.content.Context
import com.ventaclara.core.data.db.CatalogItemRow
import com.ventaclara.core.data.db.CatalogRow
import com.ventaclara.core.data.db.VentaClaraDatabase
import com.ventaclara.core.data.repository.Clock
import com.ventaclara.core.domain.catalog.Catalog
import com.ventaclara.core.domain.catalog.CatalogItem
import com.ventaclara.core.domain.catalog.CatalogItemEdit
import com.ventaclara.core.domain.catalog.CatalogRepository
import com.ventaclara.core.domain.catalog.ItemFilter
import com.ventaclara.core.domain.catalog.ItemStatus
import com.ventaclara.core.domain.catalog.PageRect
import com.ventaclara.core.domain.catalog.PhotoConfidence
import com.ventaclara.core.domain.catalog.ReviewLevel
import com.ventaclara.core.domain.common.TextNormalizer
import com.ventaclara.core.domain.money.Money
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class CatalogRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: VentaClaraDatabase,
    private val readers: PdfReaderFactory,
    private val clock: Clock,
) : CatalogRepository {
    private val dao get() = db.catalogDao()
    /** PdfRenderer no admite dos páginas abiertas a la vez. */
    private val renderLock = Mutex()

    override fun observeCatalogs(): Flow<List<Catalog>> = dao.observeCatalogs().map { rows -> rows.map { it.toDomain() } }

    override fun observeCatalog(id: String): Flow<Catalog?> = dao.observeCatalog(id).map { it?.toDomain() }

    override fun observeItems(catalogId: String, filter: ItemFilter, query: String): Flow<List<CatalogItem>> {
        val status = when (filter) {
            ItemFilter.ALL -> null
            ItemFilter.PENDING -> ItemStatus.PENDING.name
            ItemFilter.ACCEPTED -> ItemStatus.ACCEPTED.name
            ItemFilter.DISCARDED -> ItemStatus.DISCARDED.name
        }
        return dao.observeItems(catalogId, status, TextNormalizer.normalize(query)).map { rows -> rows.map { it.toDomain() } }
    }

    override fun search(query: String): Flow<List<CatalogItem>> =
        dao.search(TextNormalizer.normalize(query)).map { rows -> rows.map { it.toDomain() } }

    override fun observeItem(id: String): Flow<CatalogItem?> = dao.observeItem(id).map { it?.toDomain() }

    override suspend fun getItem(id: String): CatalogItem? = dao.getItemRow(id)?.toDomain()

    override suspend fun updateItem(id: String, edit: CatalogItemEdit) {
        val item = dao.getItem(id) ?: return
        val name = edit.name.trim().ifEmpty { item.name }
        val category = edit.category?.trim()?.ifEmpty { null }
        val attributes = edit.attributes.trim()
        dao.updateItem(
            item.copy(
                name = name, category = category, publicPriceCents = edit.publicPrice?.centavos, attributes = attributes,
                edited = true, searchText = CatalogImporter.searchText(item.code, name, attributes, category), updatedAt = clock.now(),
            ),
        )
    }

    override suspend fun setStatus(id: String, status: ItemStatus) = dao.setStatus(id, status.name, clock.now())

    override suspend fun acceptReady(catalogId: String): Int {
        val ready = dao.itemsOf(catalogId).filter { it.status == ItemStatus.PENDING.name && it.reviewLevel() == ReviewLevel.READY }
        val now = clock.now()
        ready.forEach { dao.setStatus(it.id, ItemStatus.ACCEPTED.name, now) }
        return ready.size
    }

    override suspend fun setCrop(id: String, crop: PageRect) = withContext(Dispatchers.IO) {
        val item = dao.getItem(id) ?: return@withContext
        val catalog = dao.getCatalog(item.catalogId) ?: return@withContext
        val rect = crop.normalized(catalog.pageWidth, catalog.pageHeight)
        val now = clock.now()
        // Nombre nuevo en cada recorte para que la foto anterior no quede en caché.
        val path = CatalogImporter.photoPath(id, now)
        renderLock.withLock {
            readers.open(File(context.filesDir, catalog.pdfPath)).use { pdf ->
                CatalogImages.saveCrop(pdf.render(item.page, CatalogImporter.RENDER_SCALE), rect, File(context.filesDir, path))
            }
        }
        item.photoPath?.let { File(context.filesDir, it).delete() }
        dao.updateItem(
            item.copy(
                cropX0 = rect.x0, cropTop = rect.top, cropX1 = rect.x1, cropBottom = rect.bottom, photoPath = path,
                photoConfidence = PhotoConfidence.HIGH.name, edited = true, updatedAt = now,
            ),
        )
    }

    override suspend fun pageImage(catalogId: String, page: Int): String? = withContext(Dispatchers.IO) {
        val catalog = dao.getCatalog(catalogId) ?: return@withContext null
        val out = File(context.cacheDir, "catalog_pages/$catalogId-$page.jpg")
        if (!out.exists()) {
            renderLock.withLock {
                readers.open(File(context.filesDir, catalog.pdfPath)).use { pdf ->
                    CatalogImages.savePage(pdf.render(page, PAGE_SCALE), out)
                }
            }
        }
        out.absolutePath
    }

    override suspend fun deleteCatalog(id: String) = withContext(Dispatchers.IO) {
        val catalog = dao.getCatalog(id) ?: return@withContext
        val photos = dao.itemsOf(id).mapNotNull { it.photoPath }
        dao.deleteCatalog(id)
        photos.forEach { File(context.filesDir, it).delete() }
        File(context.filesDir, catalog.pdfPath).delete()
        File(context.cacheDir, "catalog_pages").listFiles { f -> f.name.startsWith("$id-") }?.forEach { it.delete() }
        Unit
    }

    private fun CatalogRow.toDomain() = Catalog(
        id = catalog.id, brandId = catalog.brandId, brandName = brandName, edition = catalog.edition, title = catalog.title,
        fileName = catalog.fileName, pageCount = catalog.pageCount, pageWidth = catalog.pageWidth, pageHeight = catalog.pageHeight,
        importedAt = catalog.importedAt, itemCount = itemCount, pendingCount = pendingCount,
    )

    private fun CatalogItemRow.toDomain(): CatalogItem {
        val i = item
        val crop = if (i.cropX0 != null && i.cropTop != null && i.cropX1 != null && i.cropBottom != null) {
            PageRect(i.cropX0, i.cropTop, i.cropX1, i.cropBottom)
        } else {
            null
        }
        return CatalogItem(
            id = i.id, catalogId = i.catalogId, catalogTitle = catalogTitle, brandId = i.brandId, code = i.code, name = i.name,
            page = i.page, toneMayVary = i.toneMayVary, material = i.material, attributes = i.attributes,
            options = i.options.split('|').filter { it.isNotBlank() },
            publicPrice = i.publicPriceCents?.let(::Money), previousPrice = i.previousPriceCents?.let(::Money),
            category = i.category, notes = i.notes, crop = crop, photoPath = i.photoPath,
            photoConfidence = PhotoConfidence.valueOf(i.photoConfidence), status = ItemStatus.valueOf(i.status),
            inventoryProductId = productId,
        )
    }

    private fun com.ventaclara.core.data.db.CatalogItemEntity.reviewLevel(): ReviewLevel = when {
        publicPriceCents == null -> ReviewLevel.MISSING
        photoPath == null || photoConfidence != PhotoConfidence.HIGH.name || category == null -> ReviewLevel.CHECK
        else -> ReviewLevel.READY
    }

    companion object {
        /** 1.5 píxeles por punto: página nítida en pantalla para ajustar el recorte. */
        const val PAGE_SCALE = 1.5f
    }
}
