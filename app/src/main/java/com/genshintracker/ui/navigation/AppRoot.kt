package com.genshintracker.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.genshintracker.ui.characters.CharacterDetailScreen
import com.genshintracker.ui.characters.CharactersScreen
import com.genshintracker.ui.home.HomeScreen
import com.genshintracker.ui.inventory.InventoryScreen
import com.genshintracker.ui.planner.PlannerScreen
import com.genshintracker.ui.settings.SettingsScreen
import com.genshintracker.ui.weapons.WeaponDetailScreen
import com.genshintracker.ui.weapons.WeaponsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Inicio", Icons.Filled.Home),
    Tab("characters", "Personajes", Icons.Filled.People),
    Tab("weapons", "Armas", Icons.Filled.Shield),
    Tab("inventory", "Inventario", Icons.Filled.Inventory2),
    Tab("planner", "Planificador", Icons.Filled.CalendarMonth),
)

/** Acciones de navegación que reciben las pantallas. */
class Nav(private val c: NavHostController) {
    fun character(id: String) = c.navigate("character/$id")
    fun weapon(id: String) = c.navigate("weapon/$id")
    fun settings() = c.navigate("settings")
    fun back() = c.popBackStack()
    fun tab(route: String) = c.navigate(route) {
        popUpTo(c.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppRoot() {
    val controller = rememberNavController()
    val nav = Nav(controller)
    val entry by controller.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { nav.tab(t.route) },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    ) { inner ->
        NavHost(controller, startDestination = "home", modifier = Modifier.padding(bottom = inner.calculateBottomPadding())) {
            composable("home") { HomeScreen(nav) }
            composable("characters") { CharactersScreen(nav) }
            composable("weapons") { WeaponsScreen(nav) }
            composable("inventory") { InventoryScreen(nav) }
            composable("planner") { PlannerScreen(nav) }
            composable("settings") { SettingsScreen(nav) }
            composable("character/{id}") { CharacterDetailScreen(nav) }
            composable("weapon/{id}") { WeaponDetailScreen(nav) }
        }
    }
}
