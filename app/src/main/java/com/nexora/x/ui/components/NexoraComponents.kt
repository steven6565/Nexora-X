package com.nexora.x.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.x.core.CountryCatalog
import com.nexora.x.database.ProxyEntity
import com.nexora.x.ui.theme.NexoraTheme
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NexoraCard(
    modifier: Modifier = Modifier,
    glow: Boolean = false,
    padding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = NexoraTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val bgBrush = Brush.linearGradient(
        listOf(
            c.cardElevated.copy(alpha = if (c.isDark) 0.94f else 1f),
            c.card.copy(alpha = if (c.isDark) 0.90f else 1f)
        )
    )
    val borderColor = if (glow) c.borderGlow else c.border
    val mod = modifier
        .clip(shape)
        .background(bgBrush)
        .border(if (glow) 1.2.dp else 0.9.dp, borderColor, shape)
        .let { if (onClick != null) it.clickable { onClick() } else it }
        .padding(padding)
    Column(modifier = mod, content = content)
}

@Composable
fun NexoraLogoMark(size: Dp = 36.dp) {
    val c = NexoraTheme.colors
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val outerR = minOf(w, h) * 0.45f
        val innerR = minOf(w, h) * 0.37f
        fun hexPath(r: Float) = Path().apply {
            for (i in 0 until 6) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = cx + (r * cos(angle)).toFloat()
                val y = cy + (r * sin(angle)).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawCircle(c.accent.copy(alpha = 0.14f), radius = outerR * 1.05f, center = Offset(cx, cy))
        val outer = hexPath(outerR)
        drawPath(outer, color = c.accentDim)
        drawPath(outer, color = c.accent, style = Stroke(width = w * 0.062f))
        drawPath(hexPath(innerR), color = c.accent.copy(alpha = 0.35f), style = Stroke(width = w * 0.022f))

        val nPath = Path().apply {
            moveTo(w * 0.30f, h * 0.67f)
            lineTo(w * 0.30f, h * 0.33f)
            lineTo(w * 0.56f, h * 0.67f)
            lineTo(w * 0.56f, h * 0.33f)
        }
        drawPath(nPath, color = c.accentSoft, style = Stroke(width = w * 0.088f, cap = StrokeCap.Round))
        drawLine(c.textPrimary, Offset(w * 0.63f, h * 0.38f), Offset(w * 0.74f, h * 0.62f), strokeWidth = w * 0.062f, cap = StrokeCap.Round)
        drawLine(c.textPrimary, Offset(w * 0.74f, h * 0.38f), Offset(w * 0.63f, h * 0.62f), strokeWidth = w * 0.062f, cap = StrokeCap.Round)
    }
}

