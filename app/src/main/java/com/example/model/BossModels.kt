package com.example.model

import androidx.compose.ui.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AttackPatternType {
    SPIRAL_BULLET_HELL,
    AIMED_BURST_BARRAGE,
    DASH_AND_SHOCKWAVE,
    ORBITAL_LASERS;

    companion object {
        fun fromString(value: String): AttackPatternType {
            return entries.firstOrNull {
                it.name.equals(value.trim(), ignoreCase = true)
            } ?: SPIRAL_BULLET_HELL
        }
    }
}

enum class CoreShape {
    HEXAGON,
    OCTAGON,
    DIAMOND,
    TRIANGLE;

    companion object {
        fun fromString(value: String): CoreShape {
            return entries.firstOrNull {
                it.name.equals(value.trim(), ignoreCase = true)
            } ?: HEXAGON
        }
    }
}

enum class BossSource(val badgeLabel: String) {
    GEMINI_AI("GEMINI AI"),
    ARCHIVED_FALLBACK("ARCHIVE FALLBACK"),
    PRESET_FALLBACK("PRESET FALLBACK"),
    ARCHIVE_REMATCH("ARCHIVE REMATCH")
}

data class AttackPhaseBlueprint(
    val phaseNumber: Int,
    val phaseTitle: String,
    val hpThresholdPercent: Int,
    val patterns: List<AttackPatternType>,
    val biasAngleDegrees: Float,
    val fireRateMultiplier: Float,
    val projectileSpeedMultiplier: Float
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("phaseNumber", phaseNumber)
        put("phaseTitle", phaseTitle)
        put("hpThresholdPercent", hpThresholdPercent)
        put("patterns", JSONArray(patterns.map { it.name }))
        put("biasAngleDegrees", biasAngleDegrees.toDouble())
        put("fireRateMultiplier", fireRateMultiplier.toDouble())
        put("projectileSpeedMultiplier", projectileSpeedMultiplier.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject, defaultPhase: Int): AttackPhaseBlueprint {
            val patternsJson = json.optJSONArray("patterns")
            val parsedPatterns = buildList {
                if (patternsJson != null) {
                    for (i in 0 until patternsJson.length()) {
                        add(AttackPatternType.fromString(patternsJson.optString(i)))
                    }
                }
            }.ifEmpty {
                if (defaultPhase == 1) {
                    listOf(AttackPatternType.SPIRAL_BULLET_HELL, AttackPatternType.AIMED_BURST_BARRAGE)
                } else {
                    listOf(AttackPatternType.DASH_AND_SHOCKWAVE, AttackPatternType.ORBITAL_LASERS)
                }
            }

            return AttackPhaseBlueprint(
                phaseNumber = json.optInt("phaseNumber", defaultPhase).coerceIn(1, 2),
                phaseTitle = json.optString(
                    "phaseTitle",
                    if (defaultPhase == 1) "CALIBRATION ASSAULT" else "OVERDRIVE PROTOCOL"
                ).ifBlank { "OVERDRIVE PROTOCOL" },
                hpThresholdPercent = json.optInt(
                    "hpThresholdPercent",
                    if (defaultPhase == 1) 100 else 50
                ).coerceIn(15, 100),
                patterns = parsedPatterns,
                biasAngleDegrees = json.optDouble("biasAngleDegrees", 0.0)
                    .toFloat()
                    .coerceIn(-45f, 45f),
                fireRateMultiplier = json.optDouble("fireRateMultiplier", 1.0)
                    .toFloat()
                    .coerceIn(0.75f, 1.75f),
                projectileSpeedMultiplier = json.optDouble("projectileSpeedMultiplier", 1.0)
                    .toFloat()
                    .coerceIn(0.75f, 1.65f)
            )
        }
    }
}

