package nl.arnoldkolkman.laadwacht.ui.status

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.arnoldkolkman.laadwacht.BuildConfig
import nl.arnoldkolkman.laadwacht.data.source.google.AppSignature
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import nl.arnoldkolkman.laadwacht.data.diagnostics.DiagEntry
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.ui.onboarding.PermissionState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(onBack: () -> Unit, onOpenPermissions: () -> Unit, vm: StatusViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var perms by remember { mutableStateOf(PermissionState.read(context)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) perms = PermissionState.read(context) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val d = state.diagnostics

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Status") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Block("Permissies") {
                Check("Locatie (nauwkeurig)", perms.fineLocation)
                Check("Locatie ‘Altijd toestaan’", perms.backgroundLocation)
                Check("Meldingen", perms.notifications)
                Check("Uitgezonderd van accu-optimalisatie", perms.batteryUnrestricted)
                if (!perms.allGranted) OutlinedButton(onClick = onOpenPermissions) { Text("Oplossen") }
            }

            Block("Geofences") {
                Text("Actief: ${d.registeredGeofences} van ${state.favorites.size} favoriet(en) (max. 100)", fontWeight = FontWeight.SemiBold)
                Entry("Laatste registratie", d.lastRegistration)
                state.favorites.forEach { f ->
                    Text("• ${f.name}: ${Format.radius(f.radiusMeters)}", style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = vm::reRegister) { Text("Opnieuw registreren") }
            }

            Block("Events") {
                Entry("Laatste geofence-event", d.lastGeofenceEvent)
                Entry("Laatste melding", d.lastNotification)
            }

            Block("Databron") {
                Text(state.dataSource)
                Entry("Laatste API-call", d.lastApiCall)
                if (d.lastSecondaryApiCall != null) Entry("Laatste Google-call", d.lastSecondaryApiCall)
                OutlinedButton(onClick = vm::testApi) { Text("Test API-call") }
            }

            Block("App-handtekening (voor Google API-key)") {
                val sha1 = remember { AppSignature.sha1(context) ?: "onbekend" }
                val clipboard = LocalClipboardManager.current
                Text("Package: ${context.packageName}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                Text("SHA-1: ${sha1.chunked(2).joinToString(":")}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(sha1.chunked(2).joinToString(":"))) }) {
                    Text("Kopieer SHA-1")
                }
                Text(
                    "Vul deze in bij Google Cloud › Credentials › je key › Android apps.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Text(
                "AKO Laadwacht ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${android.os.Build.VERSION.RELEASE}",
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun Block(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun Check(label: String, ok: Boolean) {
    Row { Text(if (ok) "✅  " else "❌  "); Text(label) }
}

@Composable
private fun Entry(label: String, entry: DiagEntry?) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (entry == null) Text("nog niets", style = MaterialTheme.typography.bodySmall)
        else {
            Text("${Format.dateTime(entry.at)} (${Format.relative(entry.at)})", style = MaterialTheme.typography.bodySmall)
            Text(entry.text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
    }
}
