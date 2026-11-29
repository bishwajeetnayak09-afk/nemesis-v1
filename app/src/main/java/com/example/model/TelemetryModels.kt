package com.example.model

import org.json.JSONObject
import kotlin.math.roundToInt

data class MatchTelemetry(
    val bossId: String,
    val bossName: String,
    val leftDashes: Int,
    val rightDashes: Int,
    val totalShotsFired: Int,
    val shotsHit: Int,
    val averageDistanceFromBoss: Float,
    val damageTaken: Int,
    val matchDurationSeconds: Float,
    val victory: Boolean,
    val timestampEpochMs: Long = System.currentTimeMillis()
) {
    val accuracyPercent: Int
        get() = if (totalShotsFired > 0) {
            ((shotsHit.toFloat() / totalShotsFired.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
        } else {
            0
        }

    val rangeBandLabel: String
        get() = when {
            averageDistanceFromBoss < 240f -> "close range"
            averageDistanceFromBoss < 430f -> "mid range"
            else -> "long range"
        }

    fun toAiPromptSummary(): String {
        val dashBias = when {
            leftDashes > rightDashes + 2 -> "strongly favors dashing LEFT ($leftDashes left vs $rightDashes right)"
            rightDashes > leftDashes + 2 -> "strongly favors dashing RIGHT ($rightDashes right vs $leftDashes left)"
            else -> "dashes evenly ($leftDashes left vs $rightDashes right)"
        }
        return buildString {
            append("Previous match against '$bossName': ")
            append("outcome=${if (victory) "VICTORY" else "DEFEAT"}, ")
            append("player dashed left $leftDashes times and right $rightDashes times ($dashBias), ")
            append("fired $totalShotsFired energy bolts (${accuracyPercent}% accuracy), ")
            append("stayed at $rangeBandLabel (${averageDistanceFromBoss.roundToInt()} arena units avg distance), ")
            append("took $damageTaken hits, ")
            append("fight lasted ${"%.1f".format(matchDurationSeconds)}s.")
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("bossId", bossId)
        put("bossName", bossName)
        put("leftDashes", leftDashes)
        put("rightDashes", rightDashes)
        put("totalShotsFired", totalShotsFired)
        put("shotsHit", shotsHit)
        put("averageDistanceFromBoss", averageDistanceFromBoss.toDouble())
        put("damageTaken", damageTaken)
        put("matchDurationSeconds", matchDurationSeconds.toDouble())
        put("victory", victory)
        put("timestampEpochMs", timestampEpochMs)
    }

    companion object {
        fun fromJson(json: JSONObject): MatchTelemetry {
            return MatchTelemetry(
                bossId = json.optString("bossId", ""),
                bossName = json.optString("bossName", "UNKNOWN"),
                leftDashes = json.optInt("leftDashes", 0),
                rightDashes = json.optInt("rightDashes", 0),
                totalShotsFired = json.optInt("totalShotsFired", 0),
                shotsHit = json.optInt("shotsHit", 0),
                averageDistanceFromBoss = json.optDouble("averageDistanceFromBoss", 320.0).toFloat(),
                damageTaken = json.optInt("damageTaken", 0),
                matchDurationSeconds = json.optDouble("matchDurationSeconds", 0.0).toFloat(),
                victory = json.optBoolean("victory", false),
                timestampEpochMs = json.optLong("timestampEpochMs", System.currentTimeMillis())
            )
        }
    }
}

data class BossGenerationResult(
    val blueprint: BossBlueprint,
    val source: BossSource,
    val noticeMessage: String? = null
)
