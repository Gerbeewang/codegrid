package com.codegrid.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.codegrid.app.ui.inbound.InboundScreen
import com.codegrid.app.ui.inbound.NewItemScreen
import com.codegrid.app.ui.item.ItemDetailScreen
import com.codegrid.app.ui.logs.LogsScreen
import com.codegrid.app.ui.outbound.OutboundScreen
import com.codegrid.app.ui.settings.SettingsScreen
import com.codegrid.app.ui.shelf.ShelfScreen
import com.codegrid.app.ui.support.SupportScreen

/** 底部导航的 4 个 Tab。 */
enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SHELF("shelf", "货架", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    INBOUND("inbound", "入库", Icons.Rounded.Login, Icons.Outlined.Login),
    OUTBOUND("outbound", "出库", Icons.Rounded.Logout, Icons.Outlined.Logout),
    SETTINGS("settings", "设置", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

const val ROUTE_ITEM_DETAIL = "item/{itemId}"
const val ROUTE_NEW_ITEM = "new_item?barcode={barcode}"
const val ROUTE_LOGS = "logs"
const val ROUTE_SUPPORT = "support"

fun itemDetailRoute(itemId: Long) = "item/$itemId"
fun newItemRoute(barcode: String?) =
    if (barcode.isNullOrBlank()) "new_item" else "new_item?barcode=${android.net.Uri.encode(barcode)}"

@Composable
fun AppNavigation(
    viewModel: AppViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // 只有在一级页面显示底部导航栏
    val showBottomBar = currentRoute in MainTab.entries.map { it.route }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    MainTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(navController, tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val bottomBarHeight = innerPadding.calculateBottomPadding()
        NavHost(
            navController = navController,
            startDestination = MainTab.SHELF.route
        ) {
            composable(MainTab.SHELF.route) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarHeight)
                ) {
                    ShelfScreen(
                        viewModel = viewModel,
                        onOpenItem = { id -> navController.navigate(itemDetailRoute(id)) }
                    )
                }
            }
            composable(MainTab.INBOUND.route) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarHeight)
                ) {
                    InboundScreen(
                        viewModel = viewModel,
                        onCreateNew = { barcode -> navController.navigate(newItemRoute(barcode)) },
                        onOpenItem = { id -> navController.navigate(itemDetailRoute(id)) }
                    )
                }
            }
            composable(MainTab.OUTBOUND.route) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarHeight)
                ) {
                    OutboundScreen(
                        viewModel = viewModel,
                        onGoInbound = { navigateToTab(navController, MainTab.INBOUND.route) }
                    )
                }
            }
            composable(MainTab.SETTINGS.route) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarHeight)
                ) {
                    SettingsScreen(
                        viewModel = viewModel,
                        onOpenLogs = { navController.navigate(ROUTE_LOGS) },
                        onOpenSupport = { navController.navigate(ROUTE_SUPPORT) }
                    )
                }
            }
            composable(
                route = ROUTE_ITEM_DETAIL,
                arguments = listOf(navArgument("itemId") { type = NavType.LongType })
            ) { entry ->
                val itemId = entry.arguments?.getLong("itemId") ?: return@composable
                ItemDetailScreen(
                    viewModel = viewModel,
                    itemId = itemId,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = ROUTE_NEW_ITEM,
                arguments = listOf(
                    navArgument("barcode") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val barcode = entry.arguments?.getString("barcode")
                NewItemScreen(
                    viewModel = viewModel,
                    initialBarcode = barcode,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_LOGS) {
                LogsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(ROUTE_SUPPORT) {
                SupportScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}

private fun navigateToTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}
