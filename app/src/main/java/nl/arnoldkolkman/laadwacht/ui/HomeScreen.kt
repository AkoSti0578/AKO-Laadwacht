package nl.arnoldkolkman.laadwacht.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.arnoldkolkman.laadwacht.model.ChargingLocation
import nl.arnoldkolkman.laadwacht.ui.nearby.FilterSheet
import nl.arnoldkolkman.laadwacht.ui.nearby.ListScreen
import nl.arnoldkolkman.laadwacht.ui.nearby.MapScreen
import nl.arnoldkolkman.laadwacht.ui.nearby.NearbyViewModel
import nl.arnoldkolkman.laadwacht.ui.nearby.isDefault

enum class HomeTab(val label: String, val icon: ImageVector) {
    LIST("Lijst", Icons.AutoMirrored.Filled.List),
    MAP("Kaart", Icons.Default.Map),
    FAVORITES("Favorieten", Icons.Default.Star),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLocation: (ChargingLocation) -> Unit,
    onOpenSettings: () -> Unit,
    favoritesContent: @Composable (Modifier) -> Unit,
    vm: NearbyViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(HomeTab.LIST) }
    var showFilter by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        vm.refreshAroundMe()
    }
    LaunchedEffect(Unit) {
        if (!state.hasLocationPermission) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tab == HomeTab.FAVORITES) "Favorieten" else "AKO Laadwacht") },
                actions = {
                    if (tab != HomeTab.FAVORITES) {
                        IconButton(onClick = { showFilter = true }) {
                            Icon(
                                if (state.filter.isDefault()) Icons.Default.FilterAltOff else Icons.Default.FilterAlt,
                                contentDescription = "Filters",
                            )
                        }
                    }
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Instellingen") }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                HomeTab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        val m = Modifier.padding(padding)
        when (tab) {
            HomeTab.LIST -> ListScreen(state, onRefresh = vm::refresh, onOpen = { onOpenLocation(it.location) }, modifier = m)
            HomeTab.MAP -> MapScreen(
                state,
                onAreaChanged = vm::onMapAreaChanged,
                onMyLocation = vm::refreshAroundMe,
                onOpen = { onOpenLocation(it.location) },
                modifier = m,
            )
            HomeTab.FAVORITES -> favoritesContent(m)
        }
    }
    if (showFilter) FilterSheet(state.filter, onChange = vm::setFilter, onDismiss = { showFilter = false })
}
