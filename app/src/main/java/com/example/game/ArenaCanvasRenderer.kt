package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.example.model.CoreShape
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.ObsidianVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun DrawScope.renderArenaFrame(engine: ArenaEngine) {
    val scale = min(size.width, size.height) / 1000f
    if (scale <= 0f) return

    // Clear dark obsidian background
    drawRect(color = ObsidianVoid)

    withTransform({
        translate(left = engine.shakeOffsetX, top = engine.shakeOffsetY)
        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
    }) {
        drawCyberGrid(engine.arenaWidth, engine.arenaHeight)
        drawArenaBoundaries(engine)
        drawOrbitalLasers(engine)
        drawDashTelegraph(engine)
        drawShockwaves(engine)
        drawBoss(engine)
        drawPlayer(engine)
        drawProjectiles(engine)
        drawParticles(engine)
    }
}

private fun DrawScope.drawCyberGrid(width: Float, height: Float) {
    val step = 110f
    val gridColor = Color(0xFF141C33)
    var x = step
    while (x < width) {
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, height),
            strokeWidth = 1.5f
        )
        x += step
    }
    var y = step
    while (y < height) {
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(width, y),
            strokeWidth = 1.5f
        )
        y += step
    }
}

private fun DrawScope.drawArenaBoundaries(engine: ArenaEngine) {
    val top = engine.topSafeMargin
    val bottom = engine.arenaHeight - engine.bottomSafeMargin
    drawRect(
        color = Color(0xFF1E2D52),
        topLeft = Offset(14f, top),
        size = Size(engine.arenaWidth - 28f, (bottom - top).coerceAtLeast(100f)),
        style = Stroke(width = 3f)
    )
}

private fun DrawScope.drawDashTelegraph(engine: ArenaEngine) {
    if (engine.dashSubState != BossDashSubState.TELEGRAPH) return
    val primary = engine.blueprint.primaryColor()
    drawLine(
        color = primary.copy(alpha = 0.75f),
        start = Offset(engine.bossX, engine.bossY),
        end = Offset(engine.bossDashTargetX, engine.bossDashTargetY),
        strokeWidth = 8f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 16f), 0f)
    )
    drawCircle(
        color = primary.copy(alpha = 0.85f),
        radius = 36f,
        center = Offset(engine.bossDashTargetX, engine.bossDashTargetY),
        style = Stroke(width = 4f)
    )
}

private fun DrawScope.drawOrbitalLasers(engine: ArenaEngine) {
    if (engine.orbitalSubState == OrbitalSubState.NONE) return
    val secondary = engine.blueprint.secondaryColor()
    val stepAngle = (2f * PI.toFloat()) / engine.orbitalBeamCount

    for (i in 0 until engine.orbitalBeamCount) {
        val angle = engine.orbitalAngle + i * stepAngle
        val end = Offset(
            x = engine.bossX + cos(angle) * engine.orbitalBeamLength,
            y = engine.bossY + sin(angle) * engine.orbitalBeamLength
        )
        val start = Offset(engine.bossX, engine.bossY)

        if (engine.orbitalSubState == OrbitalSubState.TELEGRAPH) {
            drawLine(
                color = secondary.copy(alpha = 0.55f),
                start = start,
                end = end,
                strokeWidth = 4f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f), 0f)
            )
        } else {
            drawLine(
                color = secondary.copy(alpha = 0.35f),
                start = start,
                end = end,
                strokeWidth = 28f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = start,
                end = end,
                strokeWidth = 9f,
                cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.drawShockwaves(engine: ArenaEngine) {
    for (ring in engine.shockwaves) {
        val alpha = (1f - (ring.radius / ring.maxRadius)).coerceIn(0.12f, 1f)
        drawCircle(
            color = ring.color.copy(alpha = alpha * 0.35f),
            radius = ring.radius,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = 22f)
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = ring.radius,
            center = Offset(ring.x, ring.y),
            style = Stroke(width = 6f)
        )
    }
}

private fun DrawScope.drawBoss(engine: ArenaEngine) {
    val center = Offset(engine.bossX, engine.bossY)
    val radius = engine.bossRadius
    val isFlashing = engine.bossHitFlashTimer > 0f
    val primary = if (isFlashing) Color.White else engine.blueprint.primaryColor()
    val secondary = if (isFlashing) Color.White else engine.blueprint.secondaryColor()
    val pulse = 1f + sin(engine.bossPulsePhase) * 0.08f

    // Outer ambient glow halo
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.42f), Color.Transparent),
            center = center,
            radius = radius * 2.1f * pulse
        ),
        radius = radius * 2.1f * pulse,
        center = center
    )

    // Rotating segmented outer shields
    val segments = engine.blueprint.shieldSegments.coerceIn(2, 8)
    val sweepPerSeg = (360f / segments) * 0.64f
    val shieldRadius = radius * 1.32f
    for (i in 0 until segments) {
        val startAngle = Math.toDegrees(engine.bossShieldAngle.toDouble()).toFloat() + i * (360f / segments)
        drawArc(
            color = secondary,
            startAngle = startAngle,
            sweepAngle = sweepPerSeg,
            useCenter = false,
            topLeft = Offset(center.x - shieldRadius, center.y - shieldRadius),
            size = Size(shieldRadius * 2f, shieldRadius * 2f),
            style = Stroke(width = 8f, cap = StrokeCap.Round)
        )
    }

    // Core polygon shape
    val sides = when (engine.blueprint.coreShape) {
        CoreShape.TRIANGLE -> 3
        CoreShape.DIAMOND -> 4
        CoreShape.HEXAGON -> 6
        CoreShape.OCTAGON -> 8
    }
    val rotationOffset = if (engine.blueprint.coreShape == CoreShape.DIAMOND) 0f else -PI.toFloat() / 2f
    val corePath = buildPolygonPath(
        cx = center.x,
        cy = center.y,
        radius = radius * pulse,
        sides = sides,
        rotationRad = rotationOffset + engine.bossShieldAngle * 0.35f
    )
    drawPath(path = corePath, color = primary.copy(alpha = 0.28f))
    drawPath(path = corePath, color = primary, style = Stroke(width = 6f))

    // Inner glowing core eye
    drawCircle(
        color = secondary,
        radius = radius * 0.38f * pulse,
        center = center
    )
    drawCircle(
        color = Color.White,
        radius = radius * 0.16f,
        center = center
    )
}

