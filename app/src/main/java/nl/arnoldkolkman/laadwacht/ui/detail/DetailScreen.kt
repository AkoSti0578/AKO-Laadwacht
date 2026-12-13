package nl.arnoldkolkman.laadwacht.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import nl.arnoldkolkman.laadwacht.ui.favorites.FavoriteDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.arnoldkolkman.laadwacht.domain.AvailabilityAggregator
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.domain.Geo
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.ConnectorGroup
import nl.arnoldkolkman.laadwacht.notify.NavigationIntents
import nl.arnoldkolkman.laadwacht.ui.common.AvailabilityChip
import nl.arnoldkolkman.laadwacht.ui.common.StatusDot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    onBack: () -> Unit,
    vm: DetailViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val favorite by vm.favorite.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<Int?>(null) } // straal waarmee de dialoog opent
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val loc = state.location
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(loc?.address ?: "Laadlocatie", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") } },
                actions = {
                    if (state.loading) CircularProgressIndicator(Modifier.padding(12.dp).width(24.dp))
                    else IconButton(onClick = vm::refresh) { Icon(Icons.Default.Refresh, "Vernieuwen") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (loc == null) {
                if (!state.loading) Text("Geen gegevens beschikbaar.")
                return@Column
            }
            val filtered = AvailabilityAggregator.summarize(loc, state.filter)
            val all = AvailabilityAggregator.summarize(loc, null)
            val distance = state.myLocation?.let { Geo.distanceMeters(it.latitude, it.longitude, loc.latitude, loc.longitude) }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(loc.address, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(loc.operatorName ?: "Onbekende exploitant", style = MaterialTheme.typography.bodyLarge)
                    if (loc.ownerName != null && loc.ownerName != loc.operatorName) {
                        Text("Eigenaar: ${loc.ownerName}", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvailabilityChip(all)
                        Spacer(Modifier.width(8.dp))
                        Text("totaal · max. ${Format.power(all.maxPowerKw)}")
                    }
                    if (filtered.total != all.total || filtered.available != all.available) {
                        Text(
                            "Binnen je filter: ${Format.availability(filtered)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        "Bijgewerkt ${Format.relative(loc.lastUpdated)} (${Format.dateTime(loc.lastUpdated)})" +
                            (distance?.let { " · ${Format.distance(it)} van je af" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { NavigationIntents.start(context, loc.latitude, loc.longitude, loc.address) }) {
                    Icon(Icons.Default.Navigation, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Navigeer")
                }
                val fav = favorite
                if (fav == null) {
                    OutlinedButton(onClick = { scope.launch { dialog = vm.defaultRadius() } }) {
                        Icon(Icons.Default.StarBorder, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Favoriet")
                    }
                } else {
                    OutlinedButton(onClick = { dialog = fav.radiusMeters }) {
                        Icon(Icons.Default.Star, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Favoriet · ${Format.radius(fav.radiusMeters)}")
                    }
                }
            }

            dialog?.let { radius ->
                FavoriteDialog(
                    title = if (favorite == null) "Als favoriet opslaan" else "Favoriet bewerken",
                    initialName = favorite?.name ?: loc.address,
                    initialRadius = radius,
                    onConfirm = { name, r -> vm.saveFavorite(name, r); dialog = null },
                    onDismiss = { dialog = null },
                    onRemove = favorite?.let { { vm.removeFavorite(); dialog = null } },
                )
            }

            Text("Laadpunten", style = MaterialTheme.typography.titleMedium)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    loc.groups.forEachIndexed { i, g ->
                        if (i > 0) HorizontalDivider()
                        GroupRow(g)
                    }
                }
            }
            Text(
                if (loc.sourceId == "google") {
                    "Bron: Google Places (staat niet in DOT-NL). " +
                        if (all.availabilityKnown) "Beschikbaarheid per connectortype zoals de exploitant die aan Google levert."
                        else "Deze exploitant levert geen live beschikbaarheid aan Google; alleen het aantal punten is bekend."
                } else {
                    "DOT-NL geeft de status per groep connectoren (vrij/totaal), niet per laadpaal. " +
                        "Bezet, gereserveerd en storing zijn daardoor niet te onderscheiden."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "ID ${loc.id} · ${"%.5f".format(loc.latitude)}, ${"%.5f".format(loc.longitude)} · bron ${loc.sourceId}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GroupRow(g: ConnectorGroup) {
    val status = when {
        g.total <= 0 || !g.availabilityKnown -> AvailabilityStatus.UNKNOWN
        g.available > 0 -> AvailabilityStatus.AVAILABLE
        else -> AvailabilityStatus.OCCUPIED
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        StatusDot(status)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("${g.connectorType.label} · ${Format.power(g.powerMaxKw)}", style = MaterialTheme.typography.titleSmall)
            Text(
                listOfNotNull(
                    g.powerType.label,
                    when (g.format) { "CABLE" -> "vaste kabel"; "SOCKET" -> "contactdoos"; else -> g.format },
                    g.rawConnectorType,
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(if (g.availabilityKnown) "${g.available} / ${g.total} vrij" else "? / ${g.total}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}
