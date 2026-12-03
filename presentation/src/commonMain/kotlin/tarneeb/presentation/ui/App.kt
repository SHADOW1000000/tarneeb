package tarneeb.presentation.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import tarneeb.presentation.AppScreen
import tarneeb.presentation.GameViewModel

/** Root of the app: home screen, then the game table. Hosted by androidApp and desktopApp. */
@Composable
fun App(viewModel: GameViewModel = remember { GameViewModel() }) {
    AppTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val ui by viewModel.ui.collectAsState()
            when (ui.screen) {
                AppScreen.HOME -> HomeScreen(
                    mode = ui.mode,
                    onSelectMode = viewModel::selectMode,
                    onPlay = { viewModel.startNewMatch() },
                )
                AppScreen.GAME -> GameScreen(
                    ui = ui,
                    onBid = viewModel::bid,
                    onPass = viewModel::pass,
                    onDouble = viewModel::double,
                    onRedouble = viewModel::redouble,
                    onDeclineDouble = viewModel::declineDouble,
                    onPlayCard = viewModel::play,
                    onNextRound = viewModel::nextRound,
                    onNewMatch = { viewModel.startNewMatch() },
                    onBack = viewModel::backToHome,
                )
            }
        }
    }
}
