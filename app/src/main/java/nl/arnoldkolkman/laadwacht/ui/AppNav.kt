package nl.arnoldkolkman.laadwacht.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import nl.arnoldkolkman.laadwacht.ui.detail.DetailScreen
import nl.arnoldkolkman.laadwacht.ui.favorites.FavoritesScreen
import nl.arnoldkolkman.laadwacht.ui.onboarding.OnboardingScreen
import nl.arnoldkolkman.laadwacht.ui.settings.SettingsScreen
import nl.arnoldkolkman.laadwacht.ui.status.StatusScreen

/** Verzoek om een detailscherm te openen (bijv. vanuit een notificatie). */
data class OpenLocationRequest(val id: String, val lat: Double, val lon: Double, val nonce: Long = System.nanoTime())

object Routes {
    const val ONBOARDING = "onboarding"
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
    appVm: AppViewModel = hiltViewModel(),
) {
    val onboardingDone by appVm.onboardingDone.collectAsStateWithLifecycle()
    val done = onboardingDone ?: return // DataStore nog niet geladen

    LaunchedEffect(openRequest) {
        openRequest?.let { nav.navigate(Routes.detail(it.id, it.lat, it.lon)) }
    }
    NavHost(nav, startDestination = if (done) Routes.HOME else Routes.ONBOARDING) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                isOnboarding = true,
                onDone = {
                    appVm.finishOnboarding()
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                },
                onBack = {},
            )
        }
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
        composable(Routes.STATUS) {
            StatusScreen(onBack = { nav.popBackStack() }, onOpenPermissions = { nav.navigate(Routes.PERMISSIONS) })
        }
        composable(Routes.PERMISSIONS) {
            DisposableEffect(Unit) { onDispose { appVm.resyncGeofences() } }
            OnboardingScreen(
                isOnboarding = false,
                onDone = {},
                onBack = { nav.popBackStack() },
            )
        }
    }
}
