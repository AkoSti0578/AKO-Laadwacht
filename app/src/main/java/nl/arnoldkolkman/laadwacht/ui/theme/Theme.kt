package nl.arnoldkolkman.laadwacht.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus

object StatusColors {
    val Available = Color(0xFF2E9E4F)
    val Occupied = Color(0xFFEF8A17)
    val Unknown = Color(0xFF9E9E9E)

    fun of(status: AvailabilityStatus) = when (status) {
        AvailabilityStatus.AVAILABLE -> Available
        AvailabilityStatus.OCCUPIED -> Occupied
        AvailabilityStatus.UNKNOWN -> Unknown
    }
}

private val Green = Color(0xFF1B8A3A)
private val GreenLight = Color(0xFF7BDA8E)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC8F2CF),
    onPrimaryContainer = Color(0xFF002109),
    secondary = Color(0xFF51634F),
    tertiary = Color(0xFF39656B),
)

private val DarkColors = darkColorScheme(
    primary = GreenLight,
    onPrimary = Color(0xFF003914),
    primaryContainer = Color(0xFF005321),
    onPrimaryContainer = Color(0xFFC8F2CF),
)

@Composable
fun LaadwachtTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

@Suppress("unused")
private val isAtLeastS = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
