package nl.arnoldkolkman.laadwacht.ui.favorites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.arnoldkolkman.laadwacht.data.db.FavoriteEntity
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.ui.common.AvailabilityChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    onOpen: (FavoriteEntity) -> Unit,
    modifier: Modifier = Modifier,
    vm: FavoritesViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<FavoriteEntity?>(null) }
    var deleting by remember { mutableStateOf<FavoriteEntity?>(null) }

    PullToRefreshBox(isRefreshing = state.loading, onRefresh = vm::refresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
            if (state.rows.isEmpty()) {
                item {
                    Text(
                        "Nog geen favorieten. Open een laadlocatie en tik op ‘Favoriet’. " +
                            "Je krijgt dan een melding zodra je binnen de ingestelde straal komt.",
                        Modifier.padding(8.dp),
                    )
                }
            }
            items(state.rows, key = { it.favorite.locationId }) { row ->
                val f = row.favorite
                Card(Modifier.fillMaxWidth().clickable { onOpen(f) }) {
                    Column(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 4.dp, end = 4.dp)) {
                        Text(f.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${f.address} · ${f.operatorName ?: "?"}", style = MaterialTheme.typography.bodyMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            row.summary?.let { AvailabilityChip(it) } ?: Text("status laden…", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.width(8.dp))
                            Text("melding binnen ${Format.radius(f.radiusMeters)}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                            IconButton(onClick = { vm.testNotification(f) }) { Icon(Icons.Default.NotificationsActive, "Testmelding") }
                            IconButton(onClick = { editing = f }) { Icon(Icons.Default.Edit, "Bewerken") }
                            IconButton(onClick = { deleting = f }) { Icon(Icons.Default.Delete, "Verwijderen") }
                        }
                    }
                }
            }
        }
    }

    editing?.let { f ->
        FavoriteDialog(
            title = "Favoriet bewerken",
            initialName = f.name,
            initialRadius = f.radiusMeters,
            onConfirm = { name, radius -> vm.update(f, name, radius); editing = null },
            onDismiss = { editing = null },
        )
    }
    deleting?.let { f ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Favoriet verwijderen?") },
            text = { Text("${f.name} wordt verwijderd en de bijbehorende geofence stopt.") },
            confirmButton = { TextButton(onClick = { vm.remove(f); deleting = null }) { Text("Verwijderen") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Annuleren") } },
        )
    }
}
