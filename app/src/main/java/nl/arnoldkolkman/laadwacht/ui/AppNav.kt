package nl.arnoldkolkman.laadwacht.ui

import android.net.Uri
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import nl.arnoldkolkman.laadwacht.ui.detail.DetailScreen
import nl.arnoldkolkman.laadwacht.ui.favorites.FavoritesScreen
import nl.arnoldkolkman.laadwacht.ui.settings.SettingsScreen

/** Verzoek om een detailscherm te openen (bijv. vanuit een notificatie). */
data class OpenLocationRequest(val id: String, val lat: Double, val lon: Double, val nonce: Long = System.nanoTime())

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val STATUS = "status"
    const val PERMISSIONS = "permissions"
    const val DETAIL = "detail/{id}?lat={lat}&lon={lon}"
    fun detail(id: String, lat: Double, lon: Double) = "detail/${Uri.encode(id)}?lat=$lat&lon=$lon"
}

@Composable
fun AppNav(
    openRequest: OpenLocationRequest?,
    nav: NavHostController = rememberNavController(),
) {
    LaunchedEffect(openRequest) {
        openRequest?.let { nav.navigate(Routes.detail(it.id, it.lat, it.lon)) }
    }
    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onOpenLocation = { nav.navigate(Routes.detail(it.id, it.latitude, it.longitude)) },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) },
                favoritesContent = { m: Modifier ->
                    FavoritesScreen(onOpen = { nav.navigate(Routes.detail(it.locationId, it.latitude, it.longitude)) }, modifier = m)
                },
            )
        }
        composable(
            Routes.DETAIL,
            arguments = listOf(
                navArgument("id") { type = NavType.StringType },
                navArgument("lat") { type = NavType.StringType; nullable = true; defaultValue = null },
                navArgument("lon") { type = NavType.StringType; nullable = true; defaultValue = null },
            ),
        ) {
            DetailScreen(onBack = { nav.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { nav.popBackStack() },
                onOpenStatus = { nav.navigate(Routes.STATUS) },
                onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) },
            )
        }
        composable(Routes.STATUS) { Text("Statuspagina volgt in fase 4") }
        composable(Routes.PERMISSIONS) { Text("Onboarding volgt in fase 4") }
    }
}
