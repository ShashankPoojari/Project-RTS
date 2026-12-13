package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.ui.AppScreen
import com.example.game.ui.GameViewModel
import com.example.game.ui.battle.BattlefieldScreen
import com.example.game.ui.screens.ChallengeSelectScreen
import com.example.game.ui.screens.MainMenuScreen
import com.example.game.ui.screens.MatchSummaryScreen
import com.example.game.ui.screens.SaveLoadScreen
import com.example.game.ui.screens.SettingsScreen
import com.example.game.ui.screens.SkirmishSetupScreen
import com.example.game.ui.screens.SplashScreen
import com.example.ui.theme.PrivateCommandTheme

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PrivateCommandTheme {
                PrivateCommandApp(viewModel = gameViewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        gameViewModel.onAppPaused()
    }

    override fun onResume() {
        super.onResume()
        gameViewModel.onAppResumed()
    }
}

@Composable
fun PrivateCommandApp(viewModel: GameViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when (uiState.screen) {
        AppScreen.SPLASH -> SplashScreen(onSkip = { viewModel.navigateTo(AppScreen.MAIN_MENU) })
        AppScreen.MAIN_MENU -> MainMenuScreen(uiState = uiState, viewModel = viewModel)
        AppScreen.SKIRMISH_SETUP -> SkirmishSetupScreen(uiState = uiState, viewModel = viewModel)
        AppScreen.CHALLENGES -> ChallengeSelectScreen(uiState = uiState, viewModel = viewModel)
        AppScreen.SETTINGS -> SettingsScreen(uiState = uiState, viewModel = viewModel)
        AppScreen.SAVE_LOAD -> SaveLoadScreen(uiState = uiState, viewModel = viewModel)
        AppScreen.BATTLEFIELD -> BattlefieldScreen(viewModel = viewModel, uiState = uiState)
        AppScreen.MATCH_SUMMARY -> MatchSummaryScreen(uiState = uiState, viewModel = viewModel)
    }
}
