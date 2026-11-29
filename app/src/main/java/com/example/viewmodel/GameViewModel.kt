package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BossArchiveRepository
import com.example.data.NemesisAiRepository
import com.example.data.PersistedProgress
import com.example.model.BossBlueprint
import com.example.model.BossGenerationResult
import com.example.model.BossSource
import com.example.model.MatchTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ArenaScreenState {
    data object Hangar : ArenaScreenState
    data object Generating : ArenaScreenState
    data class PreFightIntro(val result: BossGenerationResult) : ArenaScreenState
    data class Combat(
        val result: BossGenerationResult,
        val matchInstanceId: Long = System.currentTimeMillis()
    ) : ArenaScreenState

    data class PostMatch(
        val result: BossGenerationResult,
        val telemetry: MatchTelemetry,
        val updatedStreak: Int
    ) : ArenaScreenState
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val archiveRepository = BossArchiveRepository(application.applicationContext)
    private val aiRepository = NemesisAiRepository(archiveRepository)

    val progress: StateFlow<PersistedProgress> = archiveRepository.progressFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PersistedProgress()
    )

    private val _screenState = MutableStateFlow<ArenaScreenState>(ArenaScreenState.Hangar)
    val screenState: StateFlow<ArenaScreenState> = _screenState.asStateFlow()

    fun generateNextBoss() {
        if (_screenState.value is ArenaScreenState.Generating) return
        _screenState.value = ArenaScreenState.Generating

        viewModelScope.launch {
            val snapshot = archiveRepository.getProgressSnapshot()
            val lastTelemetry = snapshot.telemetryLogs.firstOrNull()
            val recentNames = snapshot.savedBosses.map { it.name }

            val generationResult = aiRepository.generateCounterBoss(
                lastTelemetry = lastTelemetry,
                winStreak = snapshot.winStreak,
                recentBossNames = recentNames
            )
            _screenState.value = ArenaScreenState.PreFightIntro(generationResult)
        }
    }

    fun launchArchivedBoss(boss: BossBlueprint) {
        val result = BossGenerationResult(
            blueprint = boss,
            source = if (boss.isPreset) BossSource.PRESET_FALLBACK else BossSource.ARCHIVE_REMATCH,
            noticeMessage = null
        )
        _screenState.value = ArenaScreenState.PreFightIntro(result)
    }

    fun startCombat() {
        val current = _screenState.value
        if (current is ArenaScreenState.PreFightIntro) {
            _screenState.value = ArenaScreenState.Combat(
                result = current.result,
                matchInstanceId = System.currentTimeMillis()
            )
        }
    }

    fun onMatchFinished(telemetry: MatchTelemetry) {
        val current = _screenState.value
        val result = when (current) {
            is ArenaScreenState.Combat -> current.result
            is ArenaScreenState.PreFightIntro -> current.result
            else -> return
        }

        viewModelScope.launch {
            archiveRepository.recordMatchTelemetry(telemetry)
            val updated = archiveRepository.getProgressSnapshot()
            _screenState.value = ArenaScreenState.PostMatch(
                result = result,
                telemetry = telemetry,
                updatedStreak = updated.winStreak
            )
        }
    }

    fun retryCurrentBoss() {
        val current = _screenState.value
        val result = when (current) {
            is ArenaScreenState.PostMatch -> current.result
            is ArenaScreenState.Combat -> current.result
            else -> return
        }
        _screenState.value = ArenaScreenState.Combat(
            result = result,
            matchInstanceId = System.currentTimeMillis()
        )
    }

    fun returnToHangar() {
        _screenState.value = ArenaScreenState.Hangar
    }
}
