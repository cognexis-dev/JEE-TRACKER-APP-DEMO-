package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LavenderAccent
import com.example.ui.theme.PhysicsBlue
import com.example.ui.theme.SuccessEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class ChartSlice(
    val label: String,
    val value: Float,
    val color: Color
)

data class ChartBarPoint(
    val label: String,
    val value: Float,
    val hint: String = ""
)

data class LineChartPoint(
    val label: String,
    val value: Float,
    val secondaryValue: Float? = null,
    val detail: String = ""
)

@Composable
fun AnimatedCircularRing(
    progress: Float,
    centerLabel: String,
    subtitle: String,
    color: Color = IndigoPrimary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    size: Dp = 128.dp,
    strokeWidth: Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    var launched by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { launched = true }
    val animated by animateFloatAsState(
        targetValue = if (launched) progress.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 180f),
        label = "ring_progress"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = strokeWidth.toPx()
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(color, LavenderAccent, color)),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonutChartCard(
    title: String,
    slices: List<ChartSlice>,
    centerValue: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.001f)
    var selectedIndex by remember { mutableIntStateOf(-1) }
    var animStarted by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { animStarted = true }
    val sweepScale by animateFloatAsState(
        targetValue = if (animStarted) 1f else 0f,
        animationSpec = tween(700),
        label = "donut_sweep"
    )

    PastelSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(14.dp))
        if (slices.all { it.value <= 0f }) {
            Text(
                text = "No data logged yet for this breakdown.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(modifier = Modifier.size(136.dp), contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val strokePx = 22.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                        var startAngle = -90f
                        slices.forEachIndexed { idx, slice ->
                            val sweep = (slice.value / total) * 360f * sweepScale
                            if (sweep > 0.5f) {
                                val activeStroke = if (selectedIndex == idx) strokePx + 6.dp.toPx() else strokePx
                                drawArc(
                                    color = slice.color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = activeStroke, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val activeSlice = slices.getOrNull(selectedIndex)
                        Text(
                            text = activeSlice?.let { "${((it.value / total) * 100f).toInt()}%" } ?: centerValue,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = activeSlice?.label ?: centerSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    slices.forEachIndexed { idx, slice ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedIndex = if (selectedIndex == idx) -1 else idx }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(slice.color)
                            )
                            Text(
                                text = "${slice.label}: ${String.format("%.1f", slice.value)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BarTrendChartCard(
    title: String,
    points: List<ChartBarPoint>,
    barColor: Color = IndigoPrimary,
    valueFormatter: (Float) -> String = { String.format("%.1f", it) },
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var animStarted by remember { mutableStateOf(false) }
    LaunchedEffect(points) { animStarted = true }
    val heightFactor by animateFloatAsState(
        targetValue = if (animStarted) 1f else 0f,
        animationSpec = tween(650),
        label = "bar_height"
    )
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    PastelSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            val sel = points.getOrNull(selectedIdx)
            if (sel != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${sel.label}: ${valueFormatter(sel.value)} ${sel.hint}".trim(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        if (points.isEmpty()) {
            Text(
                text = "Add records to visualize this trend.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val maxVal = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val step = size.width / points.size.toFloat().coerceAtLeast(1f)
                            val tapped = (offset.x / step).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = if (selectedIdx == tapped) -1 else tapped
                        }
                    }
            ) {
                val count = points.size
                val slotW = size.width / count.toFloat()
                val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 34.dp.toPx())
                val chartH = size.height - 16.dp.toPx()

                for (i in 0..3) {
                    val y = chartH * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                points.forEachIndexed { idx, pt ->
                    val ratio = (pt.value / maxVal).coerceIn(0f, 1f) * heightFactor
                    val barH = (chartH * ratio).coerceAtLeast(if (pt.value > 0f) 4.dp.toPx() else 0f)
                    val left = idx * slotW + (slotW - barW) / 2f
                    val top = chartH - barH
                    val active = idx == selectedIdx
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            if (active) listOf(LavenderAccent, IndigoPrimary)
                            else listOf(barColor, barColor.copy(alpha = 0.65f))
                        ),
                        topLeft = Offset(left, top),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val step = (points.size / 6).coerceAtLeast(1)
                points.forEachIndexed { idx, pt ->
                    if (idx % step == 0 || idx == points.lastIndex) {
                        Text(
                            text = pt.label.take(6),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LineImprovementChartCard(
    title: String,
    points: List<LineChartPoint>,
    primaryLabel: String,
    secondaryLabel: String? = null,
    primaryColor: Color = IndigoPrimary,
    secondaryColor: Color = SuccessEmerald,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember { mutableIntStateOf(-1) }
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    PastelSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            val sel = points.getOrNull(selectedIdx)
            if (sel != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${sel.label}: ${String.format("%.1f", sel.value)}% ${sel.detail}".trim(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot(primaryLabel, primaryColor)
            if (secondaryLabel != null) LegendDot(secondaryLabel, secondaryColor)
        }
        Spacer(Modifier.height(12.dp))
        if (points.isEmpty()) {
            Text(
                text = "Complete tests to track improvement over time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val maxVal = (points.maxOfOrNull { maxOf(it.value, it.secondaryValue ?: 0f) } ?: 100f)
                .coerceAtLeast(10f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val step = size.width / points.size.toFloat().coerceAtLeast(1f)
                            val idx = (offset.x / step).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = if (selectedIdx == idx) -1 else idx
                        }
                    }
            ) {
                val pad = 12.dp.toPx()
                val usableW = (size.width - pad * 2).coerceAtLeast(1f)
                val usableH = (size.height - pad * 2).coerceAtLeast(1f)
                for (i in 0..4) {
                    val y = pad + usableH * (i / 4f)
                    drawLine(gridColor, Offset(pad, y), Offset(size.width - pad, y), strokeWidth = 1.dp.toPx())
                }

                fun xFor(i: Int): Float =
                    if (points.size == 1) pad + usableW / 2f else pad + (usableW * i / (points.size - 1).toFloat())

                fun yFor(v: Float): Float =
                    pad + usableH * (1f - (v / maxVal).coerceIn(0f, 1f))

                val pathPrimary = Path()
                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.value)
                    if (idx == 0) pathPrimary.moveTo(x, y) else pathPrimary.lineTo(x, y)
                }
                drawPath(
                    path = pathPrimary,
                    color = primaryColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                if (secondaryLabel != null && points.any { it.secondaryValue != null }) {
                    val pathSec = Path()
                    var started = false
                    points.forEachIndexed { idx, pt ->
                        val sv = pt.secondaryValue ?: return@forEachIndexed
                        val x = xFor(idx)
                        val y = yFor(sv)
                        if (!started) {
                            pathSec.moveTo(x, y); started = true
                        } else pathSec.lineTo(x, y)
                    }
                    drawPath(
                        path = pathSec,
                        color = secondaryColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                points.forEachIndexed { idx, pt ->
                    val x = xFor(idx)
                    val y = yFor(pt.value)
                    drawCircle(
                        color = if (idx == selectedIdx) LavenderAccent else primaryColor,
                        radius = if (idx == selectedIdx) 6.dp.toPx() else 4.dp.toPx(),
                        center = Offset(x, y)
                    )
                    pt.secondaryValue?.let { sv ->
                        drawCircle(
                            color = secondaryColor,
                            radius = 3.5.dp.toPx(),
                            center = Offset(x, yFor(sv))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectRadarChartCard(
    title: String,
    axes: List<Pair<String, Float>>, // label to 0..1 fraction
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val fillColor = IndigoPrimary.copy(alpha = 0.24f)
    val strokeColor = IndigoPrimary

    PastelSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        if (axes.size < 3) return@PastelSurfaceCard

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(185.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension * 0.42f
                val n = axes.size

                for (ring in 1..4) {
                    val r = maxR * (ring / 4f)
                    val ringPath = Path()
                    for (i in 0 until n) {
                        val angle = -PI / 2.0 + (2.0 * PI * i / n)
                        val x = cx + (r * cos(angle)).toFloat()
                        val y = cy + (r * sin(angle)).toFloat()
                        if (i == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                    }
                    ringPath.close()
                    drawPath(ringPath, gridColor, style = Stroke(width = 1.dp.toPx()))
                }

                val dataPath = Path()
                axes.forEachIndexed { i, (_, frac) ->
                    val angle = -PI / 2.0 + (2.0 * PI * i / n)
                    val axX = cx + (maxR * cos(angle)).toFloat()
                    val axY = cy + (maxR * sin(angle)).toFloat()
                    drawLine(gridColor, Offset(cx, cy), Offset(axX, axY), strokeWidth = 1.dp.toPx())

                    val r = maxR * frac.coerceIn(0.08f, 1f)
                    val px = cx + (r * cos(angle)).toFloat()
                    val py = cy + (r * sin(angle)).toFloat()
                    if (i == 0) dataPath.moveTo(px, py) else dataPath.lineTo(px, py)
                }
                dataPath.close()
                drawPath(dataPath, fillColor)
                drawPath(dataPath, strokeColor, style = Stroke(width = 2.5.dp.toPx()))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            axes.forEach { (label, frac) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${(frac * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun StudyCalendarHeatmapCard(
    title: String,
    dailyHoursByDate: List<Pair<String, Float>>,
    modifier: Modifier = Modifier
) {
    var selected by remember { mutableStateOf<Pair<String, Float>?>(null) }
    val emptyColor = MaterialTheme.colorScheme.surfaceVariant
    val maxHours = (dailyHoursByDate.maxOfOrNull { it.second } ?: 4f).coerceAtLeast(2f)

    PastelSurfaceCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            selected?.let { (d, h) ->
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "$d: ${String.format("%.1f", h)}h",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val weeks = dailyHoursByDate.chunked(7)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            weeks.forEach { week ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    week.forEach { entry ->
                        val ratio = (entry.second / maxHours).coerceIn(0f, 1f)
                        val cellColor = when {
                            entry.second <= 0f -> emptyColor
                            ratio < 0.25f -> PhysicsBlue.copy(alpha = 0.28f)
                            ratio < 0.50f -> PhysicsBlue.copy(alpha = 0.55f)
                            ratio < 0.75f -> IndigoPrimary.copy(alpha = 0.80f)
                            else -> LavenderAccent
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(cellColor)
                                .clickable { selected = entry }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            listOf(
                emptyColor,
                PhysicsBlue.copy(alpha = 0.3f),
                IndigoPrimary.copy(alpha = 0.75f),
                LavenderAccent
            ).forEach { c ->
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c)
                )
                Spacer(Modifier.width(4.dp))
            }
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
