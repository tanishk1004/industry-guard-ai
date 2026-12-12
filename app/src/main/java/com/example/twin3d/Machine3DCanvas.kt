package com.example.twin3d

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ComponentHealthOverlay
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IndustrialBorder
import com.example.ui.theme.IndustrialCard
import com.example.ui.theme.IndustrialGraphite
import com.example.ui.theme.IndustrialNavy
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusRed
import com.example.ui.theme.StatusSlate
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class TwinViewMode(val label: String) {
    NORMAL("Normal"),
    X_RAY("X-Ray"),
    EXPLODED("Exploded"),
    FAULT_HEATMAP("Fault Heatmap"),
    PROGRESSION("Progression"),
    BEFORE_AFTER("Pre/Post")
}

private data class ProjectedTri(
    val p1: Offset,
    val p2: Offset,
    val p3: Offset,
    val avgZ: Float,
    val fill: Color,
    val stroke: Color?,
    val componentId: String
)

private data class ProjectedMarker(
    val componentId: String,
    val label: String,
    val pos: Offset,
    val depth: Float,
    val overlay: ComponentHealthOverlay
)

@Composable
fun Machine3DCanvas(
    machineCode: String,
    selectedComponentId: String?,
    isolatedComponentId: String?,
    hiddenComponentIds: Set<String>,
    viewMode: TwinViewMode,
    explodeFraction: Float,
    wireframeMode: Boolean,
    cutawayMode: Boolean,
    showSensorPins: Boolean,
    componentOverlays: Map<String, ComponentHealthOverlay>,
    onComponentSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val meshes = remember(machineCode) { Machine3DMeshes.buildAssembly(machineCode) }
    var yawDeg by remember(machineCode) { mutableFloatStateOf(32f) }
    var pitchDeg by remember(machineCode) { mutableFloatStateOf(20f) }
    var zoom by remember(machineCode) { mutableFloatStateOf(1.0f) }
    var projectedCenters by remember { mutableStateOf<List<ProjectedMarker>>(emptyList()) }

    val pulseTransition = rememberInfiniteTransition(label = "faultPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseAlpha"
    )

    val effectiveExplode = if (viewMode == TwinViewMode.EXPLODED) explodeFraction.coerceAtLeast(0.75f) else explodeFraction
    val effectiveXRay = viewMode == TwinViewMode.X_RAY || viewMode == TwinViewMode.FAULT_HEATMAP || viewMode == TwinViewMode.PROGRESSION

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(IndustrialCard, IndustrialGraphite, IndustrialNavy)
                )
            )
            .border(1.dp, IndustrialBorder, RoundedCornerShape(16.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(machineCode) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        yawDeg = (yawDeg + dragAmount.x * 0.45f) % 360f
                        pitchDeg = (pitchDeg + dragAmount.y * 0.45f).coerceIn(-75f, 75f)
                    }
                }
                .pointerInput(machineCode, projectedCenters) {
                    detectTapGestures { tapOffset ->
                        val hit = projectedCenters
                            .filter { hypot(it.pos.x - tapOffset.x, it.pos.y - tapOffset.y) <= 78f }
                            .minByOrNull { hypot(it.pos.x - tapOffset.x, it.pos.y - tapOffset.y) }
                        if (hit != null) {
                            onComponentSelected(hit.componentId)
                        }
                    }
                }
        ) {
            // Subtle CAD reference grid
            val gridStep = 44f
            var gx = 0f
            while (gx <= size.width) {
                drawLine(IndustrialBorder.copy(alpha = 0.25f), Offset(gx, 0f), Offset(gx, size.height), 1f)
                gx += gridStep
            }
            var gy = 0f
            while (gy <= size.height) {
                drawLine(IndustrialBorder.copy(alpha = 0.25f), Offset(0f, gy), Offset(size.width, gy), 1f)
                gy += gridStep
            }

            val yaw = (yawDeg * PI / 180.0).toFloat()
            val pitch = (pitchDeg * PI / 180.0).toFloat()
            val cosY = cos(yaw); val sinY = sin(yaw)
            val cosP = cos(pitch); val sinP = sin(pitch)
            val scale = (minOf(size.width, size.height) * 0.24f) * zoom
            val cx = size.width / 2f
            val cy = size.height / 2f
            val lightDir = Vec3(0.45f, 0.78f, 0.65f).normalized()

            fun transform(p: Vec3): Vec3 {
                val x1 = p.x * cosY - p.z * sinY
                val z1 = p.x * sinY + p.z * cosY
                val y2 = p.y * cosP - z1 * sinP
                val z2 = p.y * sinP + z1 * cosP
                return Vec3(x1, y2, z2)
            }

            fun project(v: Vec3): Offset {
                val persp = 4.5f / (4.5f - v.z).coerceAtLeast(1.1f)
                return Offset(cx + v.x * scale * persp, cy - v.y * scale * persp)
            }

            val trisToDraw = mutableListOf<ProjectedTri>()
            val markers = mutableListOf<ProjectedMarker>()

            for (mesh in meshes) {
                if (mesh.componentId in hiddenComponentIds) continue
                if (isolatedComponentId != null && isolatedComponentId != mesh.componentId) continue

                val offsetVec = mesh.explodeVector * effectiveExplode
                val overlay = componentOverlays[mesh.componentId] ?: ComponentHealthOverlay.HEALTHY
                val isSelected = selectedComponentId == mesh.componentId

                val transformedCenter = transform(mesh.center + offsetVec)
                markers += ProjectedMarker(
                    componentId = mesh.componentId,
                    label = mesh.label,
                    pos = project(transformedCenter),
                    depth = transformedCenter.z,
                    overlay = overlay
                )

                val tintBase = when {
                    viewMode == TwinViewMode.FAULT_HEATMAP || viewMode == TwinViewMode.PROGRESSION || viewMode == TwinViewMode.BEFORE_AFTER -> {
                        when (overlay) {
                            ComponentHealthOverlay.CRITICAL -> StatusRed
                            ComponentHealthOverlay.WARNING -> StatusAmber
                            ComponentHealthOverlay.PREDICTED_RISK -> StatusPurple
                            ComponentHealthOverlay.UNKNOWN -> StatusSlate
                            ComponentHealthOverlay.HEALTHY -> if (isSelected) ElectricCyan else StatusGreen.copy(alpha = 0.65f)
                        }
                    }
                    isSelected -> ElectricCyan
                    else -> mesh.baseColor
                }

                val isFaulted = overlay == ComponentHealthOverlay.CRITICAL || overlay == ComponentHealthOverlay.WARNING || overlay == ComponentHealthOverlay.PREDICTED_RISK
                val shellAlpha = when {
                    wireframeMode -> 0.08f
                    mesh.isOuterShell && effectiveXRay && !isFaulted && !isSelected -> 0.16f
                    mesh.isOuterShell && cutawayMode -> 0.35f
                    else -> 0.94f
                }

                for (tri in mesh.triangles) {
                    val wa = tri.a + offsetVec
                    val wb = tri.b + offsetVec
                    val wc = tri.c + offsetVec
                    if (cutawayMode && mesh.isOuterShell && ((wa.z + wb.z + wc.z) / 3f) > 0.15f) {
                        continue
                    }
                    val ta = transform(wa)
                    val tb = transform(wb)
                    val tc = transform(wc)
                    val normal = (tb - ta).cross(tc - ta).normalized()
                    // Back-face cull opaque faces only
                    if (shellAlpha > 0.5f && normal.z < -0.15f) continue

                    val diff = kotlin.math.abs(normal.dot(lightDir)).coerceIn(0.25f, 1.0f)
                    val boost = if (isFaulted) (0.72f + 0.28f * pulse) else diff
                    val shaded = Color(
                        red = (tintBase.red * (0.35f + 0.65f * boost)).coerceIn(0f, 1f),
                        green = (tintBase.green * (0.35f + 0.65f * boost)).coerceIn(0f, 1f),
                        blue = (tintBase.blue * (0.35f + 0.65f * boost)).coerceIn(0f, 1f),
                        alpha = shellAlpha
                    )

                    val strokeCol = when {
                        wireframeMode -> ElectricCyan.copy(alpha = 0.72f)
                        isSelected -> ElectricCyan.copy(alpha = 0.85f)
                        isFaulted && (viewMode != TwinViewMode.NORMAL) -> tintBase.copy(alpha = 0.9f)
                        mesh.isOuterShell && effectiveXRay -> ElectricCyan.copy(alpha = 0.28f)
                        else -> Color.Black.copy(alpha = 0.20f)
                    }

                    trisToDraw += ProjectedTri(
                        p1 = project(ta),
                        p2 = project(tb),
                        p3 = project(tc),
                        avgZ = (ta.z + tb.z + tc.z) / 3f,
                        fill = shaded,
                        stroke = strokeCol,
                        componentId = mesh.componentId
                    )
                }
            }

            projectedCenters = markers.sortedByDescending { it.depth }
            trisToDraw.sortBy { it.avgZ }

            val path = Path()
            for (tri in trisToDraw) {
                path.reset()
                path.moveTo(tri.p1.x, tri.p1.y)
                path.lineTo(tri.p2.x, tri.p2.y)
                path.lineTo(tri.p3.x, tri.p3.y)
                path.close()
                drawPath(path, color = tri.fill)
                if (tri.stroke != null) {
                    drawPath(path, color = tri.stroke, style = Stroke(width = if (wireframeMode) 1.6f else 1.0f))
                }
            }

            // Sensor / Fault Markers
            if (showSensorPins) {
                for (mk in markers) {
                    val isSelected = mk.componentId == selectedComponentId
                    val pinColor = when (mk.overlay) {
                        ComponentHealthOverlay.CRITICAL -> StatusRed
                        ComponentHealthOverlay.WARNING -> StatusAmber
                        ComponentHealthOverlay.PREDICTED_RISK -> StatusPurple
                        ComponentHealthOverlay.UNKNOWN -> StatusSlate
                        ComponentHealthOverlay.HEALTHY -> if (isSelected) ElectricCyan else StatusGreen
                    }
                    val radius = if (isSelected || mk.overlay != ComponentHealthOverlay.HEALTHY) 9f else 5.5f
                    if (mk.overlay == ComponentHealthOverlay.CRITICAL || mk.overlay == ComponentHealthOverlay.PREDICTED_RISK) {
                        drawCircle(pinColor.copy(alpha = 0.28f * pulse), radius = radius * 2.2f, center = mk.pos)
                    }
                    drawCircle(pinColor, radius = radius, center = mk.pos)
                    drawCircle(IndustrialNavy, radius = radius * 0.4f, center = mk.pos)
                }
            }
        }

        // Top-left provenance & mode badge
        Surface(
            color = IndustrialNavy.copy(alpha = 0.88f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .border(1.dp, IndustrialBorder, RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = "$machineCode • ${viewMode.label.uppercase()} VIEW",
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Procedural Multi-Mesh Twin • Drag to rotate • Tap part to inspect",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        // Top-right camera controls
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            FilledTonalIconButton(
                onClick = { zoom = (zoom + 0.18f).coerceAtMost(2.0f) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in 3D view", tint = TextPrimary)
            }
            FilledTonalIconButton(
                onClick = { zoom = (zoom - 0.18f).coerceAtLeast(0.6f) },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out 3D view", tint = TextPrimary)
            }
            FilledTonalIconButton(
                onClick = {
                    yawDeg = 32f
                    pitchDeg = 20f
                    zoom = 1.0f
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset 3D camera", tint = ElectricCyan)
            }
        }

        // Bottom-left color + label legend (accessible, never relies on color alone)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
                .background(IndustrialNavy.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            LegendDot("Healthy", StatusGreen)
            LegendDot("Warn", StatusAmber)
            LegendDot("Crit", StatusRed)
            LegendDot("Predicted", StatusPurple)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(color, RoundedCornerShape(4.dp))
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
