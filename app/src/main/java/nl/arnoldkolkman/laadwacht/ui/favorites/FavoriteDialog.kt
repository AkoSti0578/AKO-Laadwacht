package nl.arnoldkolkman.laadwacht.ui.favorites

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.arnoldkolkman.laadwacht.domain.Format
import kotlin.math.roundToInt

/** Naam en naderingsstraal (0,5–10 km, stappen van 0,5 km). */
@Composable
fun FavoriteDialog(
    title: String,
    initialName: String,
    initialRadius: Int,
    onConfirm: (name: String, radiusMeters: Int) -> Unit,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var name by remember { mutableStateOf(initialName) }
    var steps by remember { mutableFloatStateOf(initialRadius / 500f) }
    val radius = (steps.roundToInt() * 500).coerceIn(500, 10_000)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Eigen naam") }, singleLine = true)
                Spacer(Modifier.height(16.dp))
                Text("Melden binnen ${Format.radius(radius)}")
                Slider(value = steps, onValueChange = { steps = it }, valueRange = 1f..20f, steps = 18)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim(), radius) }) { Text("Opslaan") } },
        dismissButton = {
            Row {
                onRemove?.let { TextButton(onClick = it) { Text("Verwijderen") } }
                TextButton(onClick = onDismiss) { Text("Annuleren") }
            }
        },
    )
}
