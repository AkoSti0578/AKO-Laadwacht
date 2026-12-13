package nl.arnoldkolkman.laadwacht.ui.nearby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.arnoldkolkman.laadwacht.domain.LocationFilter
import nl.arnoldkolkman.laadwacht.model.ConnectorType

private val POWER_STEPS = listOf(0.0, 11.0, 22.0, 50.0, 100.0, 150.0)

fun LocationFilter.isDefault() = this == LocationFilter()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(filter: LocationFilter, onChange: (LocationFilter) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Filters", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
            Text("Connectortype", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectorType.entries.forEach { type ->
                    val selected = type in filter.connectorTypes
                    FilterChip(
                        selected = selected,
                        onClick = {
                            val types = if (selected) filter.connectorTypes - type else filter.connectorTypes + type
                            onChange(filter.copy(connectorTypes = types))
                        },
                        label = { Text(type.label) },
                    )
                }
            }
            if (filter.connectorTypes.isEmpty()) {
                Text("Niets geselecteerd = alle typen", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(12.dp))
            Text("Minimaal vermogen", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                POWER_STEPS.forEach { kw ->
                    FilterChip(
                        selected = filter.minPowerKw == kw,
                        onClick = { onChange(filter.copy(minPowerKw = kw)) },
                        label = { Text(if (kw == 0.0) "Alle" else "≥ ${kw.toInt()} kW") },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Alleen beschikbaar", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                Switch(checked = filter.onlyAvailable, onCheckedChange = { onChange(filter.copy(onlyAvailable = it)) })
            }
            TextButton(onClick = { onChange(LocationFilter()) }) { Text("Standaard herstellen (Type 2 + CCS)") }
        }
    }
}