private fun DrawScope.drawPlayer(engine: ArenaEngine) {
    // Dash afterimages
    for (img in engine.playerAfterimages) {
        val deg = Math.toDegrees(img.angle.toDouble()).toFloat() + 90f
        rotate(degrees = deg, pivot = Offset(img.x, img.y)) {
            val path = buildPlayerShipPath(img.x, img.y, 20f)
            drawPath(path = path, color = ElectricCyan.copy(alpha = img.alpha * 0.45f))
        }
    }

    // Blink during i-frames
    val blinkInvisible = engine.iFramesTimer > 0f && ((engine.iFramesTimer * 24f).toInt() % 2 == 1)
    val shipColor = when {
        engine.playerHitFlashTimer > 0f -> NeonCrimson
        blinkInvisible -> ElectricCyan.copy(alpha = 0.4f)
        else -> ElectricCyan
    }

    if (engine.iFramesTimer > 0f) {
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.45f),
            radius = 28f,
            center = Offset(engine.playerX, engine.playerY),
            style = Stroke(width = 3.5f)
        )
    }

    val angleDeg = Math.toDegrees(engine.playerAimAngle.toDouble()).toFloat() + 90f
    rotate(degrees = angleDeg, pivot = Offset(engine.playerX, engine.playerY)) {
        val path = buildPlayerShipPath(engine.playerX, engine.playerY, 21f)
        drawPath(path = path, color = shipColor.copy(alpha = 0.25f))
        drawPath(path = path, color = shipColor, style = Stroke(width = 4.5f))
        drawCircle(
            color = Color.White,
            radius = 4.5f,
            center = Offset(engine.playerX, engine.playerY)
        )
    }
}

private fun DrawScope.drawProjectiles(engine: ArenaEngine) {
    for (p in engine.projectiles) {
        drawCircle(
            color = p.color.copy(alpha = 0.35f),
            radius = p.radius * 1.9f,
            center = Offset(p.x, p.y)
        )
        drawCircle(
            color = p.color,
            radius = p.radius,
            center = Offset(p.x, p.y)
        )
        drawCircle(
            color = Color.White,
            radius = p.radius * 0.45f,
            center = Offset(p.x, p.y)
        )
    }
}

private fun DrawScope.drawParticles(engine: ArenaEngine) {
    for (pt in engine.particles) {
        val alpha = (pt.life / pt.maxLife).coerceIn(0f, 1f)
        drawCircle(
            color = pt.color.copy(alpha = alpha),
            radius = pt.radius * alpha,
            center = Offset(pt.x, pt.y)
        )
    }
}

private fun buildPolygonPath(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    rotationRad: Float
): Path {
    val path = Path()
    for (i in 0 until sides) {
        val angle = rotationRad + (i * 2f * PI.toFloat() / sides)
        val x = cx + cos(angle) * radius
        val y = cy + sin(angle) * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun buildPlayerShipPath(cx: Float, cy: Float, size: Float): Path {
    return Path().apply {
        moveTo(cx, cy - size)
        lineTo(cx + size * 0.78f, cy + size * 0.85f)
        lineTo(cx, cy + size * 0.38f)
        lineTo(cx - size * 0.78f, cy + size * 0.85f)
        close()
    }
}
