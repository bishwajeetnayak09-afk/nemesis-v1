package com.example.ui

import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BossGenerationResult
import com.example.model.CoreShape
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAG = "PreFightIntro"

@Composable
fun PreFightIntroOverlay(
    result: BossGenerationResult,
    onIntroComplete: () -> Unit,
    onAbortToHangar: () -> Unit
) {
    BackHandler { onAbortToHangar() }

    val boss = result.blueprint
    val primary = boss.primaryColor()
    val secondary = boss.secondaryColor()
    val context = LocalContext.current

    var typedCount by remember(boss.id) { mutableIntStateOf(0) }
    var countdownNumber by remember(boss.id) { mutableStateOf<Int?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    // Robotic Villain TextToSpeech (pitch 0.85f)
    val ttsRef = remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                engine?.setPitch(0.85f)
                engine?.setSpeechRate(1.02f)
                ttsReady = true
            } else {
                Log.w(TAG, "TextToSpeech initialization returned status=$status")
            }
        }
        ttsRef.value = engine

        onDispose {
            try {
                engine.stop()
                engine.shutdown()
            } catch (_: Exception) {
            }
            ttsRef.value = null
        }
    }

    LaunchedEffect(ttsReady, boss.id, boss.introTaunt) {
        if (ttsReady) {
            try {
                ttsRef.value?.speak(
                    boss.introTaunt,
                    TextToSpeech.QUEUE_FLUSH,
                    null,
                    "nemesis_taunt_${boss.id}"
                )
            } catch (e: Exception) {
                Log.w(TAG, "TTS speak failed", e)
            }
        }
    }

    // Typewriter + 3-2-1 countdown sequence
    LaunchedEffect(boss.id) {
        typedCount = 0
        countdownNumber = null
        val totalChars = boss.introTaunt.length
        for (i in 1..totalChars) {
            typedCount = i
            delay(26L)
        }
        delay(550L)
        for (tick in 3 downTo 1) {
            countdownNumber = tick
            delay(750L)
        }
        ttsRef.value?.stop()
        onIntroComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Optional Fallback Notice Banner (Offline / 429 transparency)
            if (!result.noticeMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SolarAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, SolarAmber),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Fallback active",
                            tint = SolarAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = result.noticeMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarAmber
                        )
                    }
                }
            }

            // Boss Source & Element Pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = primary.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, primary)
                ) {
                    Text(
                        text = boss.element,
                        style = MaterialTheme.typography.labelMedium,
                        color = primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CyberSurfaceElevated,
                    border = BorderStroke(1.dp, CyberBorder)
                ) {
                    Text(
                        text = result.source.badgeLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            // Boss Core Geometry Preview
            Canvas(modifier = Modifier.size(110.dp)) {
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
                val r = size.minDimension * 0.34f
                val sides = when (boss.coreShape) {
                    CoreShape.TRIANGLE -> 3
                    CoreShape.DIAMOND -> 4
                    CoreShape.HEXAGON -> 6
                    CoreShape.OCTAGON -> 8
                }
                val path = Path()
                for (i in 0 until sides) {
                    val a = -PI.toFloat() / 2f + i * (2f * PI.toFloat() / sides)
                    val x = cx + cos(a) * r
                    val y = cy + sin(a) * r
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
                drawCircle(
                    color = primary.copy(alpha = 0.2f),
                    radius = r * 1.45f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = secondary,
                    radius = r * 1.25f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3f)
                )
                drawPath(path, color = primary.copy(alpha = 0.35f))
                drawPath(path, color = primary, style = Stroke(width = 4.5f))
                drawCircle(color = Color.White, radius = r * 0.25f, center = Offset(cx, cy))
            }

            // Boss Name
            Text(
                text = boss.name,
                style = MaterialTheme.typography.displayLarge,
                color = primary,
                textAlign = TextAlign.Center
            )

            // Boss Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IntroStatTile("MAX HP", "${boss.maxHp}", primary, Modifier.weight(1f))
                IntroStatTile("SPEED", "${boss.moveSpeed.toInt()}", secondary, Modifier.weight(1f))
                IntroStatTile("SCALE", "${"%.2f".format(boss.sizeMultiplier)}x", ElectricCyan, Modifier.weight(1f))
            }

            // Weakness Callout
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = CyberSurface,
                border = BorderStroke(1.dp, secondary.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "DETECTED WEAKNESS",
                        style = MaterialTheme.typography.labelSmall,
                        color = secondary
                    )
                    Text(
                        text = boss.weakness,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
            }

            // Typewriter Boss Taunt
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CyberSurfaceElevated,
                border = BorderStroke(1.dp, primary.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RecordVoiceOver,
                            contentDescription = "Boss transmission",
                            tint = primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "INCOMING TRANSMISSION",
                            style = MaterialTheme.typography.labelSmall,
                            color = primary
                        )
                    }
                    Text(
                        text = "\"${boss.introTaunt.take(typedCount)}\"",
                        style = MaterialTheme.typography.bodyLarge,
                        fontStyle = FontStyle.Italic,
                        color = TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 3-2-1 Countdown Display
            Box(
                modifier = Modifier.height(64.dp),
                contentAlignment = Alignment.Center
            ) {
                this@Column.AnimatedVisibility(
                    visible = countdownNumber != null,
                    enter = fadeIn() + scaleIn()
                ) {
                    Text(
                        text = "ENGAGING IN ${countdownNumber ?: ""}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ElectricCyan
                    )
                }
            }

            // Action Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        ttsRef.value?.stop()
                        onAbortToHangar()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("intro_abort_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CyberBorder)
                ) {
                    Text(
                        text = "ABORT",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                }

                Button(
                    onClick = {
                        ttsRef.value?.stop()
                        onIntroComplete()
                    },
                    modifier = Modifier
                        .weight(1.6f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("engage_now_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianVoid
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_engage_now),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CyberSurface,
        border = BorderStroke(1.dp, CyberBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent
            )
        }
    }
}
