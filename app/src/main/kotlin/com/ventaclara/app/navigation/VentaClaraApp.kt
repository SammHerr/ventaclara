package com.ventaclara.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ventaclara.app.R
import com.ventaclara.app.feature.backup.BackupScreen
import com.ventaclara.app.feature.catalog.CatalogCropScreen
import com.ventaclara.app.feature.catalog.CatalogDetailScreen
import com.ventaclara.app.feature.catalog.CatalogItemScreen
import com.ventaclara.app.feature.catalog.CatalogScreen
import com.ventaclara.app.feature.common.ComingSoonScreen
import com.ventaclara.app.feature.home.HomeScreen
import com.ventaclara.app.feature.inventory.InventoryScreen
import com.ventaclara.app.feature.inventory.ProductDetailScreen
import com.ventaclara.app.feature.inventory.ProductEditorScreen
import androidx.navigation.toRoute
import com.ventaclara.app.feature.more.MoreScreen
import com.ventaclara.app.feature.customers.CustomerDetailScreen
import com.ventaclara.app.feature.customers.CustomerEditorScreen
import com.ventaclara.app.feature.customers.CustomersScreen
import com.ventaclara.app.feature.sales.NewSaleScreen
import com.ventaclara.app.feature.sales.SaleDetailScreen
import com.ventaclara.app.feature.sales.SalesScreen
import com.ventaclara.app.feature.settings.SettingsScreen

/**
 * Estructura principal de la app.
 *
 * `NavigationSuiteScaffold` elige la navegación según el espacio disponible:
 * barra inferior en teléfonos, riel lateral en tabletas y teléfonos en horizontal.
 */
