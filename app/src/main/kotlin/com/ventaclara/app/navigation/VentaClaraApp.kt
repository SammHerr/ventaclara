package com.ventaclara.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ShoppingBag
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
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ventaclara.app.R
import com.ventaclara.app.feature.common.ComingSoonScreen
import com.ventaclara.app.feature.home.HomeScreen
import com.ventaclara.app.feature.more.MoreScreen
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
            composable<HomeRoute> { HomeScreen() }
            composable<CatalogRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.nav_catalog),
                    icon = Icons.Outlined.AutoStories,
                    headline = stringResource(R.string.catalog_empty_title),
                    body = stringResource(R.string.catalog_empty_body),
                    phase = 4,
                )
            }
            composable<SalesRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.nav_sales),
                    icon = Icons.Outlined.ShoppingBag,
                    headline = stringResource(R.string.sales_empty_title),
                    body = stringResource(R.string.sales_empty_body),
                    phase = 2,
                )
            }
            composable<CustomersRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.nav_customers),
                    icon = Icons.Outlined.People,
                    headline = stringResource(R.string.customers_empty_title),
                    body = stringResource(R.string.customers_empty_body),
                    phase = 2,
                )
            }
            composable<MoreRoute> {
                MoreScreen(
                    onOpenInventory = { navController.navigate(InventoryRoute) },
                    onOpenOrders = { navController.navigate(OrdersRoute) },
                    onOpenReports = { navController.navigate(ReportsRoute) },
                    onOpenBackup = { navController.navigate(BackupRoute) },
                    onOpenSettings = { navController.navigate(SettingsRoute) },
                )
            }
            composable<InventoryRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.inventory_title),
                    icon = Icons.Outlined.Inventory2,
                    headline = stringResource(R.string.inventory_title),
                    body = stringResource(R.string.inventory_empty_body),
                    phase = 1,
                    onBack = navController::popBackStack,
                )
            }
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
            composable<BackupRoute> {
                ComingSoonScreen(
                    title = stringResource(R.string.backup_title),
                    icon = Icons.Outlined.CloudUpload,
                    headline = stringResource(R.string.backup_title),
                    body = stringResource(R.string.backup_empty_body),
                    phase = 3,
                    onBack = navController::popBackStack,
                )
            }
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
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
