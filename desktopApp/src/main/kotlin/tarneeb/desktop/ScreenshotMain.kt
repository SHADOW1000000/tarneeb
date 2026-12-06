package tarneeb.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import org.jetbrains.skia.EncodedImageFormat
import tarneeb.domain.model.*
import tarneeb.presentation.*
import tarneeb.presentation.ui.*
import java.io.File
import kotlin.random.Random

/** Renders screens to PNGs in the working directory. Run with: ./gradlew :desktopApp:screenshot */
fun main() {
    System.setProperty("skiko.renderApi", "SOFTWARE")
    val base = GameUiState(shop = ShopState(coins = 5000, cart = listOf("card_gold", "table_felt"), category = ShopCategory.CARDS))
    render("home.png", 800, 360) { AppTheme { HomeScreen(base.copy(screen = AppScreen.HOME)) } }
    render("offline.png", 800, 360) { AppTheme { OfflineSetupScreen(base.copy(screen = AppScreen.OFFLINE_SETUP)) } }
    render("shop.png", 800, 360) { AppTheme { ShopScreen(base.copy(screen = AppScreen.SHOP)) } }
    render("shop_avatars.png", 800, 360) { AppTheme { ShopScreen(base.copy(screen = AppScreen.SHOP, shop = base.shop.copy(category = ShopCategory.AVATARS, cart = emptyList()))) } }
    render("game_bidding.png", 800, 360) { AppTheme { GameScreen(biddingState(base)) } }
    render("game_helper.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true)) } }
    render("game_justin.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(signalOk = PassSignal.JUST_IN, canJustIn = true, canHelper = true, bubbles = mapOf(0 to "JUST IN", 1 to "PASS", 3 to "JUST DAKEK, PASS"), dakekTags = listOf(null, null, null, DakekLevel.DAKEK))) } }
    render("game_justin_helper.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(signalOk = PassSignal.JUST_IN_HELPER, canJustIn = true, canHelper = true, bubbles = mapOf(0 to "JUST IN HELPER", 1 to "PASS", 3 to "PASS"))) } }
    render("game_double.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(canDouble = true, canAskDouble = true, bubbles = mapOf(1 to "PASS", 2 to "1 HEARTS", 3 to "DOUBLE?"))) } }
    render("game_double_ask.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(canDouble = true, canAskDouble = true, doubleAsk = true, bubbles = mapOf(1 to "PASS", 2 to "DOUBLE?"))) } }
    render("game_first_helper.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(highBid = null, bidder = -1, canHelper = true, bubbles = mapOf(1 to "PASS", 3 to "PASS"), legalBids = (1..7).flatMap { l -> Strain.entries.map { Bid(l, it) } })) } }
    render("game_call_badge.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(bubbles = mapOf(1 to "2 \u2665", 3 to "1 \u2663", 0 to "13 SUN"))) } }
    render("game_auction_marks.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(
        highBid = Bid(2, Strain.HEARTS), bidder = 1,
        legalBids = (1..7).flatMap { l -> Strain.entries.map { Bid(l, it) } }.filter { it > Bid(2, Strain.HEARTS) },
        bubbles = mapOf(0 to "1 \u2663", 1 to "2 \u2665", 2 to "JUST IN", 3 to "PASS"),
        signalOk = PassSignal.JUST_IN, canJustIn = true, canHelper = true, canDouble = true, canAskDouble = true)) } }
    // His live case: Bot 1 holds 2 hearts, the partner asks "double?", he answers yes, the caller declines the
    // redouble. The round runs doubled and the marker sits on the seat that asked, not on the seat that answered.
    render("game_doubled.png", 800, 360) {
        val r = Round(Deck.deal(Random(8)), dealer = 0, dakekRules = false)
        r.bid(1, Bid(2, Strain.HEARTS)); r.askDouble(2); r.answerDouble(0, true); r.declineDouble(1)
        val marker = doubleMarker(r)!!
        AppTheme { GameScreen(playingState(base, collecting = false).copy(
            highBid = r.highBid, bidder = r.bidder, multiplier = r.multiplier,
            bubbles = mapOf(marker.first to marker.second))) }
    }
    render("game_dakek4.png", 800, 360) { AppTheme { GameScreen(biddingState(base).copy(canAnnounceDakek = true, dakekTags = listOf(null, null, null, null))) } }
    render("game_trick.png", 800, 360) { AppTheme { GameScreen(playingState(base, collecting = false)) } }
    render("game_sweep.png", 800, 360) { AppTheme { GameScreen(playingState(base, collecting = true)) } }
    render("game_revealx.png", 800, 360) { AppTheme { GameScreen(revealState(base)) } }
    val hist = listOf(
        RoundScore(0, Bid(2, Strain.SPADES), Multiplier.NORMAL, 8, true, false, listOf(8, 0)),
        RoundScore(1, Bid(2, Strain.HEARTS), Multiplier.NORMAL, 5, false, false, listOf(8, -8)),
        RoundScore(0, Bid(5, Strain.SANS), Multiplier.DOUBLED, 13, true, false, listOf(26, 0)),
    )
    render("game_match_end.png", 800, 360) { AppTheme { GameScreen(biddingState(base, helper = true).copy(
        phase = Phase.FINISHED, turn = -1, hands = listOf(emptyList(), emptyList(), emptyList(), emptyList()),
        scores = listOf(32, 0), roundNumber = 5, winner = 0, bubbles = emptyMap())) } }
    render("game_history.png", 800, 360) { AppTheme { GameScreen(playingState(base, collecting = false).copy(history = hist), historyShown = true) } }
    render("game_confirm.png", 800, 360) { AppTheme { GameScreen(biddingState(base).copy(confirmBid = true, highBid = Bid(1, Strain.DIAMONDS), bidder = 0, bubbles = mapOf(0 to "1 ♦", 1 to "PASS", 2 to "PASS", 3 to "PASS"))) } }
    for ((w, h) in listOf(2400 to 1080, 1920 to 1080, 1280 to 960)) {
        render("game_bidding_${w}x$h.png", w, h) { AppTheme { GameScreen(biddingState(base)) } }
        render("game_trick_${w}x$h.png", w, h) { AppTheme { GameScreen(playingState(base, collecting = false)) } }
    }
    println("screenshots written to " + File(".").absolutePath)
}

private fun render(name: String, w: Int, h: Int, content: @Composable () -> Unit) {
    val scene = ImageComposeScene(w, h, content = { Responsive { content() } })
    try {
        val png = scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(name).writeBytes(png)
    } finally {
        scene.close()
    }
}

private fun biddingState(base: GameUiState, helper: Boolean = false): GameUiState {
    val dealt = Deck.deal(Random(42))
    val hand = HandOrder.sorted(dealt[0])
    return base.copy(
        screen = AppScreen.GAME, humanSeat = 0, dealer = 3, scores = listOf(14, 8), roundNumber = 3,
        phase = Phase.BIDDING, turn = 0,
        hands = listOf(hand, dealt[1], dealt[2], dealt[3]),
        highBid = if (helper) Bid(2, Strain.HEARTS) else Bid(3, Strain.SPADES), bidder = if (helper) 2 else 1,
        legalBids = (1..7).flatMap { l -> Strain.entries.map { Bid(l, it) } }.filter { it > (if (helper) Bid(2, Strain.HEARTS) else Bid(3, Strain.SPADES)) },
        bubbles = if (helper) mapOf(1 to "PASS", 3 to "PASS") else mapOf(1 to "3 ♠", 2 to "PASS", 3 to "HELPER"),
        dakekTags = listOf(null, if (helper) null else DakekLevel.RED, null, null),
        signalOk = if (helper) PassSignal.HELPER else PassSignal.NONE,
        canHelper = helper,
        tricksBySeat = listOf(0, 0, 0, 0),
    )
}

/** A mid-trick state (3 cards on the table) or the moment the 4th card lands and the trick is swept to its winner. */
private fun playingState(base: GameUiState, collecting: Boolean): GameUiState {
    val dealt = Deck.deal(Random(42)).map { it.toMutableList() }
    val table = mutableListOf(1 to dealt[1][5], 2 to dealt[2][2], 3 to dealt[3][8])
    if (collecting) table.add(0 to dealt[0][4])
    table.forEach { (seat, card) -> dealt[seat].remove(card) }
    val led = table[0].second.suit
    val hand = HandOrder.sorted(dealt[0])
    val legal = hand.filter { it.suit == led }.ifEmpty { hand }
    return base.copy(
        screen = AppScreen.GAME, humanSeat = 0, dealer = 3, scores = listOf(14, 8), roundNumber = 3,
        phase = Phase.PLAYING, turn = if (collecting) -1 else 0,
        highBid = Bid(2, Strain.SPADES), bidder = 0,
        hands = listOf(hand, dealt[1], dealt[2], dealt[3]),
        legalNow = if (collecting) emptyList() else legal,
        table = table, tableIsCompletedTrick = collecting,
        collectingTo = if (collecting) 2 else null,
        tricksWon = listOf(4, 3), tricksBySeat = listOf(2, 1, 2, 2),
        dakekTags = listOf(null, null, null, DakekLevel.DAKEK),
        timeLeft = if (collecting) null else 12,
        revealedCards = HandOrder.sorted(dealt[2]).filter { it.suit == Suit.SPADES || it.suit == Suit.HEARTS },
        lastTrick = listOf(3 to dealt[3][1], 0 to dealt[0][1], 1 to dealt[1][1], 2 to dealt[2][1]),
        chat = if (collecting) mapOf(0 to "GG") else emptyMap(),
    )
}

private fun revealState(base: GameUiState): GameUiState =
    biddingState(base).copy(
        phase = Phase.REVEAL, revealAllowed = 2, revealedSuits = setOf(Suit.SPADES), canCancelCall = true,
        highBid = Bid(5, Strain.SANS), bidder = 0, bubbles = emptyMap(),
        revealedCards = HandOrder.sorted(Deck.deal(Random(42))[2]).filter { it.suit == Suit.SPADES },
    )