@Composable
fun VentaClaraApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    NavigationSuiteScaffold(
        modifier = modifier,
        navigationSuiteItems = {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination?.hierarchy?.any { it.hasRoute(destination.route::class) } == true
                item(
                    selected = selected,
                    onClick = { navController.navigateToTopLevel(destination) },
                    icon = {
                        Icon(
                            if (selected) destination.selectedIcon else destination.unselectedIcon,
                            contentDescription = null,
                        )
                    },
                    label = { NavLabel(stringResource(destination.label)) },
                )
            }
        },
    ) {
        NavHost(navController = navController, startDestination = HomeRoute) {
            composable<HomeRoute> {
                HomeScreen(
                    onOpenInventory = { navController.navigateToTopLevel(TopLevelDestination.INVENTORY) },
                    onOpenSales = { navController.navigateToTopLevel(TopLevelDestination.SALES) },
                    onOpenCustomers = { navController.navigateToTopLevel(TopLevelDestination.CUSTOMERS) },
                    onAddProduct = { navController.navigate(ProductEditorRoute()) },
                    onNewSale = { navController.navigate(NewSaleRoute()) },
                    onOpenBackup = { navController.navigate(BackupRoute) },
                )
            }
            composable<InventoryRoute> {
                InventoryScreen(
                    onOpenProduct = { navController.navigate(ProductDetailRoute(it)) },
                    onAddProduct = { navController.navigate(ProductEditorRoute()) },
                )
            }
            composable<ProductDetailRoute> {
                ProductDetailScreen(
                    onBack = navController::popBackStack,
                    onEdit = { navController.navigate(ProductEditorRoute(it)) },
                )
            }
            composable<ProductEditorRoute> {
                ProductEditorScreen(
                    onBack = navController::popBackStack,
                    onSaved = { id ->
                        // Al crear, se abre la ficha del producto nuevo; al editar, se regresa a la ficha.
                        val creating = it.toRoute<ProductEditorRoute>().productId == null
                        navController.popBackStack()
                        if (creating) navController.navigate(ProductDetailRoute(id))
                    },
                )
            }
            composable<SalesRoute> {
                SalesScreen(
                    onOpenSale = { navController.navigate(SaleDetailRoute(it)) },
                    onNewSale = { navController.navigate(NewSaleRoute()) },
                )
            }
            composable<CustomersRoute> {
                CustomersScreen(
                    onOpenCustomer = { navController.navigate(CustomerDetailRoute(it)) },
                    onAddCustomer = { navController.navigate(CustomerEditorRoute()) },
                )
            }
            composable<CustomerDetailRoute> {
                CustomerDetailScreen(
                    onBack = navController::popBackStack,
                    onEdit = { navController.navigate(CustomerEditorRoute(it)) },
                    onNewSale = { navController.navigate(NewSaleRoute(it)) },
                    onOpenSale = { navController.navigate(SaleDetailRoute(it)) },
                )
            }
            composable<CustomerEditorRoute> {
                CustomerEditorScreen(
                    onBack = navController::popBackStack,
                    onSaved = { id ->
                        val creating = it.toRoute<CustomerEditorRoute>().customerId == null
                        navController.popBackStack()
                        if (creating) navController.navigate(CustomerDetailRoute(id))
                    },
                )
            }
            composable<NewSaleRoute> {
                NewSaleScreen(
                    onBack = navController::popBackStack,
                    onSaved = { id ->
                        navController.popBackStack()
                        navController.navigate(SaleDetailRoute(id))
                    },
                )
            }
            composable<SaleDetailRoute> {
                SaleDetailScreen(
                    onBack = navController::popBackStack,
                    onOpenCustomer = { navController.navigate(CustomerDetailRoute(it)) { launchSingleTop = true } },
                )
            }
            composable<MoreRoute> {
                MoreScreen(
                    onOpenCatalog = { navController.navigate(CatalogRoute) },
                    onOpenOrders = { navController.navigate(OrdersRoute) },
                    onOpenReports = { navController.navigate(ReportsRoute) },
                    onOpenBackup = { navController.navigate(BackupRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable<CatalogRoute> {
                CatalogScreen(
                    onBack = navController::popBackStack,
                    onOpenCatalog = { navController.navigate(CatalogDetailRoute(it)) { launchSingleTop = true } },
                    onOpenItem = { navController.navigate(CatalogItemRoute(it)) },
                )
            }
            composable<CatalogDetailRoute> {
                CatalogDetailScreen(onBack = navController::popBackStack, onOpenItem = { navController.navigate(CatalogItemRoute(it)) })
            }
            composable<CatalogItemRoute> {
                CatalogItemScreen(
                    onBack = navController::popBackStack,
                    onAdjustPhoto = { navController.navigate(CatalogCropRoute(it)) },
                    onAddToInventory = { navController.navigate(ProductEditorRoute(catalogItemId = it)) },
                    onOpenProduct = { navController.navigate(ProductDetailRoute(it)) },
                )
            }
            composable<CatalogCropRoute> { CatalogCropScreen(onBack = navController::popBackStack) }
            composable<OrdersRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.orders_title),
                    icon = Icons.Outlined.LocalShipping,
                    headline = stringResource(R.string.orders_title),
                    body = stringResource(R.string.orders_empty_body),
                    phase = 5,
                    onBack = navController::popBackStack,
                )
            }
            composable<ReportsRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.reports_title),
                    icon = Icons.Outlined.Insights,
                    headline = stringResource(R.string.reports_title),
                    body = stringResource(R.string.reports_empty_body),
                    phase = 6,
                    onBack = navController::popBackStack,
                )
            }
            composable<BackupRoute> { BackupScreen(onBack = navController::popBackStack) }
            composable<SettingsRoute> { SettingsScreen(onBack = navController::popBackStack) }
        }
    }
}

/**
 * Etiqueta de la barra de navegación. Crece con el tamaño de letra hasta ×[MAX_NAV_LABEL_FONT_SCALE];
 * más allá, las cinco etiquetas no caben en un teléfono y se cortarían ("Catá…").
 * El resto de la app sí usa la escala completa del sistema.
 */
@Composable
private fun NavLabel(text: String) {
    val density = LocalDensity.current
    val capped = density.fontScale.coerceAtMost(MAX_NAV_LABEL_FONT_SCALE)
    CompositionLocalProvider(LocalDensity provides Density(density.density, capped)) {
        // Si aun así no cabe (p. ej. "Inventario" en pantallas angostas), la letra se reduce un poco
        // en lugar de cortar la palabra.
        Text(
            text,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = MaterialTheme.typography.labelMedium.fontSize),
        )
    }
}

private const val MAX_NAV_LABEL_FONT_SCALE = 1.3f

private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        // Evita acumular pantallas al cambiar de sección y conserva el estado de cada una.
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
