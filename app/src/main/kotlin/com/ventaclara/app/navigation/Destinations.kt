package com.ventaclara.app.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.ui.graphics.vector.ImageVector
import com.ventaclara.app.R
import kotlinx.serialization.Serializable

/* Rutas tipadas de Navigation Compose. */

@Serializable data object HomeRoute
@Serializable data object CatalogRoute
@Serializable data object SalesRoute
@Serializable data object CustomersRoute
@Serializable data object MoreRoute
@Serializable data object InventoryRoute
@Serializable data object OrdersRoute
@Serializable data object ReportsRoute
@Serializable data object BackupRoute
@Serializable data object SettingsRoute

/** Las cinco secciones de la barra de navegación principal. */
enum class TopLevelDestination(
    val route: Any,
    @StringRes val label: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME(HomeRoute, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home),
    CATALOG(CatalogRoute, R.string.nav_catalog, Icons.Filled.AutoStories, Icons.Outlined.AutoStories),
    SALES(SalesRoute, R.string.nav_sales, Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag),
    CUSTOMERS(CustomersRoute, R.string.nav_customers, Icons.Filled.People, Icons.Outlined.People),
    MORE(MoreRoute, R.string.nav_more, Icons.Filled.MoreHoriz, Icons.Outlined.MoreHoriz),
}
