package tarneeb.presentation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tarneeb.data.repository.InMemoryMatchRepository
import tarneeb.domain.ai.SimpleBot
import tarneeb.domain.model.*
import tarneeb.domain.repository.MatchRepository
import tarneeb.domain.usecase.*
import kotlin.random.Random

enum class AppScreen { HOME, GAME }

/**
 * Everything a screen needs to render. Seats: 0 = you, 1 and 3 = opponents, 2 = your partner.
 * This is a local offline game, so the state holds every hand; the UI only ever shows the human hand
 * and renders bot hands as card counts.
 */
data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val mode: MatchMode = MatchMode.M31,
    val humanSeat: Int = 0,
    val dealer: Int = 0,
    val scores: List<Int> = listOf(0, 0),
    val roundNumber: Int = 1,
    val phase: Phase? = null,
    val turn: Int = -1,
    val highBid: Bid? = null,
    val bidder: Int = -1,
    val multiplier: Multiplier = Multiplier.NORMAL,
    val hands: List<List<Card>> = List(4) { emptyList() },
    val legalNow: List<Card> = emptyList(),
    val table: List<Pair<Int, Card>> = emptyList(),
    val tableIsCompletedTrick: Boolean = false,
    val tricksWon: List<Int> = listOf(0, 0),
    val roundScore: RoundScore? = null,
    val redeal: Boolean = false,
    val winner: Int? = null,
)

/**
 * Drives one local match against three SimpleBot opponents. Pure state holder (no Android classes);
 * the Android app and the desktop app both observe [ui].
 */
class GameViewModel(
    private val repository: MatchRepository = InMemoryMatchRepository(),
    val humanSeat: Int = 0,
    private val botDelayMs: Long = 650,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) {
    private val startMatch = StartMatchUseCase()
    private val placeBid = PlaceBidUseCase()
    private val passBid = PassBidUseCase()
    private val playCard = PlayCardUseCase()
    private val getLegal = GetLegalCardsUseCase()
    private val doubleUC = DoubleUseCase()
    private val redoubleUC = RedoubleUseCase()
    private val declineUC = DeclineDoubleUseCase()
    private val completeRound = CompleteRoundUseCase(repository)

    private val bot = SimpleBot()
    private var match: Match? = null
    private var botJob: Job? = null
    private var lastTrickSeen = 0

    private val _ui = MutableStateFlow(GameUiState())
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    // ---- home ----
    fun selectMode(mode: MatchMode) { _ui.value = _ui.value.copy(mode = mode) }

    fun startNewMatch(seed: Long = Random.nextLong()) {
        botJob?.cancel()
        match = startMatch(_ui.value.mode, seed)
        lastTrickSeen = 0
        publish(AppScreen.GAME)
        runBots()
    }

    fun backToHome() {
        botJob?.cancel()
        match = null
        _ui.value = GameUiState(screen = AppScreen.HOME, mode = _ui.value.mode)
    }

    // ---- human actions (ignored unless it is the human's turn for them) ----
    fun bid(bid: Bid) = humanTurn(Phase.BIDDING) { r -> placeBid(r, humanSeat, bid) }
    fun pass() = humanTurn(Phase.BIDDING) { r -> passBid(r, humanSeat) }
    fun double() = humanTurn(Phase.DOUBLING) { r -> doubleUC(r, humanSeat) }
    fun redouble() = humanTurn(Phase.DOUBLING) { r -> redoubleUC(r, humanSeat) }
    fun declineDouble() = humanTurn(Phase.DOUBLING) { r -> declineUC(r, humanSeat) }
    fun play(card: Card) = humanTurn(Phase.PLAYING) { r -> if (card in getLegal(r, humanSeat)) playCard(r, humanSeat, card) }

    /** Advance after a finished round / redeal (button on the score panel). */
    fun nextRound() {
        val m = match ?: return
        val phase = m.round.phase
        if (phase != Phase.FINISHED && phase != Phase.REDEAL) return
        scope.launch {
            completeRound("local", m)
            publish(AppScreen.GAME)
            runBots()
        }
    }

    private fun humanTurn(phase: Phase, move: (Round) -> Unit) {
        val m = match ?: return
        val r = m.round
        if (r.phase != phase || r.turn != humanSeat) return
        move(r)
        publish()
        runBots()
    }

    // ---- bots ----
    private fun runBots() {
        botJob?.cancel()
        botJob = scope.launch {
            while (isActive) {
                val m = match ?: return@launch
                val r = m.round
                if (m.winner != null || r.phase == Phase.FINISHED || r.phase == Phase.REDEAL || r.turn == humanSeat) return@launch
                delay(botDelayMs)
                bot.act(r, r.turn)
                val trickDone = r.tricks.size > lastTrickSeen
                publish()
                if (trickDone) delay(botDelayMs) // let the completed trick show
            }
        }
    }

    private fun publish(screen: AppScreen = AppScreen.GAME) {
        val m = match
        if (m == null) { _ui.value = GameUiState(screen = screen); return }
        val r = m.round
        lastTrickSeen = r.tricks.size
        val current = r.currentTrick
        val lastTrick = r.tricks.lastOrNull()
        _ui.value = GameUiState(
            screen = screen,
            mode = m.mode,
            humanSeat = humanSeat,
            dealer = m.dealer,
            scores = m.scores.toList(),
            roundNumber = m.history.size + 1,
            phase = r.phase,
            turn = if (r.phase == Phase.FINISHED || r.phase == Phase.REDEAL) -1 else r.turn,
            highBid = r.highBid,
            bidder = r.bidder,
            multiplier = r.multiplier,
            hands = (0..3).map { r.hand(it) },
            legalNow = if (r.phase == Phase.PLAYING && r.turn == humanSeat) getLegal(r, humanSeat) else emptyList(),
            table = current.ifEmpty { lastTrick?.plays ?: emptyList() },
            tableIsCompletedTrick = current.isEmpty() && lastTrick != null && r.phase == Phase.PLAYING,
            tricksWon = r.tricksWon.toList(),
            roundScore = if (r.phase == Phase.FINISHED) r.score else null,
            redeal = r.phase == Phase.REDEAL,
            winner = m.winner,
        )
    }
}
