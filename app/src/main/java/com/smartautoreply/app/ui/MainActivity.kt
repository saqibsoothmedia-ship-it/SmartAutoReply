package com.smartautoreply.app.ui

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.smartautoreply.app.R
import com.smartautoreply.app.domain.ModeType
import com.smartautoreply.app.ui.screens.AboutScreen
import com.smartautoreply.app.ui.screens.ContactsScreen
import com.smartautoreply.app.ui.screens.DashboardScreen
import com.smartautoreply.app.ui.screens.LogScreen
import com.smartautoreply.app.ui.screens.ModeEditorScreen
import com.smartautoreply.app.ui.screens.PermissionsScreen
import com.smartautoreply.app.ui.screens.PrayerScreen
import com.smartautoreply.app.ui.screens.SettingsScreen
import com.smartautoreply.app.ui.theme.SmartAutoReplyTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()
            SmartAutoReplyTheme(settings.themeMode) { AppRoot(vm) }
        }
    }

    override fun onResume() {
        super.onResume()
        SystemIntents.rebindListener(this)
    }
}

object Routes {
    const val HOME = "home"
    const val PRAYER = "prayer"
    const val CONTACTS = "contacts"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{type}"
    const val PERMISSIONS = "permissions"
    const val LOG = "log"
    const val ABOUT = "about"
    fun editor(type: ModeType) = "editor/${type.name}"
}

private data class Tab(val route: String, val labelRes: Int, val icon: ImageVector)

@Composable
private fun AppRoot(vm: MainViewModel) {
    val nav = rememberNavController()
    val tabs = listOf(
        Tab(Routes.HOME, R.string.tab_home, Icons.Filled.Home),
        Tab(Routes.PRAYER, R.string.tab_prayer, Icons.Filled.Schedule),
        Tab(Routes.CONTACTS, R.string.tab_contacts, Icons.Filled.People),
        Tab(Routes.SETTINGS, R.string.tab_settings, Icons.Filled.Settings),
    )
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = tabs.any { it.route == current }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = current == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, null) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = Routes.HOME, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
            composable(Routes.HOME) {
                DashboardScreen(
                    vm,
                    onOpenMode = { nav.navigate(Routes.editor(it)) },
                    onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) },
                    onOpenLog = { nav.navigate(Routes.LOG) },
                )
            }
            composable(Routes.PRAYER) { PrayerScreen(vm) }
            composable(Routes.CONTACTS) { ContactsScreen(vm) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    vm,
                    onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) },
                    onOpenLog = { nav.navigate(Routes.LOG) },
                    onOpenAbout = { nav.navigate(Routes.ABOUT) },
                )
            }
            composable(Routes.EDITOR, arguments = listOf(navArgument("type") { type = NavType.StringType })) { entry ->
                val type = ModeType.fromName(entry.arguments?.getString("type")) ?: ModeType.BUSY
                ModeEditorScreen(
                    vm, type,
                    onBack = { nav.popBackStack() },
                    onOpenPrayer = {
                        nav.navigate(Routes.PRAYER) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.PERMISSIONS) { PermissionsScreen(onBack = { nav.popBackStack() }, onOpenAbout = { nav.navigate(Routes.ABOUT) }) }
            composable(Routes.LOG) { LogScreen(vm, onBack = { nav.popBackStack() }) }
            composable(Routes.ABOUT) { AboutScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
