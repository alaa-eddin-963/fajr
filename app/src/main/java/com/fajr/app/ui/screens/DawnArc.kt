package com.fajr.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import com.fajr.app.prayer.Phase
import com.fajr.app.ui.theme.Fajr
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A horizon with the sun travelling along a dotted arc beneath it.
 *
 * The arc is the whole wait from one sunrise to the next Fajr (muted dots), then the Fajr window
 * (gold dots). The sun travels the path and rises through the dawn glow, touching the horizon at
 * sunrise, when the next day's journey begins.
 */
@Composable
fun DawnArc(phase: Phase, progress: Float, modifier: Modifier = Modifier) {
    val p by animateFloatAsState(progress, tween(900), label = "progress")
    // How much dawn light is in the sky: none at night, growing through the Fajr window.
    val light by animateFloatAsState(
        when (phase) {
            Phase.BEFORE_FAJR, Phase.DAY -> 0.08f + 0.12f * progress
            Phase.FAJR_WINDOW -> 0.25f + 0.75f * progress
        },
        tween(1200), label = "light",
    )

    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.62f
        val center = Offset(w / 2f, horizonY)
        val radius = w * 0.40f

        drawSkyGlow(center, w, horizonY, light)

        // Dotted path from the left of the horizon, down under it, and up to the right: the
        // night journey. Fajr window is the last stretch before the right-hand horizon.
        val fajrStart = 0.82f
        val dots = 46
        for (i in 0..dots) {
            val f = i / dots.toFloat()
            val pos = pointOn(center, radius, f)
            val inWindow = f >= fajrStart
            val reached = when (phase) {
                Phase.BEFORE_FAJR, Phase.DAY -> f <= p * fajrStart
                Phase.FAJR_WINDOW -> f <= fajrStart + p * (1 - fajrStart)
            }
            val color = if (inWindow) Fajr.Gold else Fajr.Muted
            drawCircle(
                color = color.copy(alpha = if (reached) 0.9f else 0.28f),
                radius = if (inWindow) 3.2f * density else 2.2f * density,
                center = pos,
            )
        }

        // Where the sun sits right now.
        val sunF = when (phase) {
            Phase.BEFORE_FAJR, Phase.DAY -> p * fajrStart
            Phase.FAJR_WINDOW -> fajrStart + p * (1 - fajrStart)
        }
        val sunPos = pointOn(center, radius, sunF)
        val sunRadius = w * 0.07f

        // Ground hides the part of the sun below the horizon, so the sun appears to rise through it.
        if (phase == Phase.FAJR_WINDOW) clipRect(left = -w, top = -h, right = w * 2f, bottom = horizonY + 0.5f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Fajr.Gold.copy(alpha = 0.55f * (0.4f + light)), Color.Transparent),
                    center = sunPos, radius = sunRadius * 3.2f,
                ),
                radius = sunRadius * 3.2f, center = sunPos,
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(Fajr.GoldPale, Fajr.Gold), center = sunPos, radius = sunRadius),
                radius = sunRadius, center = sunPos,
            )
        }
        // Below the horizon the sun is only a faint marker on its path.
        if (phase != Phase.FAJR_WINDOW || sunPos.y > horizonY + sunRadius) {
            drawCircle(Fajr.Gold.copy(alpha = 0.9f), radius = sunRadius * 0.38f, center = sunPos)
            drawCircle(Fajr.Gold.copy(alpha = 0.35f), radius = sunRadius * 0.7f, center = sunPos, style = Stroke(1.2f * density))
        }

        // Horizon line, brightest where dawn breaks.
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Fajr.Gold.copy(alpha = 0.35f + 0.5f * light), Color.Transparent),
                startX = 0f, endX = w,
            ),
            start = Offset(0f, horizonY), end = Offset(w, horizonY),
            strokeWidth = 1.5f * density, cap = StrokeCap.Round,
        )

        drawMosque(Offset(center.x, horizonY), w * 0.16f, light)
    }
}

/** Position on the night path: f = 0 at the western horizon, 0.5 at the lowest point, 1 at the eastern horizon. */
private fun pointOn(center: Offset, radius: Float, f: Float): Offset {
    val angle = PI * (1 - f) // PI (left) -> 0 (right), drawn below the horizon
    return Offset(
        center.x + (radius * cos(angle)).toFloat(),
        center.y + (radius * 0.62f * sin(angle)).toFloat(),
    )
}

private fun DrawScope.drawSkyGlow(center: Offset, w: Float, horizonY: Float, light: Float) {
    // A soft dome of light over the eastern horizon; it fades to nothing at its rim, so no edges show.
    val glowCenter = Offset(center.x + w * 0.30f, horizonY)
    val r = w * 0.85f
    clipRect(top = -r, left = -w, right = w * 2f, bottom = horizonY) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to lerp(Fajr.EmeraldLight, Fajr.Gold, 0.45f).copy(alpha = light),
                0.5f to lerp(Fajr.EmeraldLight, Fajr.Gold, 0.2f).copy(alpha = light * 0.35f),
                1f to Color.Transparent,
                center = glowCenter, radius = r,
            ),
            radius = r, center = glowCenter,
        )
    }
}

/** Minimal single-dome mosque silhouette standing on the horizon, matching the app icon. */
private fun DrawScope.drawMosque(base: Offset, width: Float, light: Float) {
    val u = width / 220f // icon units: the icon's mosque body is 220 wide
    fun x(v: Float) = base.x + (v - 512f) * u
    fun y(v: Float) = base.y + (v - 702f) * u

    val body = Fajr.Silhouette
    drawRect(body, Offset(x(402f), y(650f)), Size(220f * u, 52f * u))
    drawRect(body, Offset(x(430f), y(636f)), Size(164f * u, 16f * u))
    val dome = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(438f), y(638f))
        cubicTo(x(424f), y(598f), x(452f), y(566f), x(488f), y(546f))
        cubicTo(x(502f), y(538f), x(510f), y(528f), x(512f), y(512f))
        cubicTo(x(514f), y(528f), x(522f), y(538f), x(536f), y(546f))
        cubicTo(x(572f), y(566f), x(600f), y(598f), x(586f), y(638f))
        close()
    }
    drawPath(dome, body)
    drawRect(body, Offset(x(509f), y(474f)), Size(6f * u, 40f * u))
    drawCircle(body, 7.5f * u, Offset(x(512f), y(502f)))
    // crescent: a circle with an offset circle cut away
    val crescent = androidx.compose.ui.graphics.Path().apply {
        addOval(Rect(Offset(x(512f), y(462f)), 21f * u))
    }
    val cut = androidx.compose.ui.graphics.Path().apply {
        addOval(Rect(Offset(x(512f), y(450f)), 18f * u))
    }
    drawPath(androidx.compose.ui.graphics.Path.combine(androidx.compose.ui.graphics.PathOperation.Difference, crescent, cut), body)

    // Doorway lit by dawn.
    val door = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(498f), y(702f)); lineTo(x(498f), y(680f))
        cubicTo(x(498f), y(672f), x(505f), y(666f), x(512f), y(662f))
        cubicTo(x(519f), y(666f), x(526f), y(672f), x(526f), y(680f))
        lineTo(x(526f), y(702f)); close()
    }
    drawPath(door, Fajr.Gold.copy(alpha = 0.35f + 0.6f * light))
}
