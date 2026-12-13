package nl.arnoldkolkman.laadwacht.ui.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import nl.arnoldkolkman.laadwacht.ui.theme.StatusColors

/**
 * Onboarding en later "Permissies & accu": stap voor stap fijne locatie, dan apart
 * achtergrondlocatie, dan notificaties en tot slot de uitzondering op accu-optimalisatie.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    isOnboarding: Boolean,
    onDone: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var perms by remember { mutableStateOf(PermissionState.read(context)) }
    var backgroundAsked by remember { mutableStateOf(false) }
    val refresh = { perms = PermissionState.read(context) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) refresh() }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }

    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    val backgroundLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        backgroundAsked = true; refresh()
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isOnboarding) "Welkom bij AKO Laadwacht" else "Permissies & accu") },
                navigationIcon = {
                    if (!isOnboarding) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isOnboarding) {
                Text(
                    "Laadwacht laat de beschikbaarheid van laadpalen zien en waarschuwt je als je een favoriete " +
                        "laadlocatie nadert. Daarvoor zijn een paar toestemmingen nodig.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            Step(
                number = 1,
                title = "Locatie",
                done = perms.fineLocation,
                text = "Voor laadpalen rond je huidige positie en de afstand ernaartoe. Kies ‘Nauwkeurig’.",
            ) {
                Button(onClick = {
                    fineLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                }) { Text("Toestaan") }
            }

            Step(
                number = 2,
                title = "Locatie op de achtergrond",
                done = perms.backgroundLocation,
                enabled = perms.fineLocation,
                text = "Geofences werken alleen als de app je locatie ook mag gebruiken als hij niet open is. " +
                    "Kies in het volgende scherm ‘Altijd toestaan’. De app volgt je niet continu: Android meldt alleen " +
                    "wanneer je de straal rond een favoriet binnenrijdt.",
            ) {
                Column {
                    Button(onClick = { backgroundLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }) {
                        Text(if (Build.VERSION.SDK_INT >= 30) "Naar ‘Altijd toestaan’" else "Altijd toestaan")
                    }
                    if (backgroundAsked && !perms.backgroundLocation) {
                        TextButton(onClick = { context.startActivity(SystemIntents.appDetails(context)) }) {
                            Text("Lukt het niet? Open app-instellingen › Rechten › Locatie")
                        }
                    }
                }
            }

            Step(
                number = 3,
                title = "Meldingen",
                done = perms.notifications,
                text = "Voor de melding met het aantal vrije plekken en de knop ‘Navigeer’.",
            ) {
                Button(onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !perms.notifications) {
                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        context.startActivity(SystemIntents.notificationSettings(context))
                    }
                }) { Text("Toestaan") }
            }

            Step(
                number = 4,
                title = "Accu-optimalisatie uitzetten",
                done = perms.batteryUnrestricted,
                text = "Android en vooral sommige fabrikanten (Samsung, Xiaomi, OnePlus, Huawei) stellen werk op de " +
                    "achtergrond agressief uit. Dan komt een melding pas na minuten, of helemaal niet. Met deze uitzondering " +
                    "kan de app direct de status ophalen zodra je een geofence binnenrijdt. Het extra verbruik is " +
                    "verwaarloosbaar, want de app doet alleen iets bij een geofence-event.\n\n" +
                    "Samsung: zet de app daarnaast bij Instellingen › Batterij › Achtergrondgebruik op ‘Nooit in slaapstand’. " +
                    "Meer tips per merk: dontkillmyapp.com.",
            ) {
                Row {
                    Button(onClick = { SystemIntents.requestIgnoreBatteryOptimizations(context) }) { Text("Uitzondering aanvragen") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { context.startActivity(SystemIntents.appDetails(context)) }) { Text("App-info") }
                }
            }

            if (isOnboarding) {
                Button(onClick = onDone, Modifier.fillMaxWidth()) {
                    Text(if (perms.allGranted) "Klaar" else "Doorgaan (kan later via Instellingen)")
                }
            } else {
                Text(
                    if (perms.allGranted) "Alles staat goed." else "Nog niet alles is ingesteld; meldingen kunnen dan uitblijven.",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun Step(
    number: Int,
    title: String,
    done: Boolean,
    text: String,
    enabled: Boolean = true,
    action: @Composable () -> Unit,
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = if (done) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (done) "Gereed" else "Open",
                    tint = if (done) StatusColors.Available else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("$number. $title", style = MaterialTheme.typography.titleMedium)
            }
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (!done && enabled) action()
            if (!enabled) Text("Eerst stap 1.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
