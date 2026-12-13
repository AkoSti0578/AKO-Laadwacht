package nl.arnoldkolkman.laadwacht

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import nl.arnoldkolkman.laadwacht.ui.AppNav
import nl.arnoldkolkman.laadwacht.ui.OpenLocationRequest
import nl.arnoldkolkman.laadwacht.ui.theme.LaadwachtTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var openRequest by mutableStateOf<OpenLocationRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent { LaadwachtTheme { AppNav(openRequest) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val id = intent?.getStringExtra(EXTRA_LOCATION_ID) ?: return
        openRequest = OpenLocationRequest(
            id = id,
            lat = intent.getDoubleExtra(EXTRA_LAT, 0.0),
            lon = intent.getDoubleExtra(EXTRA_LON, 0.0),
        )
    }

    companion object {
        const val EXTRA_LOCATION_ID = "location_id"
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
    }
}
