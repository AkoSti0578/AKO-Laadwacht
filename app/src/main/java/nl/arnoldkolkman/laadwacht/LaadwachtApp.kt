package nl.arnoldkolkman.laadwacht

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import dagger.hilt.android.HiltAndroidApp
import nl.arnoldkolkman.laadwacht.geofence.RegisterGeofencesWorker
import nl.arnoldkolkman.laadwacht.notify.Notifier
import org.osmdroid.config.Configuration
import java.io.File
import javax.inject.Inject
import androidx.work.Configuration as WorkConfiguration

@HiltAndroidApp
class LaadwachtApp : Application(), WorkConfiguration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: Notifier

    override val workManagerConfiguration: WorkConfiguration
        get() = WorkConfiguration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        configureOsmdroid()
        notifier.ensureChannels()
        RegisterGeofencesWorker.schedulePeriodic(this)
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
