package com.example.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BossBlueprint
import com.example.model.BuiltInBossPresets
import com.example.model.MatchTelemetry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.nemesisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nemesis_arena_store"
)

data class PersistedProgress(
    val winStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val totalWins: Int = 0,
    val totalMatches: Int = 0,
    val savedBosses: List<BossBlueprint> = emptyList(),
    val telemetryLogs: List<MatchTelemetry> = emptyList()
)

class BossArchiveRepository(private val context: Context) {

    private object Keys {
        val WIN_STREAK = intPreferencesKey("win_streak")
        val BEST_WIN_STREAK = intPreferencesKey("best_win_streak")
        val TOTAL_WINS = intPreferencesKey("total_wins")
        val TOTAL_MATCHES = intPreferencesKey("total_matches")
        val SAVED_BOSSES_JSON = stringPreferencesKey("saved_bosses_json")
        val TELEMETRY_LOGS_JSON = stringPreferencesKey("telemetry_logs_json")
    }

    val progressFlow: Flow<PersistedProgress> = context.nemesisDataStore.data.map { prefs ->
        PersistedProgress(
            winStreak = prefs[Keys.WIN_STREAK] ?: 0,
            bestWinStreak = prefs[Keys.BEST_WIN_STREAK] ?: 0,
            totalWins = prefs[Keys.TOTAL_WINS] ?: 0,
            totalMatches = prefs[Keys.TOTAL_MATCHES] ?: 0,
            savedBosses = parseBosses(prefs[Keys.SAVED_BOSSES_JSON]),
            telemetryLogs = parseTelemetryLogs(prefs[Keys.TELEMETRY_LOGS_JSON])
        )
    }

    suspend fun getProgressSnapshot(): PersistedProgress = progressFlow.first()

    suspend fun saveGeneratedBoss(boss: BossBlueprint) {
        if (boss.isPreset) return
        context.nemesisDataStore.edit { prefs ->
            val current = parseBosses(prefs[Keys.SAVED_BOSSES_JSON])
            val updated = (listOf(boss) + current.filterNot { it.id == boss.id || it.name == boss.name })
                .take(MAX_SAVED_BOSSES)
            prefs[Keys.SAVED_BOSSES_JSON] = JSONArray(updated.map { it.toJson() }).toString()
        }
    }

    suspend fun recordMatchTelemetry(telemetry: MatchTelemetry) {
        TelemetryLogger.logMatch(telemetry)
        context.nemesisDataStore.edit { prefs ->
            val prevStreak = prefs[Keys.WIN_STREAK] ?: 0
            val newStreak = if (telemetry.victory) prevStreak + 1 else 0
            val prevBest = prefs[Keys.BEST_WIN_STREAK] ?: 0
            val prevWins = prefs[Keys.TOTAL_WINS] ?: 0
            val prevMatches = prefs[Keys.TOTAL_MATCHES] ?: 0

            prefs[Keys.WIN_STREAK] = newStreak
            prefs[Keys.BEST_WIN_STREAK] = maxOf(prevBest, newStreak)
            prefs[Keys.TOTAL_WINS] = if (telemetry.victory) prevWins + 1 else prevWins
            prefs[Keys.TOTAL_MATCHES] = prevMatches + 1

            val currentLogs = parseTelemetryLogs(prefs[Keys.TELEMETRY_LOGS_JSON])
            val updatedLogs = (listOf(telemetry) + currentLogs).take(MAX_TELEMETRY_LOGS)
            prefs[Keys.TELEMETRY_LOGS_JSON] = JSONArray(updatedLogs.map { it.toJson() }).toString()
        }
    }

    suspend fun pickFallbackBoss(excludeBossId: String? = null): Pair<BossBlueprint, Boolean> {
        val snapshot = getProgressSnapshot()
        val savedPool = snapshot.savedBosses.filterNot { it.id == excludeBossId }
        if (savedPool.isNotEmpty()) {
            return savedPool.random() to true
        }
        val presetPool = BuiltInBossPresets.presets.filterNot { it.id == excludeBossId }
        val chosen = (presetPool.ifEmpty { BuiltInBossPresets.presets }).random()
        return chosen to false
    }

    private fun parseBosses(raw: String?): List<BossBlueprint> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i)
                    if (obj != null) {
                        add(BossBlueprint.fromJson(obj, isPreset = false))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse saved bosses JSON", e)
            emptyList()
        }
    }

    private fun parseTelemetryLogs(raw: String?): List<MatchTelemetry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i)
                    if (obj != null) {
                        add(MatchTelemetry.fromJson(obj))
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse telemetry logs JSON", e)
            emptyList()
        }
    }

    companion object {
        private const val TAG = "BossArchiveRepo"
        private const val MAX_SAVED_BOSSES = 24
        private const val MAX_TELEMETRY_LOGS = 20
    }
}

object TelemetryLogger {
    private const val TAG = "NemesisTelemetry"

    fun logMatch(telemetry: MatchTelemetry) {
        Log.i(
            TAG,
            "MATCH_RECORDED | boss=${telemetry.bossName} | victory=${telemetry.victory} | " +
                "leftDashes=${telemetry.leftDashes} | rightDashes=${telemetry.rightDashes} | " +
                "shots=${telemetry.totalShotsFired} | hits=${telemetry.shotsHit} | " +
                "accuracy=${telemetry.accuracyPercent}% | avgDist=${"%.1f".format(telemetry.averageDistanceFromBoss)} | " +
                "damageTaken=${telemetry.damageTaken} | duration=${"%.1f".format(telemetry.matchDurationSeconds)}s"
        )
    }

    fun logBossGeneration(bossName: String, source: String, detail: String) {
        Log.i(TAG, "BOSS_DEPLOYED | name=$bossName | source=$source | detail=$detail")
    }
}