@Composable
fun SkeletonBlock(
    height: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    val c = NexoraTheme.colors
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(6.dp))
            .background(c.border.copy(alpha = 0.45f))
    )
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    dot: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .border(0.8.dp, color.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (dot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SparklineChart(
    values: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (values.size < 2) {
            drawLine(
                color = color.copy(alpha = 0.35f),
                start = Offset(0f, size.height * 0.6f),
                end = Offset(size.width, size.height * 0.6f),
                strokeWidth = 2f
            )
            return@Canvas
        }
        val maxVal = (values.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val minVal = (values.minOrNull() ?: 0f).coerceAtMost(maxVal - 0.1f)
        val span = (maxVal - minVal).coerceAtLeast(0.1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val norm = ((v - minVal) / span).coerceIn(0f, 1f)
            val y = size.height - norm * (size.height * 0.85f) - size.height * 0.08f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            fillPath,
            brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent))
        )
        drawPath(
            linePath,
            color = color,
            style = Stroke(width = 2.4f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun MetricKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    sparkValues: List<Float> = emptyList(),
    accentColor: Color = NexoraTheme.colors.accent,
    modifier: Modifier = Modifier
) {
    val c = NexoraTheme.colors
    NexoraCard(modifier = modifier, glow = true, padding = 12.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(0.8.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = title,
                color = c.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            color = c.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = subtitle,
                color = c.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (sparkValues.isNotEmpty()) {
                SparklineChart(
                    values = sparkValues,
                    color = accentColor,
                    modifier = Modifier
                        .width(46.dp)
                        .height(18.dp)
                )
            }
        }
    }
}

@Composable
fun HealthRadialGauge(
    score: Int,
    label: String,
    size: Dp = 110.dp
) {
    val c = NexoraTheme.colors
    val color = when {
        score >= 85 -> c.accent
        score >= 65 -> c.accentSoft
        score >= 45 -> c.warning
        else -> c.danger
    }
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = this.size.minDimension * 0.11f
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = c.border,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = color,
                startAngle = 135f,
                sweepAngle = 270f * (score.coerceIn(0, 100) / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$score%", color = c.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = color, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Interactive Global Operations Map drawn natively on Compose Canvas.
 * Plots ONLY verified live proxy countries from the real Room database.
 */
@Composable
fun GlobalOperationsMap(
    proxies: List<ProxyEntity>,
    modifier: Modifier = Modifier
) {
    val c = NexoraTheme.colors
    val liveByCountry = proxies
        .filter { it.status == "LIVE" && it.countryCode.isNotBlank() }
        .groupBy { it.countryCode.uppercase() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.mapOcean)
            .border(1.dp, c.border, RoundedCornerShape(12.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Subtle lat/lon grid
            val gridColor = c.border.copy(alpha = 0.35f)
            for (i in 1..7) {
                val x = w * i / 8f
                drawLine(gridColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
            }
            for (i in 1..3) {
                val y = h * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }

            // Stylized simplified continents (normalized equirectangular coords)
            fun drawContinent(points: List<Pair<Float, Float>>) {
                if (points.size < 3) return
                val p = Path().apply {
                    moveTo(points[0].first * w, points[0].second * h)
                    points.drop(1).forEach { (nx, ny) -> lineTo(nx * w, ny * h) }
                    close()
                }
                drawPath(p, color = c.mapLand)
                drawPath(p, color = c.accent.copy(alpha = 0.22f), style = Stroke(1.2f))
            }

            // North America
            drawContinent(listOf(0.06f to 0.16f, 0.29f to 0.14f, 0.31f to 0.30f, 0.24f to 0.44f, 0.20f to 0.50f, 0.15f to 0.42f, 0.08f to 0.29f))
            // South America
            drawContinent(listOf(0.24f to 0.53f, 0.33f to 0.58f, 0.35f to 0.69f, 0.29f to 0.87f, 0.25f to 0.78f, 0.22f to 0.62f))
            // Europe
            drawContinent(listOf(0.45f to 0.17f, 0.57f to 0.15f, 0.58f to 0.30f, 0.52f to 0.36f, 0.45f to 0.34f))
            // Africa
            drawContinent(listOf(0.45f to 0.39f, 0.57f to 0.40f, 0.61f to 0.55f, 0.55f to 0.80f, 0.50f to 0.79f, 0.46f to 0.58f, 0.42f to 0.47f))
            // Asia
            drawContinent(listOf(0.57f to 0.15f, 0.84f to 0.17f, 0.88f to 0.35f, 0.80f to 0.50f, 0.71f to 0.54f, 0.64f to 0.46f, 0.58f to 0.34f))
            // Australia
            drawContinent(listOf(0.77f to 0.65f, 0.89f to 0.66f, 0.90f to 0.80f, 0.80f to 0.82f, 0.76f to 0.74f))

            // Draw verified LIVE proxy arcs & glowing nodes
            val pts = liveByCountry.keys.mapNotNull { code ->
                CountryCatalog.geoFor(code)?.let { geo ->
                    val x = ((geo.lon + 180.0) / 360.0).toFloat() * w
                    val y = ((90.0 - geo.lat) / 180.0).toFloat() * h
                    Triple(code, Offset(x, y), liveByCountry[code]?.size ?: 0)
                }
            }
            for (i in 0 until pts.size - 1) {
                drawLine(
                    color = c.accent.copy(alpha = 0.35f),
                    start = pts[i].second,
                    end = pts[i + 1].second,
                    strokeWidth = 1.6f
                )
            }
            pts.forEach { (_, pos, _) ->
                drawCircle(c.accent.copy(alpha = 0.22f), radius = 16f, center = pos)
                drawCircle(c.accent.copy(alpha = 0.5f), radius = 9f, center = pos)
                drawCircle(c.accent, radius = 4.5f, center = pos)
            }
        }

        // Top badges
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                text = if (liveByCountry.isNotEmpty()) "LIVE • ${liveByCountry.size} countries" else "NO VERIFIED NODES",
                color = if (liveByCountry.isNotEmpty()) c.accent else c.textMuted
            )
            Text(
                text = "${proxies.count { it.status == "LIVE" }} / ${proxies.size} live",
                color = c.textSecondary,
                fontSize = 10.sp
            )
        }

        // Bottom verified country pills (never fake countries!)
        if (liveByCountry.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                liveByCountry.entries.take(5).forEach { (code, list) ->
                    StatusPill(
                        text = "${CountryCatalog.flagEmoji(code)} $code (${list.size})",
                        color = c.accent,
                        dot = false
                    )
                }
            }
        } else {
            Text(
                text = "Add & test a proxy in Proxy Control to plot verified live nodes here.",
                color = c.textMuted,
                fontSize = 11.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp, start = 12.dp, end = 12.dp)
            )
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = NexoraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = c.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing?.invoke()
    }
}
