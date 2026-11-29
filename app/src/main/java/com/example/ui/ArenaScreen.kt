package com.example.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.ArenaEngine
import com.example.game.ArenaEventListener
import com.example.game.HudSnapshot
import com.example.game.renderArenaFrame
import com.example.model.BossGenerationResult
import com.example.model.MatchTelemetry
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.isActive
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun ArenaScreen(
    result: BossGenerationResult,
    matchInstanceId: Long,
    onMatchFinished: (MatchTelemetry) -> Unit,
    onExitToHangar: () -> Unit
) {
    BackHandler { onExitToHangar() }

    val boss = result.blueprint
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current

    var hudSnapshot by remember(matchInstanceId) {
        mutableStateOf(
            HudSnapshot(
                bossHp = boss.maxHp,
                bossMaxHp = boss.maxHp,
                currentPhase = 1,
                phaseTitle = boss.attackPhases.firstOrNull()?.phaseTitle ?: "PHASE 1",
                playerHp = ArenaEngine.PLAYER_MAX_HP,
                playerMaxHp = ArenaEngine.PLAYER_MAX_HP,
                dashCooldownRemaining = 0f,
                dashCooldownTotal = ArenaEngine.DASH_COOLDOWN_SECONDS
            )
        )
    }

    val engine = remember(matchInstanceId) {
        ArenaEngine(
            blueprint = boss,
            listener = object : ArenaEventListener {
                override fun onPlayerDash() {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    triggerVibrationPulse(context, 18L)
                }

                override fun onPlayerHit() {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    triggerVibrationPulse(context, 60L)
                }

                override fun onPhaseTransition(newPhase: Int, title: String) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    triggerVibrationPulse(context, 90L)
                }

                override fun onMatchFinished(telemetry: MatchTelemetry) {
                    onMatchFinished(telemetry)
                }
            }
        )
    }

    // Floating Thumbstick visual state (screen px)
    var joystickAnchor by remember(matchInstanceId) { mutableStateOf<Offset?>(null) }
    var joystickKnob by remember(matchInstanceId) { mutableStateOf<Offset?>(null) }
    var frameTick by remember(matchInstanceId) { mutableLongStateOf(0L) }

    // 60 FPS Game Loop powered by withFrameNanos
    LaunchedEffect(matchInstanceId) {
        var lastFrameNanos = 0L
        var hudSyncCounter = 0
        while (isActive && !engine.isFinished) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dt = (frameNanos - lastFrameNanos) / 1_000_000_000f
                    engine.step(dt)
                }
                lastFrameNanos = frameNanos
                frameTick = frameNanos

                hudSyncCounter++
                if (hudSyncCounter >= 2 || engine.isFinished) {
                    hudSyncCounter = 0
                    hudSnapshot = engine.buildHudSnapshot()
                }
            }
        }
    }

    val maxStickRadiusPx = with(density) { 54.dp.toPx() }
    val topHudReservePx = with(density) { 126.dp.toPx() }
    val bottomControlReservePx = with(density) { 130.dp.toPx() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .onSizeChanged { size ->
                val minDim = min(size.width, size.height).toFloat().coerceAtLeast(1f)
                val scale = minDim / 1000f
                engine.updateArenaBounds(
                    widthUnits = size.width / scale,
                    heightUnits = size.height / scale,
                    topMarginUnits = topHudReservePx / scale,
                    bottomMarginUnits = bottomControlReservePx / scale
                )
            }
    ) {
        // 1. 60 FPS Arena Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read frameTick inside Canvas DrawScope so only Canvas redraws at 60 FPS
            @Suppress("UNUSED_VARIABLE")
            val tick = frameTick
            renderArenaFrame(engine)
        }

        // 2. Left Virtual Floating Thumbstick Zone
        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .fillMaxHeight()
                .align(Alignment.BottomStart)
                .padding(top = 110.dp)
                .testTag("virtual_thumbstick_zone")
                .pointerInput(matchInstanceId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val anchor = down.position
                        joystickAnchor = anchor
                        joystickKnob = anchor
                        engine.moveInputX = 0f
                        engine.moveInputY = 0f

                        var activePointerId: PointerId = down.id
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == activePointerId }
                            if (change == null || !change.pressed) {
                                break
                            }
                            change.consume()
                            val delta = change.position - anchor
                            val dist = hypot(delta.x, delta.y)
                            val clampedDist = dist.coerceAtMost(maxStickRadiusPx)
                            val nx = if (dist > 0.001f) delta.x / dist else 0f
                            val ny = if (dist > 0.001f) delta.y / dist else 0f
                            val strength = (clampedDist / maxStickRadiusPx).coerceIn(0f, 1f)

                            joystickKnob = Offset(
                                x = anchor.x + nx * clampedDist,
                                y = anchor.y + ny * clampedDist
                            )
                            if (strength > 0.08f) {
                                engine.moveInputX = nx * strength
                                engine.moveInputY = ny * strength
                            } else {
                                engine.moveInputX = 0f
                                engine.moveInputY = 0f
                            }
                        }

                        joystickAnchor = null
                        joystickKnob = null
                        engine.moveInputX = 0f
                        engine.moveInputY = 0f
                    }
                }
        ) {
            // Render Floating Thumbstick or subtle idle guide
            Canvas(modifier = Modifier.fillMaxSize()) {
                val anchor = joystickAnchor
                val knob = joystickKnob
                if (anchor != null && knob != null) {
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.14f),
                        radius = maxStickRadiusPx,
                        center = anchor
                    )
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.7f),
                        radius = maxStickRadiusPx,
                        center = anchor,
                        style = Stroke(width = 3f)
                    )
                    drawCircle(
                        color = ElectricCyan,
                        radius = maxStickRadiusPx * 0.42f,
                        center = knob
                    )
                } else {
                    val idleCenter = Offset(
                        x = 92.dp.toPx(),
                        y = size.height - 96.dp.toPx()
                    )
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.16f),
                        radius = 44.dp.toPx(),
                        center = idleCenter,
                        style = Stroke(width = 2f)
                    )
                    drawCircle(
                        color = ElectricCyan.copy(alpha = 0.25f),
                        radius = 16.dp.toPx(),
                        center = idleCenter
                    )
                }
            }
        }

        // 3. Top Boss & Player HUD
        TopArenaHud(
            boss = boss,
            hud = hudSnapshot,
            onAbort = onExitToHangar,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )

        // Phase 2 Transition Banner
        AnimatedVisibility(
            visible = hudSnapshot.phaseAlertBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 112.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = NeonCrimson.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f))
            ) {
                Text(
                    text = hudSnapshot.phaseAlertBanner.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        // 4. Right Side Arcade Buttons: DASH + FIRE
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 20.dp, bottom = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            DashArcadeButton(
                cooldownRemaining = hudSnapshot.dashCooldownRemaining,
                cooldownTotal = hudSnapshot.dashCooldownTotal,
                onTriggerDash = { engine.triggerDash() }
            )

            FireArcadeButton(
                primaryAccent = ElectricCyan,
                onFireStateChanged = { firing -> engine.isFiring = firing }
            )
        }
    }
}

