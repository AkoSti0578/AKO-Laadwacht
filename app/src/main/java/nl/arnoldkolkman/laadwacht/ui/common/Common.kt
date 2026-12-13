package nl.arnoldkolkman.laadwacht.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import nl.arnoldkolkman.laadwacht.domain.Format
import nl.arnoldkolkman.laadwacht.model.AvailabilityStatus
import nl.arnoldkolkman.laadwacht.model.AvailabilitySummary
import nl.arnoldkolkman.laadwacht.ui.theme.StatusColors

@Composable
fun StatusDot(status: AvailabilityStatus, modifier: Modifier = Modifier) {
    Box(modifier.size(12.dp).background(StatusColors.of(status), CircleShape))
}

@Composable
fun AvailabilityChip(summary: AvailabilitySummary, modifier: Modifier = Modifier) {
    Text(
        text = Format.availability(summary),
        color = Color.White,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.labelLarge,
        modifier = modifier
            .background(StatusColors.of(summary.status), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
