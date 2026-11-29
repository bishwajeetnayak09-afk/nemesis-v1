package com.example.data

import android.util.Log
import com.example.model.AttackPatternType
import com.example.model.BossBlueprint
import com.example.model.BossGenerationResult
import com.example.model.BossSource
import com.example.model.CoreShape
import com.example.model.MatchTelemetry
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class NemesisAiRepository(
    private val archiveRepository: BossArchiveRepository
) {
    private val bossPhaseSchema = Schema.obj(
        properties = mapOf(
            "phaseNumber" to Schema.integer(description = "Phase index: 1 or 2"),
            "phaseTitle" to Schema.string(description = "Short dramatic 2-3 word sci-fi phase name"),
            "hpThresholdPercent" to Schema.integer(description = "100 for phase 1, 50 for phase 2"),
            "patterns" to Schema.array(
                items = Schema.enumeration(
                    values = AttackPatternType.entries.map { it.name },
                    description = "Attack pattern identifier"
                ),
                description = "2 or 3 distinct attack patterns active in this phase"
            ),
            "biasAngleDegrees" to Schema.double(
                description = "Aim lead bias in degrees (-45 to 45). Negative biases toward player's left; positive biases toward player's right."
            ),
            "fireRateMultiplier" to Schema.double(
                description = "Fire rate multiplier between 0.85 and 1.6"
            ),
            "projectileSpeedMultiplier" to Schema.double(
                description = "Projectile speed multiplier between 0.85 and 1.5"
            )
        )
    )

    private val bossBlueprintSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Unique futuristic boss designation, e.g., KRONOS-9 VORTEX"),
            "element" to Schema.string(description = "Single uppercase sci-fi element: PLASMA, CRYO, VOID, VOLT, or SOLAR"),
            "weakness" to Schema.string(description = "Concise tactical weakness tip for the player (max 10 words)"),
            "introTaunt" to Schema.string(
                description = "Short menacing robotic villain taunt (12-22 words) mocking the player's telemetry habits"
            ),
            "maxHp" to Schema.integer(description = "Boss HP between 1100 and 2600 scaled to player win streak"),
            "moveSpeed" to Schema.double(description = "Arena movement speed between 110 and 245"),
            "sizeMultiplier" to Schema.double(description = "Boss visual/hitbox scale between 0.85 and 1.35"),
            "primaryColorHex" to Schema.string(description = "Bright neon hex color like #FF2A5F or #FF6B00"),
            "secondaryColorHex" to Schema.string(description = "Contrasting neon hex color like #00F0FF or #00FF9D"),
            "coreShape" to Schema.enumeration(
                values = CoreShape.entries.map { it.name },
                description = "Geometric core silhouette"
            ),
            "shieldSegments" to Schema.integer(description = "Number of rotating outer shield segments (3 to 7)"),
            "attackPhases" to Schema.array(
                items = bossPhaseSchema,
                description = "Exactly 2 attack phases: Phase 1 (hpThresholdPercent=100) and Phase 2 (hpThresholdPercent=50)"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = bossBlueprintSchema
                temperature = 0.9f
            }
        )
    }

    suspend fun generateCounterBoss(
        lastTelemetry: MatchTelemetry?,
        winStreak: Int,
        recentBossNames: List<String>
    ): BossGenerationResult {
        val prompt = buildCounterPrompt(lastTelemetry, winStreak, recentBossNames)

        return try {
            val response = withTimeout(TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val jsonText = response.text
                ?: throw IllegalStateException("Gemini returned an empty response.")

            val parsedJson = JSONObject(jsonText)
            val blueprint = BossBlueprint.fromJson(parsedJson, isPreset = false)
            archiveRepository.saveGeneratedBoss(blueprint)
            TelemetryLogger.logBossGeneration(
                bossName = blueprint.name,
                source = BossSource.GEMINI_AI.name,
                detail = "element=${blueprint.element}, hp=${blueprint.maxHp}, winStreak=$winStreak"
            )
            BossGenerationResult(
                blueprint = blueprint,
                source = BossSource.GEMINI_AI,
                noticeMessage = null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini boss generation timed out after ${TIMEOUT_MS}ms", e)
            buildFallbackResult(
                lastBossId = lastTelemetry?.bossId,
                reason = "AI link timed out — deployed local tactical boss."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Gemini boss generation failed; activating fallback", e)
            val reason = classifyFallbackReason(e)
            buildFallbackResult(
                lastBossId = lastTelemetry?.bossId,
                reason = reason
            )
        }
    }

    private suspend fun buildFallbackResult(
        lastBossId: String?,
        reason: String
    ): BossGenerationResult {
        val (boss, fromArchive) = archiveRepository.pickFallbackBoss(excludeBossId = lastBossId)
        val source = if (fromArchive) BossSource.ARCHIVED_FALLBACK else BossSource.PRESET_FALLBACK
        TelemetryLogger.logBossGeneration(
            bossName = boss.name,
            source = source.name,
            detail = reason
        )
        return BossGenerationResult(
            blueprint = boss,
            source = source,
            noticeMessage = reason
        )
    }

    private fun classifyFallbackReason(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("429") || msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ->
                "Rate limit reached (429) — deployed offline Nemesis blueprint."
            msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("network", ignoreCase = true) ||
                msg.contains("UNAVAILABLE", ignoreCase = true) ->
                "Offline mode — deployed cached Nemesis blueprint."
            else ->
                "AI uplink unavailable (${e.localizedMessage ?: "error"}) — deployed fallback Nemesis."
        }
    }

    private fun buildCounterPrompt(
        lastTelemetry: MatchTelemetry?,
        winStreak: Int,
        recentBossNames: List<String>
    ): String {
        val telemetrySection = lastTelemetry?.toAiPromptSummary()
            ?: "First sortie of the session. No prior match telemetry yet — design a dramatic opening Nemesis guardian."

        val avoidNames = if (recentBossNames.isNotEmpty()) {
            "Do NOT reuse these recent boss names: ${recentBossNames.take(6).joinToString(", ")}."
        } else {
            ""
        }

        val targetHpMin = (1250 + winStreak * 140).coerceAtMost(2100)
        val targetHpMax = (1650 + winStreak * 180).coerceAtMost(2600)

        return """
            You are the AI Combat Architect for NEMESIS ARENA, a fast-paced 2D top-down sci-fi boss-fight game.
            Design ONE adaptive counter-boss blueprint in strict JSON matching the schema.

            PLAYER CONTEXT:
            - Current Win Streak: $winStreak
            - $telemetrySection
            - $avoidNames

            TACTICAL COUNTER-DESIGN RULES:
            1. If the player favored left dashes, set negative biasAngleDegrees (-18 to -38) in AIMED_BURST_BARRAGE and mock their left-dash habit in introTaunt. If they favored right dashes, set positive biasAngleDegrees (+18 to +38).
            2. If the player stayed at long range, include DASH_AND_SHOCKWAVE or high-speed AIMED_BURST_BARRAGE to close the gap. If they stayed close range, include SPIRAL_BULLET_HELL and ORBITAL_LASERS to zone them out.
            3. Scale maxHp between $targetHpMin and $targetHpMax based on their win streak.
            4. Provide exactly 2 attackPhases: Phase 1 (hpThresholdPercent=100) and Phase 2 (hpThresholdPercent=50, faster multipliers and deadlier patterns).
            5. Choose vibrant, high-contrast neon hex colors (#RRGGBB) on a dark obsidian arena background.
            6. Keep introTaunt punchy (12-22 words), spoken aloud by a villainous synthetic AI voice.
        """.trimIndent()
    }

    companion object {
        private const val TAG = "NemesisAiRepo"
        private const val MODEL_NAME = "gemini-3.5-flash-lite"
        private const val TIMEOUT_MS = 45_000L
    }
}
