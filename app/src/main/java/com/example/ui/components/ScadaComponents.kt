package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.TelemetryPoint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusSlate
import com.example.ui.theme.TelemetryValueStyle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

fun statusColor(stateOrSeverity: String): Color = when (stateOrSeverity.uppercase()) {
    "RUNNING", "LOW", "HEALTHY", "VERIFIED", "VERIFIED_RESOLVED", "COMPLETED" -> StatusGreen
    "WARNING", "MODERATE", "MEDIUM", "AWAITING_APPROVAL", "PENDING_APPROVAL", "INVESTIGATING" -> StatusAmber
    "CRITICAL", "HIGH", "URGENT", "ESCALATED", "ERROR" -> StatusRed
    "PREDICTED", "PREDICTED_RISK" -> StatusPurple
    else -> StatusSlate
}

fun statusIcon(stateOrSeverity: String): ImageVector = when (stateOrSeverity.uppercase()) {
    "RUNNING", "LOW", "HEALTHY", "VERIFIED", "VERIFIED_RESOLVED", "COMPLETED" -> Icons.Default.CheckCircle
    "WARNING", "MODERATE", "MEDIUM", "AWAITING_APPROVAL", "PENDING_APPROVAL" -> Icons.Default.Warning
    "CRITICAL", "HIGH", "URGENT", "ESCALATED", "ERROR" -> Icons.Default.Error
    "OFFLINE" -> Icons.Default.PauseCircle
    else -> Icons.Default.Info
}

@Composable
fun ScadaCard(
    modifier: Modifier = Modifier,
    borderColor: Color = IndustrialBorder,
    content: @Composable () -> Unit
) {
    Surface(
        color = IndustrialCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
    ) {
        content()
    }
}

@Composable
fun KpiTile(
    label: String,
    value: String,
    accent: Color,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = IndustrialCard,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.border(1.dp, IndustrialBorder, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(modifier = Modifier.size(8.dp).background(accent, CircleShape))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(text = value, style = TelemetryValueStyle, color = TextPrimary)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun StatusChip(
    label: String,
    color: Color = statusColor(label),
    icon: ImageVector = statusIcon(label)
) {
    Surface(
        color = color.copy(alpha = 0.15f),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ProvenanceBanner(
    isSimulated: Boolean,
    label: String
) {
    val bg = if (isSimulated) StatusAmber.copy(alpha = 0.12f) else ElectricCyan.copy(alpha = 0.12f)
    val fg = if (isSimulated) StatusAmber else ElectricCyan
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, fg.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Info, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg
            )
        }
    }
}

@Composable
fun TelemetryComparisonChart(
    points: List<TelemetryPoint>,
    valueSelector: (TelemetryPoint) -> Float,
    unitLabel: String,
    observedColor: Color = ElectricCyan,
    predictedColor: Color = StatusPurple,
    modifier: Modifier = Modifier
) {
    if (points.isEmpty()) return
    val minV = (points.minOf(valueSelector) * 0.85f)
    val maxV = (points.maxOf(valueSelector) * 1.12f).coerceAtLeast(minV + 1f)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Solid: Observed/Simulated • Dashed: Forecast ($unitLabel)",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = "${"%.1f".format(valueSelector(points.lastOrNull { !it.isPredicted } ?: points.last()))} $unitLabel",
                style = MaterialTheme.typography.labelMedium,
                color = observedColor
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .background(IndustrialGraphite, RoundedCornerShape(10.dp))
                .border(1.dp, IndustrialBorder, RoundedCornerShape(10.dp))
                .padding(10.dp)
        ) {
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width
            fun yFor(v: Float): Float {
                val norm = ((v - minV) / (maxV - minV)).coerceIn(0f, 1f)
                return size.height - norm * size.height
            }

            // Grid lines
            for (g in 0..3) {
                val gy = size.height * g / 3f
                drawLine(IndustrialBorder.copy(alpha = 0.45f), Offset(0f, gy), Offset(size.width, gy), 1f)
            }

            val observedPath = Path()
            val predictedPath = Path()
            var startedObs = false
            var startedPred = false
            var lastObsOffset: Offset? = null

            points.forEachIndexed { idx, pt ->
                val x = idx * stepX
                val y = yFor(valueSelector(pt))
                val pos = Offset(x, y)
                if (!pt.isPredicted) {
                    if (!startedObs) {
                        observedPath.moveTo(x, y)
                        startedObs = true
                    } else {
                        observedPath.lineTo(x, y)
                    }
                    lastObsOffset = pos
                    drawCircle(observedColor, radius = 4f, center = pos)
                } else {
                    if (!startedPred) {
                        if (lastObsOffset != null) {
                            predictedPath.moveTo(lastObsOffset!!.x, lastObsOffset!!.y)
                            predictedPath.lineTo(x, y)
                        } else {
                            predictedPath.moveTo(x, y)
                        }
                        startedPred = true
                    } else {
                        predictedPath.lineTo(x, y)
                    }
                    drawCircle(predictedColor, radius = 4f, center = pos)
                }
            }

            if (startedObs) {
                drawPath(observedPath, color = observedColor, style = Stroke(width = 3.2f))
            }
            if (startedPred) {
                drawPath(
                    predictedPath,
                    color = predictedColor,
                    style = Stroke(
                        width = 3.2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }
        }
    }
}

@Composable
fun LoadingStatePanel(message: String) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = ElectricCyan)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}

@Composable
fun ErrorStatePanel(message: String) {
    Surface(
        color = StatusRed.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, StatusRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Default.Error, contentDescription = null, tint = StatusRed)
            Text(text = message, style = MaterialTheme.typography.bodyMedium, color = StatusRed)
        }
    }
}