data class BossBlueprint(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val element: String,
    val weakness: String,
    val introTaunt: String,
    val maxHp: Int,
    val moveSpeed: Float,
    val sizeMultiplier: Float,
    val primaryColorHex: String,
    val secondaryColorHex: String,
    val coreShape: CoreShape,
    val shieldSegments: Int,
    val attackPhases: List<AttackPhaseBlueprint>,
    val isPreset: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis()
) {
    fun primaryColor(): Color = parseNeonHex(primaryColorHex, Color(0xFFFF2A5F))
    fun secondaryColor(): Color = parseNeonHex(secondaryColorHex, Color(0xFF00F0FF))

    fun phaseForHpRatio(hpRatio: Float): AttackPhaseBlueprint {
        val sorted = attackPhases.sortedBy { it.phaseNumber }
        val phase2 = sorted.getOrNull(1)
        if (phase2 != null && hpRatio * 100f <= phase2.hpThresholdPercent) {
            return phase2
        }
        return sorted.first()
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("element", element)
        put("weakness", weakness)
        put("introTaunt", introTaunt)
        put("maxHp", maxHp)
        put("moveSpeed", moveSpeed.toDouble())
        put("sizeMultiplier", sizeMultiplier.toDouble())
        put("primaryColorHex", primaryColorHex)
        put("secondaryColorHex", secondaryColorHex)
        put("coreShape", coreShape.name)
        put("shieldSegments", shieldSegments)
        put("attackPhases", JSONArray(attackPhases.map { it.toJson() }))
        put("isPreset", isPreset)
        put("createdAtEpochMs", createdAtEpochMs)
    }

    companion object {
        fun fromJson(json: JSONObject, isPreset: Boolean = json.optBoolean("isPreset", false)): BossBlueprint {
            val phasesJson = json.optJSONArray("attackPhases")
            val phases = buildList {
                if (phasesJson != null) {
                    for (i in 0 until phasesJson.length()) {
                        val obj = phasesJson.optJSONObject(i)
                        if (obj != null) {
                            add(AttackPhaseBlueprint.fromJson(obj, i + 1))
                        }
                    }
                }
            }.let { list ->
                when {
                    list.size >= 2 -> list.take(2)
                    list.size == 1 -> listOf(
                        list.first(),
                        AttackPhaseBlueprint(
                            phaseNumber = 2,
                            phaseTitle = "NEURAL OVERDRIVE",
                            hpThresholdPercent = 50,
                            patterns = listOf(
                                AttackPatternType.DASH_AND_SHOCKWAVE,
                                AttackPatternType.ORBITAL_LASERS,
                                AttackPatternType.AIMED_BURST_BARRAGE
                            ),
                            biasAngleDegrees = list.first().biasAngleDegrees,
                            fireRateMultiplier = (list.first().fireRateMultiplier * 1.25f).coerceAtMost(1.7f),
                            projectileSpeedMultiplier = (list.first().projectileSpeedMultiplier * 1.2f).coerceAtMost(1.6f)
                        )
                    )
                    else -> BuiltInBossPresets.presets.first().attackPhases
                }
            }

            return BossBlueprint(
                id = json.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = json.optString("name", "NEMESIS UNIT-X").uppercase().take(28),
                element = json.optString("element", "PLASMA").uppercase().take(16),
                weakness = json.optString("weakness", "High-velocity flank shots during recharge")
                    .ifBlank { "Core exposed during dash recovery" },
                introTaunt = json.optString(
                    "introTaunt",
                    "Telemetry locked. Your evasion patterns are already obsolete, pilot."
                ).ifBlank { "Target acquired. Initiating termination sequence." },
                maxHp = json.optInt("maxHp", 1500).coerceIn(900, 3200),
                moveSpeed = json.optDouble("moveSpeed", 155.0).toFloat().coerceIn(90f, 290f),
                sizeMultiplier = json.optDouble("sizeMultiplier", 1.05).toFloat().coerceIn(0.8f, 1.45f),
                primaryColorHex = normalizeHex(json.optString("primaryColorHex", "#FF2A5F"), "#FF2A5F"),
                secondaryColorHex = normalizeHex(json.optString("secondaryColorHex", "#00F0FF"), "#00F0FF"),
                coreShape = CoreShape.fromString(json.optString("coreShape", "HEXAGON")),
                shieldSegments = json.optInt("shieldSegments", 4).coerceIn(2, 8),
                attackPhases = phases,
                isPreset = isPreset,
                createdAtEpochMs = json.optLong("createdAtEpochMs", System.currentTimeMillis())
            )
        }

        private fun normalizeHex(raw: String, fallback: String): String {
            val cleaned = raw.trim().let { if (it.startsWith("#")) it else "#$it" }
            return if (cleaned.matches(Regex("^#[0-9A-Fa-f]{6}$"))) {
                cleaned.uppercase()
            } else {
                fallback
            }
        }

        fun parseNeonHex(hex: String, fallback: Color): Color {
            return try {
                val clean = hex.removePrefix("#").trim()
                if (clean.length == 6) {
                    val rgb = clean.toLong(16)
                    Color((0xFF000000L or rgb).toInt())
                } else {
                    fallback
                }
            } catch (_: Exception) {
                fallback
            }
        }
    }
}

