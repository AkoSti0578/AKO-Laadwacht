package nl.arnoldkolkman.laadwacht

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import org.osmdroid.config.Configuration
import java.io.File

@HiltAndroidApp
class LaadwachtApp : Application() {
    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
    }

    private fun configureOsmdroid() {
        val config = Configuration.getInstance()
        config.load(this, getSharedPreferences("osmdroid", MODE_PRIVATE))
        // OSM-tilebeleid vereist een eigen User-Agent.
        config.userAgentValue = "$packageName/${BuildConfig.VERSION_NAME}"
        val base = File(cacheDir, "osmdroid")
        config.osmdroidBasePath = base
        config.osmdroidTileCache = File(base, "tiles")
    }
}
