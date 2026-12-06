package tarneeb.presentation

import tarneeb.presentation.ui.suitSymbol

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

/**
 * Everything a screen needs to render. Seats: 0 = you, 1 and 3 = opponents, 2 = your partner.
 * This is a local offline game, so the state holds every hand; the UI only ever shows the human hand
 * (plus the partner cards the human is allowed to reveal) and renders bot hands as card backs.
 */
data class GameUiState(
    val screen: AppScreen = AppScreen.HOME,
    val shop: ShopState = ShopState(),
    val offline: OfflineSettings = OfflineSettings(),
    val soundOn: Boolean = true,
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
    /** Hands by seat. The human hand is already in display order (spades, hearts, diamonds, clubs; high to low). */
    val hands: List<List<Card>> = List(4) { emptyList() },
    val legalNow: List<Card> = emptyList(),
    val legalBids: List<Bid> = emptyList(),
    val table: List<Pair<Int, Card>> = emptyList(),
    val tableIsCompletedTrick: Boolean = false,
    /** Seat that is collecting the finished trick right now (cards sweep to it), or null. */
    val collectingTo: Int? = null,
    val tricksWon: List<Int> = listOf(0, 0),
    /** Tricks collected by each individual seat. */
    val tricksBySeat: List<Int> = listOf(0, 0, 0, 0),
    val dakekTags: List<DakekLevel?> = List(4) { null },
    /** The real Dakek level of every seat (Red and Zero are public, plain Dakek only once announced). */
    val dakekLevels: List<DakekLevel> = List(4) { DakekLevel.NONE },
    val canAnnounceDakek: Boolean = false,
    /** What each seat last said in the bidding: a bid, PASS, HELPER or JUST IN. */
    val bubbles: Map<Int, String> = emptyMap(),
    val chat: Map<Int, String> = emptyMap(),
    /** Which signal the human's hand qualifies for (HELPER, JUST IN or JUST IN HELPER). */
    val signalOk: PassSignal = PassSignal.NONE,
    /** The human may tap JUST IN (a hint that keeps the turn) and HELPER (also as the second tap after JUST IN). */
    val canJustIn: Boolean = false,
    /** HELPER is always live on the human's turn while the auction runs, whatever his hand and whoever holds the call. */
    val canHelper: Boolean = false,
    /** X under CALL: the human may double the opponents' call himself. */
    val canDouble: Boolean = false,
    /** DOUBLE next to JUST IN: the human may ask his partner whether to double. */
    val canAskDouble: Boolean = false,
    /** The partner bot is asking the human "double?": answer YES or NO. */
    val doubleAsk: Boolean = false,
    val revealAllowed: Int = 0,
    /** Partner cards the human may see after calling 5 Suns (or Kabout against Dakek Zero). */
    val revealedCards: List<Card> = emptyList(),
    val timeLeft: Int? = null,
    val redeal: Boolean = false,
    val winner: Int? = null,
    /** An unfinished match is saved and can be resumed. */
    val hasSavedGame: Boolean = false,
    /** Everyone passed on your bid: raise it, or tap CONFIRM to close the bidding. */
    val confirmBid: Boolean = false,
    /** Suits of the partner's hand already revealed, and whether the caller can still cancel the call. */
    val revealedSuits: Set<Suit> = emptySet(),
    val canCancelCall: Boolean = false,
    /** Finished rounds of this match, oldest first (for the history panel). */
    val history: List<RoundScore> = emptyList(),
    /** The four cards of the trick that was just collected, shown in the small corner panel while the next trick is played. */
    val lastTrick: List<Pair<Int, Card>> = emptyList(),
)

/**
 * Drives one local match against three SimpleBot opponents, and holds the app shell state (screen, shop,
 * offline setup). Pure state holder (no Android classes); the Android app and the desktop app both observe [ui].
 */
