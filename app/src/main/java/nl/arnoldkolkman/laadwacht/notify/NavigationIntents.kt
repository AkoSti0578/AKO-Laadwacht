package nl.arnoldkolkman.laadwacht.notify

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

object NavigationIntents {
    const val GOOGLE_MAPS = "com.google.android.apps.maps"

    /**
     * `google.navigation:q=lat,lng` als Google Maps er is; anders
     * `geo:lat,lng?q=lat,lng(naam)` voor elke andere kaart-app.
     */
    fun create(context: Context, lat: Double, lng: Double, name: String): Intent {
        val coords = String.format(Locale.US, "%.6f,%.6f", lat, lng)
        val google = Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=$coords"))
            .setPackage(GOOGLE_MAPS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (google.resolveActivity(context.packageManager) != null) return google
        val label = Uri.encode(name)
        return Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coords?q=$coords($label)"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun start(context: Context, lat: Double, lng: Double, name: String) {
        val intent = create(context, lat, lng, name)
        runCatching { context.startActivity(intent) }
            .onFailure { context.startActivity(Intent.createChooser(intent, "Navigeer met").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
