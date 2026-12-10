package dev.ticker.converter.ui.nav

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import dev.ticker.converter.ui.trips.QuickSortRoute
import dev.ticker.converter.ui.trips.TripRoute
import dev.ticker.converter.ui.trips.TripsRoute
import dev.ticker.converter.ui.trips.TripsTabRoute
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.ticker.converter.AppContainer
import dev.ticker.converter.ui.components.BottomBar
import dev.ticker.converter.ui.components.Tab
import dev.ticker.converter.ui.convert.ConvertRoute
import dev.ticker.converter.ui.charts.ChartsRoute
import dev.ticker.converter.ui.camera.CameraRoute
import androidx.compose.ui.graphics.Color
import dev.ticker.converter.ui.theme.TickerColors
import dev.ticker.converter.ui.theme.SystemBarsFor
import dev.ticker.converter.ui.theme.TickerTheme
import dev.ticker.converter.ui.theme.dotGrid

/** A request to show [tab]; [seq] changes on every intent so asking for the same tab twice still navigates. */
data class LaunchRequest(val tab: Tab, val seq: Int)

@Composable
fun TickerNavHost(container: AppContainer, appDark: Boolean, activity: ComponentActivity, launchTab: LaunchRequest? = null) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val current = Tab.forRoute(entry?.destination?.route)
    val select: (Tab) -> Unit = select@{ tab ->
        if (tab == current && tab == Tab.TRIPS) {
            // Tapping Trips while a pushed Trips screen is open goes back to the tab root.
            nav.popBackStack(Tab.TRIPS.route, inclusive = false)
            return@select
        }
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    LaunchedEffect(launchTab) { launchTab?.let { select(it.tab) } }
    // Camera controls sit on the live picture, so the Camera tab (dock included) is always dark.
    val dark = appDark || current == Tab.CAMERA
    SystemBarsFor(activity, dark)
    TickerTheme(dark) {
        // The dot grid sits behind every tab and the dock; screens draw on a transparent background.
        Box(Modifier.fillMaxSize().dotGrid()) {
            Scaffold(
                containerColor = Color.Transparent,
                // A transparent container has no matching content colour, so name the text colour explicitly.
                contentColor = TickerColors.Text,
                // Each screen applies its own status-bar inset (Camera draws under it); the bottom bar pads itself.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = { BottomBar(current, select) },
            ) { padding ->
                NavHost(nav, startDestination = Tab.CONVERT.route, modifier = Modifier.padding(padding)) {
                    composable(Tab.CONVERT.route) { ConvertRoute(container) }
                    composable("trip/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { back ->
                        val id = back.arguments?.getString("id").orEmpty()
                        TripRoute(
                            container, id,
                            onBack = { nav.popBackStack() }, onOpenTrips = { nav.navigate("trips/all") { launchSingleTop = true } },
                            onSort = { nav.navigate("trip/$id/sort") { launchSingleTop = true } },
                        )
                    }
                    composable("trip/{id}/sort", arguments = listOf(navArgument("id") { type = NavType.StringType })) { back ->
                        QuickSortRoute(container, back.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
                    }
                    composable("trips/all") {
                        TripsRoute(container, onBack = { nav.popBackStack() }, onOpenTrip = { nav.navigate("trip/$it") })
                    }
                    composable(Tab.TRIPS.route) {
                        TripsTabRoute(
                            container, onOpenTrip = { nav.navigate("trip/$it") },
                            onOpenAll = { nav.navigate("trips/all") { launchSingleTop = true } },
                            onSort = { nav.navigate("trip/$it/sort") { launchSingleTop = true } },
                        )
                    }
                    composable(Tab.CHARTS.route) { ChartsRoute(container) }
                    composable(Tab.CAMERA.route) { CameraRoute(container, onOpenConvert = { select(Tab.CONVERT) }) }
                }
            }
        }
    }
}