class GameViewModel(
    private val repository: MatchRepository = InMemoryMatchRepository(),
    val humanSeat: Int = 0,
    private val botDelayMs: Long = 650,
    /** A very short pause after a bot's bid/pass so the next badge does not blink past. The badge itself stays until that bot acts again. */
    private val announceMs: Long = 450,
    /** How long a hint bubble (Just In, Just Dakek) stays on screen before it fades: hints leave no badge behind. */
    private val hintMs: Long = 2000,
    /** Pause before an all-pass redeal (no banner is shown). */
    private val redealMs: Long = 300,
    private val store: SaveStore = NoSaveStore,
    private val sweepMs: Long = 1000,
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
    private val scoreRound = ScoreRoundUseCase(repository)

    private val bot = SimpleBot()
    private var match: Match? = null
    private var driveJob: Job? = null
    private var timerJob: Job? = null
    private var chatJob: Job? = null

    /** Number of finished tricks whose cards have already been collected on screen. */
    private var swept = 0
    private val bubbles = mutableMapOf<Int, String>()
    private val flashJobs = mutableMapOf<Int, Job>()
    private val dakekSaid = mutableSetOf<Int>()
    private val chat = mutableMapOf<Int, String>()
    private var screen = AppScreen.HOME
    private var shop = ShopState()
    private var offline = OfflineSettings()
    private var soundOn = true
    private var timeLeft: Int? = null
    /** Encoded unfinished match; kept while the player is in the menus so it can be resumed. */
    private var savedGame: String? = null

    /** Continue the saved match. Returns false when there is none or it cannot be read. */
    fun resumeGame(): Boolean {
        val m = savedGame?.let { Match.decode(it) } ?: return false
        if (m.winner != null) { savedGame = null; return false }
        leaveMatch()
        match = m
        swept = m.round.tricks.size
        for (seat in 0..3) if (m.round.dakekTag(seat) == DakekLevel.DAKEK) dakekSaid.add(seat)
        screen = AppScreen.GAME
        publish()
        drive()
        return true
    }

    /** Settings > Restart Round: throw away the current round and deal a fresh one (scores stay as they are). */
    fun restartRound() {
        val m = match ?: return
        if (m.winner != null) return
        driveJob?.cancel(); timerJob?.cancel(); timeLeft = null
        m.restartRound()
        swept = 0
        bubbles.clear(); dakekSaid.clear()
        publish()
        drive()
    }

    /** App went to the background: stop bots and the timer (the game is already saved). */
    fun pause() { driveJob?.cancel(); timerJob?.cancel(); timeLeft = null }

    /** App came back: carry on where it stopped. */
    fun unpause() { if (match != null && screen == AppScreen.GAME && driveJob?.isActive != true) { publish(); drive() } }

    private val _ui = MutableStateFlow(GameUiState())
    val ui: StateFlow<GameUiState> = _ui.asStateFlow()

    init {
        SaveCodec.decode(store.load())?.let { saved ->
            shop = saved.shop; offline = saved.offline; soundOn = saved.soundOn
            savedGame = saved.game
        }
        if (savedGame != null && !resumeGame()) savedGame = null
        publish()
    }


    // ---- navigation / shell ----
    fun goHome() { leaveMatch(); screen = AppScreen.HOME; publish() }
    fun goShop() { leaveMatch(); screen = AppScreen.SHOP; publish() }
    fun goOfflineSetup() { leaveMatch(); screen = AppScreen.OFFLINE_SETUP; publish() }
    fun backToHome() = goHome()
    fun toggleSound() { soundOn = !soundOn; publish() }

    private fun leaveMatch() {
        driveJob?.cancel(); timerJob?.cancel(); match = null; swept = 0
        bubbles.clear(); dakekSaid.clear(); chat.clear(); timeLeft = null
    }

    // ---- offline setup ----
    fun selectMode(mode: MatchMode) { if (mode in OfflineSettings.targets) { offline = offline.copy(target = mode); publish() } }
    fun selectTime(seconds: Int) { offline = offline.copy(timeSeconds = seconds); publish() }
    fun selectCardStyle(id: String) { if (id in shop.owned) { shop = shop.copy(selectedCard = id); publish() } }
    fun selectTableStyle(id: String) { if (id in shop.owned) { shop = shop.copy(selectedTable = id); publish() } }
    fun selectAvatar(id: String) { if (id in shop.owned) { shop = shop.copy(selectedAvatar = id); publish() } }

    // ---- shop (placeholder items, coins kept in memory only) ----
    fun selectCategory(c: ShopCategory) { shop = shop.copy(category = c, message = null); publish() }
    fun toggleCart(id: String) {
        if (id in shop.owned) return
        shop = shop.copy(cart = if (id in shop.cart) shop.cart - id else shop.cart + id, message = null)
        publish()
    }
    fun buy() {
        val total = shop.cartTotal
        shop = when {
            shop.cart.isEmpty() -> shop
            total > shop.coins -> shop.copy(message = "Not enough coins")
            else -> shop.copy(coins = shop.coins - total, owned = shop.owned + shop.cart, cart = emptyList(), message = "Purchased")
        }
        publish()
    }

    // ---- match ----
    fun startNewMatch(seed: Long = Random.nextLong()) {
        leaveMatch()
        match = startMatch(offline.target, seed, humanSeat)
        screen = AppScreen.GAME
        publish()
        drive()
    }

    // ---- human actions (ignored unless it is the human's turn for them) ----
    fun bid(bid: Bid) = humanTurn(Phase.BIDDING) { r -> placeBid(r, humanSeat, bid) }
    fun pass() = humanTurn(Phase.BIDDING) { r -> passBid(r, humanSeat) }
    fun confirmBid() = humanTurn(Phase.BIDDING, record = false) { r -> r.confirmBid(humanSeat) }
    /**
     * HELPER ends the turn and is always live on the human's turn while the auction runs, whatever his hand:
     * nobody has called -> FIRST HELPER ("partner, call my 4-5 card suit with a master");
     * the partner holds the call -> the normal Helper / Just in Helper answer (a JUST IN tap first makes it Just in Helper);
     * an opponent holds the call -> a plain HELPER announcement, which the partner bot reads as "I hold help in the
     * called suit" and overcalls that suit when it can back the level up.
     */
    fun helper() {
        val r = match?.round ?: return
        if (r.phase != Phase.BIDDING || r.turn != humanSeat || r.awaitingConfirm) return
        val sig = Signals.suggest(r, humanSeat)
        val twoStep = sig == PassSignal.JUST_IN_HELPER && r.signals[humanSeat] == PassSignal.JUST_IN
        // Before anybody has called, HELPER is the first helper: "partner, call my 4-5 card suit with a master".
        val firstHelper = Signals.firstHelperAllowed(r, humanSeat)
        humanTurn(Phase.BIDDING) { round ->
            round.pass(humanSeat, when {
                twoStep -> PassSignal.JUST_IN_HELPER
                firstHelper -> PassSignal.FIRST_HELPER
                else -> PassSignal.HELPER
            })
        }
    }

    /** JUST IN is only a hint: it shows a bubble and the turn stays with the human until PASS, HELPER or CALL. */
    fun justIn() {
        val r = match?.round ?: return
        if (r.phase != Phase.BIDDING || r.turn != humanSeat) return
        val sig = Signals.suggest(r, humanSeat)
        if (sig != PassSignal.JUST_IN && sig != PassSignal.JUST_IN_HELPER) return
        try { r.announce(humanSeat, PassSignal.JUST_IN) } catch (e: IllegalMoveException) { return }
        flash(humanSeat, "JUST IN")
        publish()
        startTimer()   // saying Just In does not cost the human any of his clock
    }

    /** JUST DAKEK is only a hint too: a bubble, no badge, and the turn stays with the human. */
    fun announceDakek() {
        val r = match?.round ?: return
        if (r.phase == Phase.BIDDING && r.dakek[humanSeat] == DakekLevel.DAKEK) {
            r.announceDakek(humanSeat); dakekSaid.add(humanSeat); flash(humanSeat, "JUST DAKEK"); publish()
        }
    }
    /** X under CALL: the human doubles the opponents' call himself. */
    fun doubleCall() {
        val r = match?.round ?: return
        if (r.phase != Phase.BIDDING) return
        // A press is never silent: every refusal says why on his seat, and every accepted press closes the auction.
        if (r.highBid == null) { flash(humanSeat, "NO CALL TO DOUBLE"); publish(); return }
        if (teamOf(r.bidder) == teamOf(humanSeat)) { flash(humanSeat, "YOUR PARTNER'S CALL"); publish(); return }
        try { r.forceDouble(humanSeat) } catch (e: IllegalMoveException) { flash(humanSeat, "CANNOT DOUBLE"); publish(); return }
        // The DOUBLE marker is read from the round, so it lands on the seat that declared it.
        publish()
        drive()
    }

    /** DOUBLE next to JUST IN: the human asks his partner, the bot answers YES or NO, and the turn stays with the human. */
    fun askDouble() {
        val r = match?.round ?: return
        if (r.phase != Phase.BIDDING || r.turn != humanSeat) return
        if (r.highBid == null) { flash(humanSeat, "NO CALL TO DOUBLE"); publish(); return }
        try { r.askDouble(humanSeat) } catch (e: IllegalMoveException) { flash(humanSeat, "CANNOT DOUBLE"); publish(); return }
        val partner = (humanSeat + 2) % 4
        val yes = bot.wantsDouble(r, partner)
        try { r.answerDouble(partner, yes) } catch (e: IllegalMoveException) { return }
        // A yes closes the auction inside the round; a no keeps it running, so only the no is worth showing.
        if (!yes) flash(partner, "NO")
        publish()
        drive()
    }

    /** The human answers the partner bot's "double?" question. */
    fun answerDouble(yes: Boolean) {
        val r = match?.round ?: return
        if (r.doubleQuestionBy() != (humanSeat + 2) % 4) return
        try { r.answerDouble(humanSeat, yes) } catch (e: IllegalMoveException) { return }
        // A yes doubles the call and closes the auction inside the round; the marker sits on the asking seat.
        if (!yes) flash(humanSeat, "NO")
        publish()
        drive()
    }

    fun reveal(suits: Set<Suit>) = humanTurn(Phase.REVEAL) { r -> r.reveal(humanSeat, suits) }
    fun revealSuit(suit: Suit) = humanTurn(Phase.REVEAL, record = false) { r -> r.revealSuit(humanSeat, suit) }
    /** Cancel (X) after a 5 Suns / Kabout call: deal the round again as if the call never happened. */
    fun cancelCall() { val r = match?.round ?: return; if (r.canCancel(humanSeat)) restartRound() }
    fun skipReveal() = humanTurn(Phase.REVEAL) { r -> r.skipReveal(humanSeat) }
    fun double() = humanTurn(Phase.DOUBLING) { r -> doubleUC(r, humanSeat) }
    fun redouble() = humanTurn(Phase.DOUBLING) { r -> redoubleUC(r, humanSeat) }
    fun declineDouble() = humanTurn(Phase.DOUBLING) { r -> declineUC(r, humanSeat) }
    fun play(card: Card) = humanTurn(Phase.PLAYING) { r -> if (card in getLegal(r, humanSeat)) playCard(r, humanSeat, card) }

    /** Quick chat line shown next to your avatar for a couple of seconds. */
    fun say(text: String) {
        chat[humanSeat] = text
        publish()
        chatJob?.cancel()
        chatJob = scope.launch { delay(2500); chat.remove(humanSeat); publish() }
    }

    /** Advance after a finished round / redeal (button on the score panel). */
    /** Safety net only: deals the next round if a finished round is ever left without one. Never seen in normal play. */
    fun nextRound() {
        val m = match ?: return
        val phase = m.round.phase
        if (phase != Phase.FINISHED && phase != Phase.REDEAL) return
        if (m.winner != null) return
        scope.launch {
            if (!m.hasScoredCurrentRound()) completeRound("local", m) else m.dealNext()
            swept = 0
            bubbles.clear(); dakekSaid.clear()
            publish()
            drive()
        }
    }

    private fun humanTurn(phase: Phase, record: Boolean = true, move: (Round) -> Unit) {
        val m = match ?: return
        val r = m.round
        if (r.phase != phase || r.turn != humanSeat || r.tricks.size > swept) return
        val prevHigh = r.highBid
        try { move(r) } catch (e: IllegalMoveException) { return }
        timerJob?.cancel(); timeLeft = null
        if (record) record(humanSeat, phase, r, prevHigh)
        publish()
        drive()
    }

    private fun record(seat: Int, before: Phase, r: Round, prevHigh: Bid?, bot: Boolean = false) {
        if (before != Phase.BIDDING) return
        val said = r.dakekTag(seat) == DakekLevel.DAKEK && dakekSaid.add(seat)
        val call = r.highBid != prevHigh
        // Only the signal rule puts HELPER / JUST IN on the table: a call is shown as the call itself.
        val text = if (call) bidLabelShort(r.highBid!!) else Signals.label(r.signals[seat])
        // A new call makes every other badge stale: the others have to answer it again.
        if (call) bubbles.keys.removeAll { it != seat }
        val shown = when {
            r.doubleQuestionBy() == seat -> "DOUBLE?"
            said && !call -> "JUST DAKEK, $text"
            else -> text
        }
        // A Just in badge is read straight from the signal and stays for the whole auction; a Double question and a
        // lone Just Dakek are hints that go away.
        val hint = r.doubleQuestionBy() == seat || said
        if (hint) flash(seat, shown) else bubbles[seat] = shown
    }

    /**
     * What sits next to each seat while the auction runs: the last call every seat made stays on that seat, a seat that
     * said JUST IN keeps its JUST IN badge, and the short hints (PASS, DOUBLE, YES/NO, JUST DAKEK) show on top.
     * The moment the auction ends the whole row is cleared, so play starts with a clean table.
     */
    private fun auctionBubbles(r: Round): Map<Int, String> {
        val out = LinkedHashMap<Int, String>()
        // The double is read from the round, never from a hand-written bubble, so the marker sits on the seat that
        // declared it - the asker - and it survives the auction into the doubled round.
        doubleMarker(r)?.let { (seat, text) -> out[seat] = text }
        if (r.phase != Phase.BIDDING) { bubbles.clear(); return out }
        for (seat in 0..3) r.callBy(seat)?.let { out[seat] = bidLabelShort(it) }
        // The current call is written from the same two fields the "Current:" line reads, so the badge and the line
        // can never disagree about who called what.
        r.highBid?.let { if (r.bidder >= 0) out[r.bidder] = bidLabelShort(it) }
        // The hints a seat said are read from the round too, so they stay on the right seat for the whole auction.
        for (seat in 0..3) when (r.signals[seat]) {
            PassSignal.JUST_IN -> out[seat] = "JUST IN"
            PassSignal.JUST_IN_HELPER -> out[seat] = "JUST IN HELPER"
            PassSignal.HELPER, PassSignal.FIRST_HELPER -> out[seat] = "HELPER"
            PassSignal.NONE -> {}
        }
        // Only the plain hints go on top: a call label can only ever come from the seat that made that call.
        for ((seat, text) in bubbles) {
            if (isHintText(text) || (text == "PASS" && out[seat] == null)) out[seat] = text
        }
        return out
    }

    /**
     * The short texts that may sit on top of a call label: the double answers and questions, the plain Dakek hint, and
     * the reasons a double press was refused, so a refused press is never silent.
     */
    private fun isHintText(text: String) =
        text == "DOUBLE" || text == "DOUBLE?" || text == "YES" || text == "NO" ||
            text.startsWith("JUST DAKEK") || text.startsWith("NO CALL") ||
            text.startsWith("CANNOT") || text.startsWith("YOUR PARTNER")

    /** Shows a hint bubble for a moment, then removes it: Just Dakek and the Double answers leave nothing beside the seat. */
    private fun flash(seat: Int, text: String) {
        bubbles[seat] = text
        flashJobs.remove(seat)?.cancel()
        flashJobs[seat] = scope.launch {
            delay(hintMs)
            if (bubbles[seat] == text) { bubbles.remove(seat); publish() }
        }
    }

    // ---- bots, trick collection and the human's turn timer ----
    private fun drive() {
        driveJob?.cancel()
        driveJob = scope.launch {
            while (isActive) {
                val m = match ?: return@launch
                val r = m.round
                if (r.tricks.size > swept) {
                    // Trick just finished: show it, sweep it to the winner, then the winner leads.
                    publish()
                    delay(sweepMs)
                    swept++
                    publish()
                    continue
                }
                if (m.winner != null) { publish(); return@launch }
                if (r.phase == Phase.FINISHED) {
                    scoreRound("local", m)
                    if (m.winner != null) {
                        // Match over: stop on the winner screen. The trick counter is moved past the finished round so
                        // the screen never reads it as a trick still being swept - that was the bare frozen table.
                        swept = r.tricks.size
                        bubbles.clear(); dakekSaid.clear()
                        publish()
                        return@launch
                    }
                    // Between rounds: deal the next one straight away, exactly as before. No result panel.
                    m.dealNext()
                    swept = 0
                    bubbles.clear(); dakekSaid.clear()
                    publish()
                    continue
                }
                if (r.phase == Phase.REDEAL) {
                    // Everyone passed: redeal straight away, no banner.
                    delay(redealMs)
                    completeRound("local", m)
                    swept = 0
                    bubbles.clear(); dakekSaid.clear()
                    publish()
                    continue
                }
                if (r.turn == humanSeat) { publish(); startTimer(); return@launch }
                delay(botDelayMs)
                val seat = r.turn
                val before = r.phase
                val prevHigh = r.highBid
                bot.act(r, seat)
                record(seat, before, r, prevHigh, bot = true)
                publish()
                if (before == Phase.BIDDING) {
                    // Keep the announcement on screen long enough to read before the next player acts.
                    publish()
                    delay(announceMs)
                }
            }
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        val secs = offline.timeSeconds
        if (secs <= 0) return
        timerJob = scope.launch {
            for (t in secs downTo 1) { timeLeft = t; publish(); delay(1000) }
            timeLeft = null
            autoMove()
        }
    }

    /** Time ran out: a safe default move for the human. */
    private fun autoMove() {
        val m = match ?: return
        val r = m.round
        if (r.turn != humanSeat) return
        val before = r.phase
        val prevHigh = r.highBid
        try {
            when (r.phase) {
                Phase.BIDDING -> if (r.awaitingConfirm) r.confirmBid(humanSeat) else r.pass(humanSeat)
                Phase.REVEAL -> r.skipReveal(humanSeat)
                Phase.DOUBLING -> r.declineDouble(humanSeat)
                Phase.PLAYING -> r.play(humanSeat, bot.chooseCard(r, humanSeat))
                else -> return
            }
        } catch (e: IllegalMoveException) { return }
        record(humanSeat, before, r, prevHigh)
        publish()
        drive()
    }

    private fun persist() {
        val m = match
        if (m != null) savedGame = if (m.winner == null) m.encode() else null
        try { store.save(SaveCodec.encode(SavedApp(shop, offline, soundOn, savedGame))) } catch (e: Exception) { /* saving is best effort */ }
    }

    private fun publish() {
        persist()
        val m = match
        val base = GameUiState(hasSavedGame = savedGame != null,
            screen = screen, shop = shop, offline = offline, soundOn = soundOn, mode = offline.target,
            humanSeat = humanSeat, chat = chat.toMap(), timeLeft = timeLeft,
        )
        if (m == null) { _ui.value = base; return }
        val r = m.round
        val sweeping = r.tricks.size > swept
        val lastTrick = r.tricks.lastOrNull()
        val current = r.currentTrick
        val bySeat = r.tricksBySeat.toMutableList()
        if (sweeping) lastTrick?.let { bySeat[it.winner]-- }
        val teamWon = r.tricksWon.toMutableList()
        if (sweeping) lastTrick?.let { teamWon[teamOf(it.winner)]-- }
        val finished = r.phase == Phase.FINISHED && !sweeping
        val phase = if (sweeping && r.phase == Phase.FINISHED) Phase.PLAYING else r.phase
        val humanTurn = !sweeping && r.turn == humanSeat
        val hand = HandOrder.sorted(r.hand(humanSeat))
        val sig = if (humanTurn && r.phase == Phase.BIDDING) Signals.suggest(r, humanSeat) else PassSignal.NONE
        _ui.value = base.copy(
            mode = m.mode,
            dealer = m.dealer,
            scores = m.scores.toList(),
            roundNumber = m.history.size + 1,
            phase = phase,
            turn = if (finished || r.phase == Phase.REDEAL || sweeping) -1 else r.turn,
            highBid = r.highBid,
            bidder = r.bidder,
            multiplier = r.multiplier,
            hands = (0..3).map { if (it == humanSeat) hand else r.hand(it) },
            legalNow = if (r.phase == Phase.PLAYING && humanTurn) getLegal(r, humanSeat) else emptyList(),
            legalBids = if (r.phase == Phase.BIDDING && humanTurn) r.legalBidsFor(humanSeat) else emptyList(),
            table = if (sweeping) lastTrick!!.plays else current,
            tableIsCompletedTrick = sweeping,
            collectingTo = if (sweeping) lastTrick!!.winner else null,
            tricksWon = teamWon,
            tricksBySeat = bySeat,
            dakekTags = (0..3).map { r.dakekTag(it) },
            dakekLevels = (0..3).map { r.dakek[it] },
            canAnnounceDakek = r.phase == Phase.BIDDING && r.dakek[humanSeat] == DakekLevel.DAKEK && r.dakekTag(humanSeat) == null,
            bubbles = auctionBubbles(r),
            signalOk = sig,
            canJustIn = humanTurn && r.phase == Phase.BIDDING && (sig == PassSignal.JUST_IN || sig == PassSignal.JUST_IN_HELPER),
            // X DOUBLE is live for the whole auction, exactly like HELPER: no gate on the turn, on whose call it is,
            // on the hand, or on whether a double was already said. Pressing it doubles the contract at once.
            canDouble = r.phase == Phase.BIDDING,
            canAskDouble = r.phase == Phase.BIDDING,
            doubleAsk = r.phase == Phase.BIDDING && r.doubleQuestionBy() == (humanSeat + 2) % 4,
            canHelper = humanTurn && r.phase == Phase.BIDDING && !r.awaitingConfirm,
            revealAllowed = if (r.phase == Phase.REVEAL) r.revealAllowed else 0,
            revealedCards = if (r.bidder == humanSeat) HandOrder.sorted(r.revealedCards()) else emptyList(),
            redeal = r.phase == Phase.REDEAL,
            winner = if (finished) m.winner else null,
            hasSavedGame = savedGame != null,
            confirmBid = r.phase == Phase.BIDDING && r.awaitingConfirm && humanTurn,
            revealedSuits = if (r.bidder == humanSeat) r.revealedSuits else emptySet(),
            canCancelCall = r.canCancel(humanSeat),
            history = m.history.toList(),
            lastTrick = if (swept > 0 && swept <= r.tricks.size && r.phase != Phase.REDEAL) r.tricks[swept - 1].plays else emptyList(),
        )
    }
}

/**
 * The DOUBLE marker and the seat it belongs to. It is always read from the round and always lands on the seat that
 * declared the double (the seat that asked "double?"), so the badge, the prompt and the score line agree.
 */
fun doubleMarker(r: Round): Pair<Int, String>? =
    if (r.bidDouble < 0) null
    else r.bidDouble to (if (r.multiplier == Multiplier.REDOUBLED) "DOUBLE x4" else "DOUBLE x2")

/**
 * A call written for a seat badge. It goes through the same strain -> glyph table as the "Current:" line
 * ([suitSymbol]), so the two surfaces cannot write the same call with different suits.
 */
fun bidLabelShort(bid: Bid): String =
    (if (bid.isKabout) "13" else "${bid.level}") + " " +
        (if (bid.strain == Strain.SANS) "SUN" else suitSymbol(bid.strain.trump!!))
