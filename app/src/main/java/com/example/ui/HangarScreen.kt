package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PersistedProgress
import com.example.model.BuiltInBossPresets
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ToxicEmerald
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HangarScreen(
    progress: PersistedProgress,
    isGenerating: Boolean,
    onGenerateNextBoss: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenLogs: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "hangar_radar")
    val radarPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radar_angle"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Animated tactical radar & grid background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 72f
            var x = 0f
            while (x < size.width) {
                drawLine(Color(0xFF10172B), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color(0xFF10172B), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            val cx = size.width * 0.5f
            val cy = size.height * 0.36f
            val maxR = size.minDimension * 0.42f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ElectricCyan.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = maxR
                ),
                radius = maxR,
                center = Offset(cx, cy)
            )
            listOf(0.4f, 0.7f, 1.0f).forEach { factor ->
                drawCircle(
                    color = CyberBorder.copy(alpha = 0.45f),
                    radius = maxR * factor,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f)
                )
            }
            val rad = Math.toRadians(radarPhase.toDouble())
            drawLine(
                color = ElectricCyan.copy(alpha = 0.45f),
                start = Offset(cx, cy),
                end = Offset(
                    cx + (cos(rad) * maxR).toFloat(),
                    cy + (sin(rad) * maxR).toFloat()
                ),
                strokeWidth = 2.5f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.hangar_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.hangar_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                // Win Streak Badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CyberSurfaceElevated,
                    border = BorderStroke(1.5.dp, if (progress.winStreak > 0) SolarAmber else CyberBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocalFireDepartment,
                            contentDescription = "Win streak",
                            tint = if (progress.winStreak > 0) SolarAmber else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "STREAK",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "${progress.winStreak}",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (progress.winStreak > 0) SolarAmber else TextPrimary
                            )
                        }
                    }
                }
            }

            // Pilot Career Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatPillCard(
                    label = "BEST STREAK",
                    value = "${progress.bestWinStreak}",
                    accent = ElectricCyan,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    label = "VICTORIES",
                    value = "${progress.totalWins}/${progress.totalMatches}",
                    accent = ToxicEmerald,
                    modifier = Modifier.weight(1f)
                )
                StatPillCard(
                    label = "ARCHIVE",
                    value = "${progress.savedBosses.size + BuiltInBossPresets.presets.size}",
                    accent = NeonCrimson,
                    modifier = Modifier.weight(1f)
                )
            }

            // Adaptive AI Telemetry Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = CyberSurface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, CyberBorder)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Gemini AI Architect",
                            tint = ElectricCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "ADAPTIVE NEMESIS ARCHITECT",
                            style = MaterialTheme.typography.labelLarge,
                            color = ElectricCyan
                        )
                    }

                    val lastMatch = progress.telemetryLogs.firstOrNull()
                    if (lastMatch != null) {
                        Text(
                            text = "LAST SORTIE VS ${lastMatch.bossName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (lastMatch.victory) ToxicEmerald else NeonCrimson
                        )
                        Text(
                            text = "Telemetry queued for next AI boss: " +
                                "${lastMatch.leftDashes} left dashes, ${lastMatch.rightDashes} right dashes, " +
                                "${lastMatch.rangeBandLabel}, ${lastMatch.accuracyPercent}% bolt accuracy.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                    } else {
                        Text(
                            text = "NEURAL LINK STANDING BY",
                            style = MaterialTheme.typography.labelMedium,
                            color = SolarAmber
                        )
                        Text(
                            text = "Launch your first battle to stream dash bias, range preference, and firing cadence to the Gemini Nemesis Architect.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Controls Briefing Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = CyberSurface.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, CyberBorder.copy(alpha = 0.7f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "ARENA FLIGHT BRIEFING",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Text(
                        text = "LEFT ZONE: Virtual thumbstick for 360° thrusters",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "RIGHT ZONE: Hold FIRE for auto-locked bolts • Tap DASH for i-frames (1.5s CD)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = false))

            // Primary CTA: NEXT BOSS (AI GENERATE)
            Button(
                onClick = onGenerateNextBoss,
                enabled = !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("next_boss_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = ObsidianVoid,
                    disabledContainerColor = CyberSurfaceElevated,
                    disabledContentColor = ElectricCyan
                )
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = ElectricCyan,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "SYNTHESIZING NEMESIS...",
                        style = MaterialTheme.typography.labelLarge
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.btn_next_boss),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Secondary Row: BOSS ARCHIVE & TELEMETRY LOGS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenArchive,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("boss_archive_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, NeonCrimson),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderSpecial,
                        contentDescription = null,
                        tint = NeonCrimson,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_boss_archive),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenLogs,
                    enabled = !isGenerating,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("telemetry_logs_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, CyberBorder),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Analytics,
                        contentDescription = null,
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.btn_telemetry_logs),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Full-screen generation status overlay
        if (isGenerating) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CyberSurface,
                    border = BorderStroke(1.5.dp, ElectricCyan),
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 380.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = "Generating counter boss",
                            tint = ElectricCyan,
                            modifier = Modifier.size(36.dp)
                        )
                        CircularProgressIndicator(color = ElectricCyan)
                        Text(
                            text = "COMPILING COUNTER-BLUEPRINT",
                            style = MaterialTheme.typography.titleLarge,
                            color = ElectricCyan
                        )
                        Text(
                            text = "Gemini 3.5 Flash-Lite is analyzing your combat telemetry to forge a custom Nemesis...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPillCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CyberSurface,
        border = BorderStroke(1.dp, CyberBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1
            )
        }
    }
}
