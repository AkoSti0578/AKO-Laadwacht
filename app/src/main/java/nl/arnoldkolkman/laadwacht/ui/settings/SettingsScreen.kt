package nl.arnoldkolkman.laadwacht.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.arnoldkolkman.laadwacht.data.source.DataSourceType
import nl.arnoldkolkman.laadwacht.domain.Format
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenPermissions: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val s = vm.settings.collectAsStateWithLifecycle().value
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Instellingen") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") } },
            )
        },
    ) { padding ->
        if (s == null) return@Scaffold
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Section("Meldingen")
            SwitchRow("Ook melden als alles bezet is", s.notifyWhenFull, vm::setNotifyWhenFull)
            Text("Max. één melding per locatie per ${s.cooldownMinutes} min", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = s.cooldownMinutes.toFloat(),
                onValueChange = { vm.setCooldown((it / 5).roundToInt() * 5) },
                valueRange = 5f..180f,
            )
            SwitchRow("Stille periode", s.quietEnabled, vm::setQuietEnabled)
            if (s.quietEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TimeButton("Van", s.quietStartMinute, vm::setQuietStart)
                    TimeButton("Tot", s.quietEndMinute, vm::setQuietEnd)
                }
            }
            SwitchRow("Herhaalcheck zolang ik in de buurt ben", s.recheckEnabled, vm::setRecheckEnabled)
            if (s.recheckEnabled) {
                Text(
                    "Elke ${s.recheckMinutes} min opnieuw kijken; melding als het van vrij naar bezet gaat (of weer vrij wordt)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = s.recheckMinutes.toFloat(),
                    onValueChange = { vm.setRecheckMinutes(it.roundToInt()) },
                    valueRange = 2f..30f,
                )
            }

            Section("Favorieten")
            Text("Standaard naderingsstraal: ${Format.radius(s.defaultRadiusMeters)}", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = s.defaultRadiusMeters / 500f,
                onValueChange = { vm.setDefaultRadius((it.roundToInt() * 500).coerceIn(500, 10_000)) },
                valueRange = 1f..20f,
                steps = 18,
            )

            Section("Databron")
            DataSourceType.entries.forEach { type ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = s.dataSourceId == type.id, onClick = { vm.setDataSource(type.id) }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s.dataSourceId == type.id, onClick = { vm.setDataSource(type.id) })
                    Text(type.label)
                }
            }
            if (DataSourceType.fromId(s.dataSourceId).usesGoogle) {
                var gkey by remember(s.googleApiKey) { mutableStateOf(s.googleApiKey) }
                OutlinedTextField(
                    gkey, { gkey = it }, label = { Text("Google API-key (Places API (New))") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { vm.setGoogleApiKey(gkey) }, Modifier.padding(top = 8.dp)) { Text("Opslaan") }
                Text(
                    if (s.googleApiKey.isBlank()) "Zonder key gebruikt de app alleen DOT-NL."
                    else "Key ingesteld. Google-calls kosten geld boven het gratis tegoed; stel een quotum in (zie README).",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (s.dataSourceId == DataSourceType.PROXY.id) {
                var url by remember(s.proxyUrl) { mutableStateOf(s.proxyUrl) }
                var key by remember(s.apiKey) { mutableStateOf(s.apiKey) }
                OutlinedTextField(url, { url = it }, label = { Text("Proxy-basis-URL (https://…/)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    key, { key = it }, label = { Text("API-key (optioneel, header X-Api-Key)") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { vm.setProxy(url, key) }, Modifier.padding(top = 8.dp)) { Text("Opslaan") }
                Text(
                    "De proxy moet hetzelfde pad en GeoJSON-formaat als DOT-NL serveren. Zie README.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Section("Betrouwbaarheid")
            LinkRow("Permissies & accu-optimalisatie", onOpenPermissions)
            LinkRow("Statuspagina (geofences, laatste events)", onOpenStatus)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(16.dp))
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeButton(label: String, minuteOfDay: Int, onChange: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("$label %02d:%02d".format(minuteOfDay / 60, minuteOfDay % 60)) }
    if (open) {
        val state = rememberTimePickerState(minuteOfDay / 60, minuteOfDay % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = { TimeInput(state) },
            confirmButton = { TextButton(onClick = { onChange(state.hour * 60 + state.minute); open = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Annuleren") } },
        )
    }
}
