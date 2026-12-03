package tarneeb.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import org.jetbrains.skia.EncodedImageFormat
import tarneeb.domain.model.*
import tarneeb.presentation.AppScreen
import tarneeb.presentation.GameUiState
import tarneeb.presentation.ui.AppTheme
import tarneeb.presentation.ui.GameScreen
import tarneeb.presentation.ui.HomeScreen
import java.io.File
import kotlin.random.Random

/** Renders screens to PNGs in the working directory. Run with: ./gradlew :desktopApp:screenshot */
fun main() {
    System.setProperty("skiko.renderApi", "SOFTWARE")
    render("home.png", 420, 860) {
        AppTheme { HomeScreen(mode = MatchMode.M31) }
    }
    render("game.png", 420, 860) {
        AppTheme { GameScreen(ui = sampleGameState()) }
    }
    println("screenshots written to " + File(".").absolutePath)
}

private fun render(name: String, w: Int, h: Int, content: @Composable () -> Unit) {
    val scene = ImageComposeScene(w, h, content = content)
    try {
        val png = scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(name).writeBytes(png)
    } finally {
        scene.close()
    }
}

/** A deterministic mid-game state: 3 cards on the table, human to play. */
private fun sampleGameState(): GameUiState {
    val dealt = Deck.deal(Random(42)).map { it.toMutableList() }
    val table = listOf(1 to dealt[1][5], 2 to dealt[2][2], 3 to dealt[3][8])
    table.forEach { (seat, card) -> dealt[seat].remove(card) }
    val led = table[0].second.suit
    val legal = dealt[0].filter { it.suit == led }.ifEmpty { dealt[0] }
    return GameUiState(
        screen = AppScreen.GAME,
        mode = MatchMode.M31,
        humanSeat = 0,
        dealer = 3,
        scores = listOf(14, 8),
        roundNumber = 3,
        phase = Phase.PLAYING,
        turn = 0,
        highBid = Bid(2, Strain.SPADES),
        bidder = 0,
        multiplier = Multiplier.NORMAL,
        hands = dealt.map { it.toList() },
        legalNow = legal,
        table = table,
        tableIsCompletedTrick = false,
        tricksWon = listOf(4, 3),
    )
}
