package com.ccjd.inventario.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.ccjd.inventario.R
import com.ccjd.inventario.core.model.ProductId
import com.ccjd.inventario.core.ui.adaptive.isCompactWidth
import com.ccjd.inventario.feature.catalog.CategoriesScreen
import com.ccjd.inventario.feature.catalog.PRODUCT_ID_ARG
import com.ccjd.inventario.feature.catalog.ProductDetailScreen
import com.ccjd.inventario.feature.catalog.ProductEditScreen
import com.ccjd.inventario.feature.catalog.ProductListScreen
import com.ccjd.inventario.feature.catalog.RotationScreen
import com.ccjd.inventario.feature.catalog.SummaryScreen
import com.ccjd.inventario.feature.movements.HistoryScreen
import com.ccjd.inventario.feature.movements.MOVEMENT_PRODUCT_ID_ARG
import com.ccjd.inventario.feature.movements.RegisterMovementScreen
import com.ccjd.inventario.feature.quickadd.QuickAddScreen
import com.ccjd.inventario.feature.setup.SettingsScreen

/** Rutas de navegación. Los argumentos opcionales van como query (?productId=…). */
private object Routes {
    const val PRODUCTS = "products"
    const val PRODUCT_DETAIL = "product/{$PRODUCT_ID_ARG}"
    const val PRODUCT_NEW = "product-edit"
    const val PRODUCT_EDIT = "product-edit/{$PRODUCT_ID_ARG}"
    const val CATEGORIES = "categories"
    const val REGISTER = "register?$MOVEMENT_PRODUCT_ID_ARG={$MOVEMENT_PRODUCT_ID_ARG}"
    const val HISTORY = "history?$MOVEMENT_PRODUCT_ID_ARG={$MOVEMENT_PRODUCT_ID_ARG}"
    const val SUMMARY = "summary"
    const val ROTATION = "rotation"
    const val QUICK_ADD = "quick-add"
    const val SETTINGS = "settings"

    fun productDetail(id: ProductId) = "product/${id.value}"
    fun productEdit(id: ProductId) = "product-edit/${id.value}"
    fun register(id: ProductId? = null) = if (id == null) "register" else "register?$MOVEMENT_PRODUCT_ID_ARG=${id.value}"
    fun history(id: ProductId? = null) = if (id == null) "history" else "history?$MOVEMENT_PRODUCT_ID_ARG=${id.value}"
}

private data class TopLevel(val route: String, val navigateTo: String, val label: Int, val icon: ImageVector)

private val TOP_LEVEL = listOf(
    TopLevel(Routes.PRODUCTS, Routes.PRODUCTS, R.string.nav_products, Icons.Filled.List),
    TopLevel(Routes.QUICK_ADD, Routes.QUICK_ADD, R.string.nav_quick_add, Icons.Filled.Add),
    TopLevel(Routes.REGISTER, Routes.register(), R.string.nav_register, Icons.Filled.ShoppingCart),
    TopLevel(Routes.HISTORY, Routes.history(), R.string.nav_history, Icons.Filled.DateRange),
    TopLevel(Routes.SUMMARY, Routes.SUMMARY, R.string.nav_summary, Icons.Filled.Info),
    TopLevel(Routes.CATEGORIES, Routes.CATEGORIES, R.string.nav_categories, Icons.Filled.Menu),
    TopLevel(Routes.SETTINGS, Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings),
)

/** Estructura principal para tablet: riel de navegación a la izquierda y contenido a la derecha. */
@Composable
fun InventoryApp(businessName: String, integrityProblems: Int, onDismissIntegrity: () -> Unit) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val content: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier) {
            if (integrityProblems > 0) IntegrityWarning(integrityProblems, onDismissIntegrity)
            InventoryNavHost(navController)
        }
    }

    if (isCompactWidth()) {
        // Teléfono: contenido arriba y menú inferior.
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            content(Modifier.weight(1f))
            NavigationBar {
                TOP_LEVEL.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = { navController.navigateTopLevel(item.navigateTo) },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(stringResource(item.label), maxLines = 1) },
                        // Con siete secciones solo se ve el nombre de la elegida.
                        alwaysShowLabel = false,
                    )
                }
            }
        }
    } else {
        Row(Modifier.fillMaxSize().safeDrawingPadding()) {
            NavigationRail(header = { Text(businessName, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(8.dp)) }) {
                TOP_LEVEL.forEach { item ->
                    NavigationRailItem(
                        selected = currentRoute == item.route,
                        onClick = { navController.navigateTopLevel(item.navigateTo) },
                        icon = { Icon(item.icon, contentDescription = null) },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
            content(Modifier.weight(1f))
        }
    }
}

@Composable
private fun IntegrityWarning(problems: Int, onDismiss: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.integrity_warning, problems), modifier = Modifier.weight(1f))
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.integrity_dismiss)) }
        }
    }
}

/**
 * Cada sección del menú abre siempre su pantalla principal. No se restaura la pila anterior: así
 * "Productos" no vuelve a una pantalla de otra sección (por ejemplo Categorías) visitada desde ella.
 */
private fun NavHostController.navigateTopLevel(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id)
    launchSingleTop = true
}

@Composable
private fun InventoryNavHost(navController: NavHostController) {
    val productArg = listOf(navArgument(PRODUCT_ID_ARG) { type = NavType.StringType })
    val optionalProductArg = listOf(
        navArgument(MOVEMENT_PRODUCT_ID_ARG) {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        },
    )
    NavHost(navController, startDestination = Routes.PRODUCTS) {
        composable(Routes.PRODUCTS) {
            ProductListScreen(
                onOpenProduct = { navController.navigate(Routes.productDetail(it)) },
                onNewProduct = { navController.navigate(Routes.PRODUCT_NEW) },
            )
        }
        composable(Routes.PRODUCT_DETAIL, arguments = productArg) {
            ProductDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.productEdit(it)) },
                onRegisterMovement = { navController.navigate(Routes.register(it)) },
                onHistory = { navController.navigate(Routes.history(it)) },
            )
        }
        composable(Routes.PRODUCT_NEW) {
            ProductEditScreen(
                onBack = { navController.popBackStack() },
                onSaved = { id ->
                    navController.navigate(Routes.productDetail(id)) { popUpTo(Routes.PRODUCTS) }
                },
                onOpenCategories = { navController.navigateTopLevel(Routes.CATEGORIES) },
            )
        }
        composable(Routes.PRODUCT_EDIT, arguments = productArg) {
            ProductEditScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
                onOpenCategories = { navController.navigateTopLevel(Routes.CATEGORIES) },
            )
        }
        composable(Routes.CATEGORIES) { CategoriesScreen() }
        composable(Routes.QUICK_ADD) { QuickAddScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }
        composable(Routes.REGISTER, arguments = optionalProductArg) { RegisterMovementScreen() }
        composable(Routes.HISTORY, arguments = optionalProductArg) { HistoryScreen() }
        composable(Routes.SUMMARY) {
            SummaryScreen(
                onOpenProduct = { navController.navigate(Routes.productDetail(it)) },
                onOpenRotation = { navController.navigate(Routes.ROTATION) },
            )
        }
        composable(Routes.ROTATION) {
            RotationScreen(
                onBack = { navController.popBackStack() },
                onOpenProduct = { navController.navigate(Routes.productDetail(it)) },
            )
        }
    }
}