object BuiltInBossPresets {
    val presets: List<BossBlueprint> = listOf(
        BossBlueprint(
            id = "preset_vortex_sylph",
            name = "VORTEX-01 SYLPH",
            element = "PLASMA",
            weakness = "Close-range burst fire between spiral cycles",
            introTaunt = "Scanning hull vectors. Do try to keep up with my plasma spiral, pilot.",
            maxHp = 1350,
            moveSpeed = 145f,
            sizeMultiplier = 1.0f,
            primaryColorHex = "#FF2A5F",
            secondaryColorHex = "#00F0FF",
            coreShape = CoreShape.HEXAGON,
            shieldSegments = 4,
            isPreset = true,
            createdAtEpochMs = 1L,
            attackPhases = listOf(
                AttackPhaseBlueprint(
                    phaseNumber = 1,
                    phaseTitle = "HARMONIC VORTEX",
                    hpThresholdPercent = 100,
                    patterns = listOf(
                        AttackPatternType.SPIRAL_BULLET_HELL,
                        AttackPatternType.AIMED_BURST_BARRAGE
                    ),
                    biasAngleDegrees = -14f,
                    fireRateMultiplier = 1.0f,
                    projectileSpeedMultiplier = 1.0f
                ),
                AttackPhaseBlueprint(
                    phaseNumber = 2,
                    phaseTitle = "SUPERNOVA COLLAPSE",
                    hpThresholdPercent = 50,
                    patterns = listOf(
                        AttackPatternType.SPIRAL_BULLET_HELL,
                        AttackPatternType.DASH_AND_SHOCKWAVE,
                        AttackPatternType.AIMED_BURST_BARRAGE
                    ),
                    biasAngleDegrees = 18f,
                    fireRateMultiplier = 1.25f,
                    projectileSpeedMultiplier = 1.2f
                )
            )
        ),
        BossBlueprint(
            id = "preset_pyroclast_titan",
            name = "PYROCLAST TITAN",
            element = "SOLAR",
            weakness = "Dash through shockwave rings during overheat recovery",
            introTaunt = "Armor plates superheated. Stand still for one second and become ash.",
            maxHp = 1750,
            moveSpeed = 125f,
            sizeMultiplier = 1.28f,
            primaryColorHex = "#FF6B00",
            secondaryColorHex = "#FFB800",
            coreShape = CoreShape.OCTAGON,
            shieldSegments = 6,
            isPreset = true,
            createdAtEpochMs = 2L,
            attackPhases = listOf(
                AttackPhaseBlueprint(
                    phaseNumber = 1,
                    phaseTitle = "THERMAL SURGE",
                    hpThresholdPercent = 100,
                    patterns = listOf(
                        AttackPatternType.DASH_AND_SHOCKWAVE,
                        AttackPatternType.AIMED_BURST_BARRAGE
                    ),
                    biasAngleDegrees = 12f,
                    fireRateMultiplier = 0.95f,
                    projectileSpeedMultiplier = 1.1f
                ),
                AttackPhaseBlueprint(
                    phaseNumber = 2,
                    phaseTitle = "CORE MELTDOWN",
                    hpThresholdPercent = 50,
                    patterns = listOf(
                        AttackPatternType.DASH_AND_SHOCKWAVE,
                        AttackPatternType.ORBITAL_LASERS,
                        AttackPatternType.SPIRAL_BULLET_HELL
                    ),
                    biasAngleDegrees = -22f,
                    fireRateMultiplier = 1.2f,
                    projectileSpeedMultiplier = 1.25f
                )
            )
        ),
        BossBlueprint(
            id = "preset_cryo_wraith",
            name = "CRYO-WRAITH ZERO",
            element = "VOID",
            weakness = "Continuous strafing against sweeping orbital beams",
            introTaunt = "Your dash cadence is predictable. Let us see you outrun four orbital beams.",
            maxHp = 1500,
            moveSpeed = 175f,
            sizeMultiplier = 0.92f,
            primaryColorHex = "#A855F7",
            secondaryColorHex = "#00FF9D",
            coreShape = CoreShape.DIAMOND,
            shieldSegments = 5,
            isPreset = true,
            createdAtEpochMs = 3L,
            attackPhases = listOf(
                AttackPhaseBlueprint(
                    phaseNumber = 1,
                    phaseTitle = "QUANTUM LATTICE",
                    hpThresholdPercent = 100,
                    patterns = listOf(
                        AttackPatternType.ORBITAL_LASERS,
                        AttackPatternType.AIMED_BURST_BARRAGE
                    ),
                    biasAngleDegrees = -20f,
                    fireRateMultiplier = 1.05f,
                    projectileSpeedMultiplier = 1.15f
                ),
                AttackPhaseBlueprint(
                    phaseNumber = 2,
                    phaseTitle = "ABSOLUTE ZERO",
                    hpThresholdPercent = 50,
                    patterns = listOf(
                        AttackPatternType.ORBITAL_LASERS,
                        AttackPatternType.SPIRAL_BULLET_HELL,
                        AttackPatternType.DASH_AND_SHOCKWAVE
                    ),
                    biasAngleDegrees = 24f,
                    fireRateMultiplier = 1.35f,
                    projectileSpeedMultiplier = 1.3f
                )
            )
        )
    )
}
