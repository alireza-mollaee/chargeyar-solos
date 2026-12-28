package ir.solosmarket.chargeyar.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import ir.solosmarket.chargeyar.ui.screens.AboutScreen
import ir.solosmarket.chargeyar.ui.screens.BankScreen
import ir.solosmarket.chargeyar.ui.screens.BasicExpensesScreen
import ir.solosmarket.chargeyar.ui.screens.CalendarScreen
import ir.solosmarket.chargeyar.ui.screens.CategoriesScreen
import ir.solosmarket.chargeyar.ui.screens.ChargesScreen
import ir.solosmarket.chargeyar.ui.screens.DashboardScreen
import ir.solosmarket.chargeyar.ui.screens.ExpensesScreen
import ir.solosmarket.chargeyar.ui.screens.FundScreen
import ir.solosmarket.chargeyar.ui.screens.InsuranceScreen
import ir.solosmarket.chargeyar.ui.screens.MoreScreen
import ir.solosmarket.chargeyar.ui.screens.PaymentsScreen
import ir.solosmarket.chargeyar.ui.screens.PeriodDetailScreen
import ir.solosmarket.chargeyar.ui.screens.ReportsScreen
import ir.solosmarket.chargeyar.ui.screens.SettingsScreen
import ir.solosmarket.chargeyar.ui.screens.UnitsScreen

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun AppRoot() {
    val vm: AppViewModel = viewModel()
    val settingsState by vm.settings.collectAsState()
    CompositionLocalProvider(LocalRial provides (settingsState?.rialMode ?: false)) {
        val nav = rememberNavController()
        val backEntry by nav.currentBackStackEntryAsState()
        val route = backEntry?.destination?.route ?: "dashboard"
        val items = listOf(
            BottomItem("dashboard", "داشبورد", Icons.Filled.Home),
            BottomItem("units", "واحدها", Icons.Filled.People),
            BottomItem("charges", "شارژ", Icons.Filled.ReceiptLong),
            BottomItem("expenses", "هزینه‌ها", Icons.Filled.Paid),
            BottomItem("more", "بیشتر", Icons.Filled.Menu)
        )
        Scaffold(
            bottomBar = {
                NavigationBar {
                    items.forEach { bi ->
                        NavigationBarItem(
                            selected = route == bi.route,
                            onClick = {
                                nav.navigate(bi.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(bi.icon, contentDescription = bi.label) },
                            label = { Text(bi.label) }
                        )
                    }
                }
            }
        ) { pad ->
            NavHost(
                navController = nav,
                startDestination = "dashboard",
                modifier = Modifier.padding(pad)
            ) {
                composable("dashboard") { DashboardScreen(vm, nav) }
                composable("units") { UnitsScreen(vm) }
                composable("charges") { ChargesScreen(vm, nav) }
                composable("charge/{id}") { entry ->
                    PeriodDetailScreen(
                        vm,
                        entry.arguments?.getString("id")?.toLongOrNull() ?: 0L,
                        nav
                    )
                }
                composable("payments") { PaymentsScreen(vm) }
                composable("expenses") { ExpensesScreen(vm) }
                composable("fund") { FundScreen(vm) }
                composable("categories") { CategoriesScreen(vm) }
                composable("insurance") { InsuranceScreen(vm) }
                composable("reports") { ReportsScreen(vm) }
                composable("settings") { SettingsScreen(vm) }
                composable("about") { AboutScreen(vm) }
                composable("more") { MoreScreen(nav) }
                composable("bank") { BankScreen(vm) }
                composable("calendar") { CalendarScreen(vm) }
                composable("basics") { BasicExpensesScreen(vm) }
            }
        }
    }
}
