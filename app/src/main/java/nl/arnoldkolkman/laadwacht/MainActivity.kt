package nl.arnoldkolkman.laadwacht

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import nl.arnoldkolkman.laadwacht.ui.nearby.ListScreen
import nl.arnoldkolkman.laadwacht.ui.nearby.NearbyViewModel
import nl.arnoldkolkman.laadwacht.ui.theme.LaadwachtTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { LaadwachtTheme { Phase1Home() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Phase1Home(vm: NearbyViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.refreshAroundMe() }
    LaunchedEffect(Unit) {
        if (!state.hasLocationPermission) {
            launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
    Scaffold(topBar = { TopAppBar(title = { Text("AKO Laadwacht") }) }) { padding ->
        ListScreen(state, onRefresh = vm::refresh, onOpen = {}, modifier = Modifier.padding(padding))
    }
}
