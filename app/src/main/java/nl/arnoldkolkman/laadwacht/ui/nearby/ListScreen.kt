package nl.arnoldkolkman.laadwacht.ui.nearby

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.domain.LocationItem
import nl.arnoldkolkman.laadwacht.ui.common.AvailabilityChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    state: NearbyUiState,
    onRefresh: () -> Unit,
    onOpen: (LocationItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(isRefreshing = state.loading, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                val origin = if (state.myLocation != null) "jouw locatie" else "kaartmidden"
                Text(
                    text = buildString {
                        append("${state.items.size} locaties · gesorteerd op afstand tot $origin")
                        state.fetchedAt?.let { append(" · opgehaald ${Format.relative(it)}") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                if (!state.hasLocationPermission) {
                    Text(
                        "Geen locatietoestemming: lijst rond Vaassen. Geef toestemming via Instellingen › Permissies.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            items(state.items, key = { it.location.id }) { item -> LocationRow(item, onClick = { onOpen(item) }) }
        }
    }
}

@Composable
fun LocationRow(item: LocationItem, onClick: () -> Unit) {
    val loc = item.location
    val s = item.summary
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    loc.address,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(Format.distance(item.distanceMeters), style = MaterialTheme.typography.labelLarge)
            }
            Text(loc.operatorName ?: "Onbekende exploitant", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvailabilityChip(s)
                Spacer(Modifier.width(8.dp))
                Text(
                    "${Format.power(s.maxPowerKw)} · ${s.connectorTypes.joinToString { it.label }}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                "Bijgewerkt ${Format.relative(loc.lastUpdated)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
