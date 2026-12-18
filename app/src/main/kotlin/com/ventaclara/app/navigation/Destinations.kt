package com.ventaclara.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.ui.graphics.vector.ImageVector
import com.ventaclara.app.R
import kotlinx.serialization.Serializable

/* Rutas tipadas de Navigation Compose. */

@Serializable data object HomeRoute
@Serializable data object InventoryRoute
@Serializable data object SalesRoute
@Serializable data object CustomersRoute
@Serializable data object MoreRoute
@Serializable data object CatalogRoute
@Serializable data object OrdersRoute
@Serializable data object ReportsRoute
@Serializable data object BackupRoute
@Serializable data object SettingsRoute
@Serializable data class ProductDetailRoute(val productId: String)
/** `productId` nulo = producto nuevo; `catalogItemId` lo llena con un producto del catálogo. */
@Serializable data class ProductEditorRoute(val productId: String? = null, val catalogItemId: String? = null)
@Serializable data class CatalogDetailRoute(val catalogId: String)
@Serializable data class CatalogItemRoute(val itemId: String)
@Serializable data class CatalogCropRoute(val itemId: String)
@Serializable data class CustomerDetailRoute(val customerId: String)
/** `customerId` nulo = clienta nueva. */
@Serializable data class CustomerEditorRoute(val customerId: String? = null)
@Serializable data class SaleDetailRoute(val saleId: String)
/** `customerId` opcional: la venta se abre ya con la clienta elegida. */
@Serializable data class NewSaleRoute(val customerId: String? = null)

/**
 * Las cinco secciones de la barra de navegación principal.
 * Inventario ocupa el lugar de Catálogo desde la Fase 1 (ADR-019): es lo que la
 * vendedora usa a diario; los catálogos y pedidos viven en "Más".
 */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(HomeRoute, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    INVENTORY(InventoryRoute, R.string.nav_inventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    SALES(SalesRoute, R.string.nav_sales, Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag),
    CUSTOMERS(CustomersRoute, R.string.nav_customers, Icons.Filled.People, Icons.Outlined.People),
    MORE(MoreRoute, R.string.nav_more, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz),
}
