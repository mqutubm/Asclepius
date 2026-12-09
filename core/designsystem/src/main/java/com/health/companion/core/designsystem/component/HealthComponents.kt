package com.health.companion.core.designsystem.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.health.companion.core.designsystem.theme.HealthCompanionTheme
import com.health.companion.core.designsystem.theme.HealthGradients
import com.health.companion.core.model.AssistantMessageRole
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.MetricPoint

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.68f),
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.55f)),
    ) {
        Box(
            modifier = Modifier
                .background(HealthGradients.glass)
                .padding(20.dp),
        ) {
            content()
        }
    }
}

@Composable
fun LiveIndicator(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFF22C55E),
) {
    val pulse = rememberInfiniteTransition(label = "live")
    val scale by pulse.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )
    Box(modifier = modifier.size(14.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(color.copy(alpha = 0.18f))
                .blur(2.dp),
        )
        Box(
            modifier = Modifier
                .size((8 * scale).dp)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
fun HealthMetricCard(
    title: String,
    value: String,
    unit: String,
    status: HealthStatus,
    deltaLabel: String,
    history: List<MetricPoint>,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    val iconContainerColor = metricIconContainerColor(title)
    val (trendSymbol, trendColor) = parseTrend(deltaLabel)

    ElevatedCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = iconContainerColor,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = trendSymbol,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = trendColor,
                    )
                    Text(
                        text = deltaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = trendColor,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = statusBadgeColor(status).copy(alpha = 0.12f),
            ) {
                Text(
                    text = status.name.lowercase().replaceFirstChar { it.uppercase() },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = statusBadgeColor(status),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HealthMetricCardOptimalPreview() {
    HealthCompanionTheme {
        HealthMetricCard(
            title = "Heart rate",
            value = "72",
            unit = "bpm",
            status = HealthStatus.OPTIMAL,
            deltaLabel = "-2.0 vs avg",
            history = emptyList(),
            icon = Icons.Default.Favorite,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HealthMetricCardStablePreview() {
    HealthCompanionTheme {
        HealthMetricCard(
            title = "SpO2",
            value = "97",
            unit = "%",
            status = HealthStatus.STABLE,
            deltaLabel = "+0.0 vs avg",
            history = emptyList(),
            icon = Icons.Default.Air,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HealthMetricCardElevatedPreview() {
    HealthCompanionTheme {
        HealthMetricCard(
            title = "Stress",
            value = "68",
            unit = "idx",
            status = HealthStatus.ELEVATED,
            deltaLabel = "+12.0 vs avg",
            history = emptyList(),
            icon = Icons.Default.Bolt,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HealthMetricCardAttentionPreview() {
    HealthCompanionTheme {
        HealthMetricCard(
            title = "Blood glucose",
            value = "185",
            unit = "mg/dL",
            status = HealthStatus.ATTENTION,
            deltaLabel = "+42.0 vs avg",
            history = emptyList(),
            icon = Icons.Default.Favorite,
            modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
fun HealthScoreRing(
    score: Int,
    label: String,
    summary: String,
    modifier: Modifier = Modifier,
) {
    val animatedScore by animateFloatAsState(targetValue = score / 100f, label = "score")
    GlassPanel(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(modifier = Modifier.size(108.dp)) {
                drawArc(
                    color = Color(0xFFE6EFF5),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(Color(0xFF18B4C7), Color(0xFF57D7C2), Color(0xFF8B95FF))),
                    startAngle = 135f,
                    sweepAngle = 270f * animatedScore,
                    useCenter = false,
                    style = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("$score", style = MaterialTheme.typography.displayLarge, color = Color(0xFF0F2A41))
                Text(label, style = MaterialTheme.typography.titleMedium, color = Color(0xFF335069))
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF516B81))
            }
        }
    }
}

@Composable
fun InsightPanel(
    title: String,
    body: String,
    actionLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    GlassPanel(modifier = modifier.clickable(onClick = onClick)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Color(0xFF0F2940))
            Text(body, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF4C6479))
            Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = Color(0xFF0C8FA6))
        }
    }
}

@Composable
fun AssistantBubble(
    role: AssistantMessageRole,
    text: String,
    modifier: Modifier = Modifier,
) {
    val alignment = if (role == AssistantMessageRole.USER) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleColor = if (role == AssistantMessageRole.USER) Color(0xFF0E3A5C) else Color(0xFF131C29)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = alignment) {
        Surface(
            modifier = Modifier.width(320.dp),
            shape = RoundedCornerShape(
                topStart = 28.dp,
                topEnd = 28.dp,
                bottomStart = if (role == AssistantMessageRole.USER) 28.dp else 8.dp,
                bottomEnd = if (role == AssistantMessageRole.USER) 8.dp else 28.dp,
            ),
            color = Color.Transparent,
            shadowElevation = 0.dp,
        ) {
            Box(modifier = Modifier.background(bubbleColor).padding(16.dp)) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFE2E8F0),
                )
            }
        }
    }
}

@Composable
fun SparklineChart(
    history: List<MetricPoint>,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        if (history.isEmpty()) return@Canvas
        val max = history.maxOf { it.value }
        val min = history.minOf { it.value }
        val range = (max - min).takeIf { it > 0f } ?: 1f
        val stepX = size.width / (history.size - 1).coerceAtLeast(1)
        val path = Path()
        history.forEachIndexed { index, point ->
            val x = index * stepX
            val y = size.height - ((point.value - min) / range) * size.height
            if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawRoundRect(
            color = color.copy(alpha = 0.08f),
            cornerRadius = CornerRadius(20f, 20f),
            size = Size(size.width, size.height),
        )
        drawPath(path = path, color = color, style = Stroke(width = 5f, cap = StrokeCap.Round))
        history.lastOrNull()?.let { last ->
            val y = size.height - ((last.value - min) / range) * size.height
            drawCircle(color = color, radius = 8f, center = Offset(size.width, y))
        }
    }
}

@Composable
private fun metricIconContainerColor(title: String): Color = when {
    title.contains("heart", ignoreCase = true) -> MaterialTheme.colorScheme.error
    title.contains("glucose", ignoreCase = true) -> MaterialTheme.colorScheme.tertiary
    title.contains("spo2", ignoreCase = true) -> MaterialTheme.colorScheme.primary
    title.contains("stress", ignoreCase = true) -> MaterialTheme.colorScheme.secondary
    title.contains("sleep", ignoreCase = true) -> Color(0xFF6B8BD4)
    title.contains("step", ignoreCase = true) -> Color(0xFF4CAF50)
    title.contains("activity", ignoreCase = true) -> Color(0xFFFF9800)
    else -> MaterialTheme.colorScheme.primary
}

private fun parseTrend(deltaLabel: String): Pair<String, Color> = when {
    deltaLabel.startsWith("+0.0") -> "\u2014" to Color(0xFF9E9E9E)
    deltaLabel.startsWith("+") -> "\u25B2" to Color(0xFF4CAF50)
    deltaLabel.startsWith("-") -> "\u25BC" to Color(0xFFEF4444)
    else -> "\u2014" to Color(0xFF9E9E9E)
}

private fun statusBadgeColor(status: HealthStatus): Color = when (status) {
    HealthStatus.OPTIMAL -> Color(0xFF4CAF50)
    HealthStatus.STABLE -> Color(0xFF0C8FA6)
    HealthStatus.ELEVATED -> Color(0xFFFF9800)
    HealthStatus.ATTENTION -> Color(0xFFEF4444)
}

private fun statusColor(status: HealthStatus): Color = when (status) {
    HealthStatus.OPTIMAL -> Color(0xFF10B981)
    HealthStatus.STABLE -> Color(0xFF0C8FA6)
    HealthStatus.ELEVATED -> Color(0xFFF59E0B)
    HealthStatus.ATTENTION -> Color(0xFFEF4444)
}

private fun statusBrush(status: HealthStatus): Brush = when (status) {
    HealthStatus.OPTIMAL -> Brush.linearGradient(listOf(Color(0xFFF4FFFB), Color(0xFFDFF8EF)))
    HealthStatus.STABLE -> Brush.linearGradient(listOf(Color(0xFFF6FCFF), Color(0xFFE2F4FA)))
    HealthStatus.ELEVATED -> Brush.linearGradient(listOf(Color(0xFFFFF8EE), Color(0xFFFFEDCD)))
    HealthStatus.ATTENTION -> Brush.linearGradient(listOf(Color(0xFFFFF2F4), Color(0xFFFFDDE3)))
}