@Composable
private fun TopArenaHud(
    boss: com.example.model.BossBlueprint,
    hud: HudSnapshot,
    onAbort: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hpFraction = (hud.bossHp.toFloat() / hud.bossMaxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedHp by animateFloatAsState(
        targetValue = hpFraction,
        animationSpec = tween(durationMillis = 120),
        label = "boss_hp_anim"
    )
    val bossPrimary = boss.primaryColor()
    val bossSecondary = boss.secondaryColor()

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = CyberSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, CyberBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = boss.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = bossPrimary.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, bossPrimary)
                    ) {
                        Text(
                            text = boss.element,
                            style = MaterialTheme.typography.labelSmall,
                            color = bossPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Phase Badge & Exit
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (hud.currentPhase == 2) NeonCrimson.copy(alpha = 0.24f) else bossSecondary.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "P${hud.currentPhase}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hud.currentPhase == 2) NeonCrimson else bossSecondary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = onAbort,
                        modifier = Modifier
                            .size(32.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("arena_exit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Exit arena",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Boss HP Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(ObsidianVoid, RoundedCornerShape(5.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedHp)
                        .fillMaxHeight()
                        .background(
                            brush = Brush.horizontalGradient(listOf(bossPrimary, bossSecondary)),
                            shape = RoundedCornerShape(5.dp)
                        )
                )
            }

            // Bottom HUD row: Player Hull Pips + Boss HP numerals
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "HULL",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    for (i in 1..hud.playerMaxHp) {
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(7.dp)
                                .background(
                                    color = if (i <= hud.playerHp) ElectricCyan else Color(0xFF1F2A44),
                                    shape = RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }

                Text(
                    text = "${hud.bossHp} / ${hud.bossMaxHp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun DashArcadeButton(
    cooldownRemaining: Float,
    cooldownTotal: Float,
    onTriggerDash: () -> Unit
) {
    val isReady = cooldownRemaining <= 0.01f
    val progress = if (cooldownTotal > 0f) {
        (1f - cooldownRemaining / cooldownTotal).coerceIn(0f, 1f)
    } else {
        1f
    }

    Box(
        modifier = Modifier
            .size(76.dp)
            .minimumInteractiveComponentSize()
            .testTag("dash_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onTriggerDash()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = if (isReady) ElectricCyan.copy(alpha = 0.22f) else CyberSurface.copy(alpha = 0.8f)
            )
            drawCircle(
                color = CyberBorder,
                style = Stroke(width = 4.dp.toPx())
            )
            drawArc(
                color = if (isReady) ElectricCyan else SolarAmber,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = stringResource(R.string.btn_dash),
                tint = if (isReady) ElectricCyan else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = if (isReady) stringResource(R.string.btn_dash) else "${"%.1f".format(cooldownRemaining)}s",
                style = MaterialTheme.typography.labelSmall,
                color = if (isReady) TextPrimary else SolarAmber
            )
        }
    }
}

@Composable
private fun FireArcadeButton(
    primaryAccent: Color,
    onFireStateChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier
            .size(88.dp)
            .minimumInteractiveComponentSize()
            .testTag("fire_button")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onFireStateChanged(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.any { it.id == down.id && it.pressed }
                        if (!active) break
                        event.changes.forEach { if (it.id == down.id) it.consume() }
                    }
                    pressed = false
                    onFireStateChanged(false)
                }
            },
        shape = CircleShape,
        color = if (pressed) NeonCrimson.copy(alpha = 0.48f) else NeonCrimson.copy(alpha = 0.24f),
        border = BorderStroke(
            width = if (pressed) 3.dp else 2.dp,
            color = if (pressed) Color.White else NeonCrimson
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.GpsFixed,
                contentDescription = stringResource(R.string.btn_fire),
                tint = if (pressed) Color.White else primaryAccent,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.btn_fire),
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary
            )
        }
    }
}

@Suppress("DEPRECATION")
private fun triggerVibrationPulse(context: Context, durationMs: Long) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                vibrator?.vibrate(durationMs)
            }
        }
    } catch (_: Exception) {
    }
}
