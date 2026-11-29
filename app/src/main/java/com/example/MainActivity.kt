package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.firebase.configureAppCheck
import com.example.ui.ArenaScreen
import com.example.ui.BossArchiveSheet
import com.example.ui.HangarScreen
import com.example.ui.PostMatchModal
import com.example.ui.PreFightIntroOverlay
import com.example.ui.TelemetryLogsSheet
import com.example.ui.theme.NemesisArenaTheme
import com.example.ui.theme.ObsidianVoid
import com.example.viewmodel.ArenaScreenState
import com.example.viewmodel.GameViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Required: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            NemesisArenaTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ObsidianVoid
                ) {
                    NemesisArenaApp()
                }
            }
        }
    }
}

@Composable
fun NemesisArenaApp(
    gameViewModel: GameViewModel = viewModel()
) {
    val screenState by gameViewModel.screenState.collectAsStateWithLifecycle()
    val progress by gameViewModel.progress.collectAsStateWithLifecycle()

    var showArchiveSheet by remember { mutableStateOf(false) }
    var showLogsSheet by remember { mutableStateOf(false) }

    when (val state = screenState) {
        is ArenaScreenState.Hangar,
        is ArenaScreenState.Generating -> {
            HangarScreen(
                progress = progress,
                isGenerating = state is ArenaScreenState.Generating,
                onGenerateNextBoss = { gameViewModel.generateNextBoss() },
                onOpenArchive = { showArchiveSheet = true },
                onOpenLogs = { showLogsSheet = true }
            )

            if (showArchiveSheet) {
                BossArchiveSheet(
                    savedBosses = progress.savedBosses,
                    onSelectBoss = { boss ->
                        showArchiveSheet = false
                        gameViewModel.launchArchivedBoss(boss)
                    },
                    onDismiss = { showArchiveSheet = false }
                )
            }

            if (showLogsSheet) {
                TelemetryLogsSheet(
                    logs = progress.telemetryLogs,
                    onDismiss = { showLogsSheet = false }
                )
            }
        }

        is ArenaScreenState.PreFightIntro -> {
            PreFightIntroOverlay(
                result = state.result,
                onIntroComplete = { gameViewModel.startCombat() },
                onAbortToHangar = { gameViewModel.returnToHangar() }
            )
        }

        is ArenaScreenState.Combat -> {
            ArenaScreen(
                result = state.result,
                matchInstanceId = state.matchInstanceId,
                onMatchFinished = { telemetry ->
                    gameViewModel.onMatchFinished(telemetry)
                },
                onExitToHangar = { gameViewModel.returnToHangar() }
            )
        }

        is ArenaScreenState.PostMatch -> {
            PostMatchModal(
                result = state.result,
                telemetry = state.telemetry,
                updatedStreak = state.updatedStreak,
                onGenerateNextNemesis = { gameViewModel.generateNextBoss() },
                onRetryBoss = { gameViewModel.retryCurrentBoss() },
                onReturnToHangar = { gameViewModel.returnToHangar() }
            )
        }
    }
}
