package tarneeb.presentation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import tarneeb.presentation.AppScreen
import tarneeb.presentation.GameViewModel
import tarneeb.presentation.NoSaveStore
import tarneeb.presentation.SaveStore

/** Root of the app: Home, Shop, Offline setup, then the game table. Hosted by androidApp and desktopApp. */
@Composable
fun App(store: SaveStore = NoSaveStore, viewModel: GameViewModel = remember { GameViewModel(store = store) }) {
    AppTheme {
        Responsive {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                val ui by viewModel.ui.collectAsState()
                CompositionLocalProvider(LocalCardStyle provides CardStyles.of(ui.shop.selectedCard)) {
                    val ins = LocalSafeInsets.current
                    // Menus keep clear of cutouts; the game table handles the insets itself and uses the full width.
                    val pad = if (ui.screen == AppScreen.GAME) Modifier.fillMaxSize()
                    else Modifier.fillMaxSize().padding(start = ins.left.dp, end = ins.right.dp)
                    Box(pad) {
                        when (ui.screen) {
                            AppScreen.HOME -> HomeScreen(ui, viewModel)
                            AppScreen.SHOP -> ShopScreen(ui, viewModel)
                            AppScreen.OFFLINE_SETUP -> OfflineSetupScreen(ui, viewModel)
                            AppScreen.GAME -> GameScreen(ui, viewModel)
                        }
                    }
                }
            }
        }
    }
}
