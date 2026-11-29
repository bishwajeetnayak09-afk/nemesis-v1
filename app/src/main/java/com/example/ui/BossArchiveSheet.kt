package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BossBlueprint
import com.example.model.BuiltInBossPresets
import com.example.model.CoreShape
import com.example.model.MatchTelemetry
import com.example.ui.theme.CyberBorder
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberSurfaceElevated
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SolarAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ToxicEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BossArchiveSheet(
    savedBosses: List<BossBlueprint>,
    onSelectBoss: (BossBlueprint) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val allBosses = savedBosses + BuiltInBossPresets.presets

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CyberSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "BOSS ARCHIVE",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "${savedBosses.size} AI-Generated • ${BuiltInBossPresets.presets.size} Offline Presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_archive_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close boss archive",
                        tint = TextSecondary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(allBosses, key = { it.id }) { boss ->
                    ArchivedBossCard(
                        boss = boss,
                        onFight = { onSelectBoss(boss) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchivedBossCard(
    boss: BossBlueprint,
    onFight: () -> Unit
) {
    val primary = boss.primaryColor()
    val secondary = boss.secondaryColor()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CyberSurfaceElevated,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Mini Boss Geometry Emblem
            Canvas(modifier = Modifier.size(44.dp)) {
                val r = size.minDimension * 0.4f
                val cx = size.width * 0.5f
                val cy = size.height * 0.5f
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
                drawPath(path, color = primary.copy(alpha = 0.25f))
                drawPath(path, color = primary, style = Stroke(width = 3f))
                drawCircle(color = secondary, radius = r * 0.36f, center = androidx.compose.ui.geometry.Offset(cx, cy))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = boss.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (boss.isPreset) CyberBorder else ElectricCyan.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (boss.isPreset) "PRESET" else "GEMINI",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (boss.isPreset) TextSecondary else ElectricCyan,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = "${boss.element} • HP ${boss.maxHp} • SPD ${boss.moveSpeed.toInt()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondary
                )
                Text(
                    text = "Weakness: ${boss.weakness}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onFight,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("refight_boss_${boss.id}"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = ObsidianVoid
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Fight ${boss.name}",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "FIGHT",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TelemetryLogsSheet(
    logs: List<MatchTelemetry>,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CyberSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "COMBAT TELEMETRY LOGS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = ElectricCyan
                    )
                    Text(
                        text = "${logs.size} recent engagements recorded",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close telemetry logs",
                        tint = TextSecondary
                    )
                }
            }

            if (logs.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CyberSurfaceElevated,
                    border = BorderStroke(1.dp, CyberBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No combat telemetry recorded yet. Complete a match to log dash bias, firing accuracy, and range metrics.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(logs) { log ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CyberSurfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (log.victory) ToxicEmerald.copy(alpha = 0.5f) else NeonCrimson.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = log.bossName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = if (log.victory) "VICTORY" else "DEFEAT",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (log.victory) ToxicEmerald else NeonCrimson
                                    )
                                }
                                Text(
                                    text = "Dashes L/R: ${log.leftDashes}/${log.rightDashes} • Shots: ${log.totalShotsFired} (${log.accuracyPercent}% hit)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan
                                )
                                Text(
                                    text = "Range: ${log.rangeBandLabel} (${log.averageDistanceFromBoss.toInt()}u) • Hits Taken: ${log.damageTaken} • ${"%.1f".format(log.matchDurationSeconds)}s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
