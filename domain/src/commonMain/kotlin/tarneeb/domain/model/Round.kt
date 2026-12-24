package tarneeb.domain.model

data class Trick(val leader: Int, val plays: List<Pair<Int, Card>>, val winner: Int)

/**
 * One hand (deal) of Egyptian Tarneeb for 4 players. Pure logic, no UI, no randomness inside
 * (give it the dealt hands).
 *
 * Flow: BIDDING -> (DOUBLING) -> PLAYING -> FINISHED, or BIDDING -> REDEAL if all four pass.
 */
class Round(hands: List<List<Card>>, val dealer: Int, val dakekRules: Boolean = true, val confirmSeat: Int = -1) {
    init {
        require(hands.size == 4 && hands.all { it.size == 13 }) { "need 4 hands of 13" }
        require(hands.flatten().toSet().size == 52) { "hands must be 52 distinct cards" }
    }

    /** Every move made in this round, as short text lines. Replaying them on a fresh Round with the same deal rebuilds the exact state. */
    val moves = mutableListOf<String>()

    private val _hands = hands.map { it.toMutableList() }
    fun hand(seat: Int): List<Card> = _hands[seat].toList()

    var phase = Phase.BIDDING; private set
    var turn = nextSeat(dealer); private set
    var highBid: Bid? = null; private set
    var bidder = -1; private set
    var multiplier = Multiplier.NORMAL; private set
    var score: RoundScore? = null; private set
    val tricks = mutableListOf<Trick>()
    val tricksWon = IntArray(2)
    /** Tricks won by each individual seat (index = seat). */
    val tricksBySeat = IntArray(4)

    /** Dakek level of each seat's dealt hand (A=4, K=3, Q=2, J=1). Red and Zero are public; plain Dakek only when announced. */
    val dakek: List<DakekLevel> = hands.map { if (dakekRules) Dakek.levelOf(it) else DakekLevel.NONE }
    private val dakekAnnounced = BooleanArray(4)
    /** What the table sees next to a seat's name: null = nothing. */
    fun dakekTag(seat: Int): DakekLevel? = when (dakek[seat]) {
        DakekLevel.RED, DakekLevel.ZERO -> dakek[seat]
        DakekLevel.DAKEK -> if (dakekAnnounced[seat]) DakekLevel.DAKEK else null
        DakekLevel.NONE -> null
    }
    /** A player holding exactly 4 points may announce Dakek during bidding (optional, information only). */
    fun announceDakek(seat: Int) {
        need(Phase.BIDDING)
        if (dakek[seat] != DakekLevel.DAKEK) throw IllegalMoveException("seat $seat is not plain Dakek")
        dakekAnnounced[seat] = true
        moves.add("K $seat")
    }

    /**
     * Say Helper / Just in as a hint without giving up the turn: the seat can still call, pass or confirm afterwards.
     * Only a call, a Helper answer or a plain pass ends its turn.
     */
    fun announce(seat: Int, signal: PassSignal) {
        need(Phase.BIDDING); mine(seat)
        if (signal == PassSignal.NONE) throw IllegalMoveException("nothing to announce")
        if (awaitingConfirm) throw IllegalMoveException("confirm or raise the bid")
        moves.add("A $seat ${signal.name}")
        signals[seat] = signal
        if (signal == PassSignal.HELPER || signal == PassSignal.JUST_IN_HELPER) helperUsed[seat] = true
    }

    /** Last pass signal (Helper / Just in) said by each seat during this round's bidding. */
    val signals = Array(4) { PassSignal.NONE }
    val helperUsed = BooleanArray(4)
    private val calls = arrayOfNulls<Bid>(4)

    /** Seat that doubled the opponents' call during the auction (-1 = none). A new call clears it. */
    var bidDouble: Int = -1; private set
    /** Seat waiting for its partner's Yes/No to "double?". */
    private var doubleAskedBy = -1

    /** The seat whose "double?" question is still waiting for an answer, or -1. */
    fun doubleQuestionBy(): Int = doubleAskedBy

    /** The last call each seat made in this auction, whoever holds the high bid now. */
    fun callBy(seat: Int): Bid? = calls[seat]

    /** After a 5-Suns call (or Kabout against Dakek Zero) the caller may look at some full suits of the partner's hand. */
    var revealAllowed = 0; private set
    var revealedSuits: Set<Suit> = emptySet(); private set
    /** The partner's cards in the revealed suits that are still in the partner's hand. */
    fun revealedCards(): List<Card> = if (bidder < 0) emptyList() else _hands[(bidder + 2) % 4].filter { it.suit in revealedSuits }
    /** True when three players have passed on the confirm seat's bid: it may raise the bid again or confirm it. */
    var awaitingConfirm = false; private set
    private var passesSinceBid = 0
    private var bidsMade = 0
    private var doublingAsked = 0
    private var currentPlays = mutableListOf<Pair<Int, Card>>()
    private var leader = -1

    val trump: Suit? get() = highBid?.strain?.trump
    val currentTrick: List<Pair<Int, Card>> get() = currentPlays.toList()

    private fun need(p: Phase) { if (phase != p) throw IllegalMoveException("not in $p phase (now $phase)") }
    private fun mine(seat: Int) { if (seat != turn) throw IllegalMoveException("not seat $seat's turn (turn=$turn)") }

    // ---- bidding ----
    fun legalBids(): List<Bid> = legalBidsFor(turn)

    fun legalBidsFor(seat: Int): List<Bid> = if (phase != Phase.BIDDING) emptyList() else
        (1..7).flatMap { l -> Strain.entries.map { Bid(l, it) } }
            .filter { (highBid == null || it > highBid!!) && allowedByDakek(seat, it) }

    /**
     * Dakek restrictions. Opponents of a Red Dakek player must call 5 Suns, or any 6 (any suit or Suns), or Kabout,
     * until the Red Dakek seat's own side calls 2 or higher - from that call on the block is lifted for the rest of the
     * auction and those opponents bid normally (his 6 Dec rule). Opponents of a Dakek Zero player may only call
     * Kabout. The partner of a Dakek player may call normally but only from level 2 (8 tricks) up.
     */
    fun allowedByDakek(seat: Int, bid: Bid): Boolean {
        for (o in 0..3) {
            if (teamOf(o) == teamOf(seat)) continue
            when (dakek[o]) {
                DakekLevel.RED -> if (!redBlockLifted(o) && !(bid.level >= 6 || (bid.strain == Strain.SANS && bid.level == 5))) return false
                DakekLevel.ZERO -> if (!bid.isKabout) return false
                else -> {}
            }
        }
        // Only a real Red or Zero Dakek partner restricts the level. A plain "Just Dakek" announcement (4 points) is
        // information only and never blocks a call from level 1.
        val p = (seat + 2) % 4
        if ((dakek[p] == DakekLevel.RED || dakek[p] == DakekLevel.ZERO) && bid.level < 2) return false
        return true
    }

    /**
     * The Red Dakek block on its opponents lifts for good once the red seat or its partner has called 2 or higher.
     */
    private fun redBlockLifted(redSeat: Int): Boolean =
        (calls[redSeat]?.level ?: 0) >= 2 || (calls[(redSeat + 2) % 4]?.level ?: 0) >= 2

    /**
     * Doubles the current call during the auction. His rule (6:25): the press always works - no gate on the turn, on
     * whose call it is, on the hand, or on the auction state. The double closes the auction at once, the contract is
     * doubled, and the bidder still gets its redouble step before play.
     */
    fun doubleCall(seat: Int) {
        need(Phase.BIDDING)
        if (highBid == null) throw IllegalMoveException("nothing to double")
        // The button is always live, but a press never doubles his own side's contract (his 5 Dec 6:32 word).
        if (teamOf(bidder) == teamOf(seat)) throw IllegalMoveException("that call is your partner's")
        if (bidDouble != -1) throw IllegalMoveException("already doubled")
        bidDouble = seat
        moves.add("Y $seat")
        endBidding()
    }

    /**
     * Closes the auction doubled from [seat], whatever the round already recorded. The X DOUBLE button uses this, so a
     * press always lands: no turn gate, no team gate, no "already doubled" gate (his 5 Dec 9:09 report).
     */
    fun forceDouble(seat: Int) {
        need(Phase.BIDDING)
        if (highBid == null) throw IllegalMoveException("nothing to double")
        bidDouble = seat
        moves.add("Y $seat")
        endBidding()
    }

    /** Asks the partner "double?" - a question like Just In, not a pass: the turn stays with the asker. */
    fun askDouble(seat: Int) {
        need(Phase.BIDDING); mine(seat)
        if (awaitingConfirm) throw IllegalMoveException("confirm or raise the bid")
        if (highBid == null) throw IllegalMoveException("nothing to double")
        doubleAskedBy = seat
        moves.add("Q $seat")
    }

    /**
     * The partner's answer to "double?": YES doubles the opponents' call and closes the auction at once, exactly like
     * the X double; NO leaves the call alone and the auction runs on. The answer itself is not a pass.
     * The double is credited to the seat that ASKED, so the marker and the score sit on the player who declared it.
     */
    fun answerDouble(seat: Int, yes: Boolean) {
        need(Phase.BIDDING)
        val asker = doubleAskedBy
        // A reply to a question is not a move: the answerer keeps the turn (it may be answering off its own turn).
        if (asker != (seat + 2) % 4) throw IllegalMoveException("no double question is waiting on seat $seat")
        moves.add("W $seat $yes")
        doubleAskedBy = -1
        if (!yes) return
        if (highBid == null) return
        if (teamOf(bidder) == teamOf(asker)) return
        bidDouble = asker
        endBidding()
    }

    fun bid(seat: Int, bid: Bid) {
        need(Phase.BIDDING); mine(seat)
        highBid?.let { if (bid <= it) throw IllegalMoveException("bid $bid does not beat $it") }
        if (!allowedByDakek(seat, bid)) throw IllegalMoveException("bid $bid not allowed because of Dakek")
        highBid = bid; bidder = seat; passesSinceBid = 0; bidsMade++; awaitingConfirm = false
        signals[seat] = PassSignal.NONE   // a call replaces whatever hint the seat said before it
        calls[seat] = bid
        bidDouble = -1; doubleAskedBy = -1   // a new call voids an earlier double and any open question
        moves.add("B $seat ${bid.level} ${bid.strain.name}")
        turn = nextSeat(seat)
    }

    /** The confirm seat closes the bidding on its own bid, after the others have passed. */
    fun confirmBid(seat: Int) {
        need(Phase.BIDDING); mine(seat)
        if (!awaitingConfirm) throw IllegalMoveException("nothing to confirm")
        moves.add("O $seat")
        awaitingConfirm = false
        endBidding()
    }

    fun pass(seat: Int, signal: PassSignal = PassSignal.NONE) {
        need(Phase.BIDDING); mine(seat)
        if (awaitingConfirm) throw IllegalMoveException("confirm or raise the bid")
        moves.add("P $seat ${signal.name}")
        // A plain pass keeps a hint the seat already announced (Just in, then Pass is still Just in).
        if (signal != PassSignal.NONE) {
            signals[seat] = signal
            if (signal == PassSignal.HELPER || signal == PassSignal.JUST_IN_HELPER) helperUsed[seat] = true
        }
        if (highBid == null) {
            passesSinceBid++
            if (passesSinceBid == 4) { phase = Phase.REDEAL; return }
        } else {
            passesSinceBid++
            if (passesSinceBid == 3) {
                if (bidder == confirmSeat) { awaitingConfirm = true; turn = bidder; return }
                endBidding(); return
            }
        }
        turn = nextSeat(seat)
    }

    private fun endBidding() {
        val b = highBid!!
        // A double said during the auction always counts: it closed the auction, so it doubles this contract.
        if (bidDouble != -1) multiplier = Multiplier.DOUBLED
        val zeroAgainst = (0..3).any { teamOf(it) != teamOf(bidder) && dakek[it] == DakekLevel.ZERO }
        revealAllowed = when {
            b.isKabout -> 3
            b.strain == Strain.SANS && b.level == 5 -> 2
            else -> 0
        }
        if (revealAllowed > 0) { phase = Phase.REVEAL; turn = bidder } else startDoubling()
    }

    /** The caller looks at [suits] (at most the allowed number) of the partner's hand. */
    fun reveal(seat: Int, suits: Set<Suit>) {
        need(Phase.REVEAL); mine(seat)
        if (suits.size > revealAllowed) throw IllegalMoveException("may reveal at most $revealAllowed suits")
        revealedSuits = suits
        moves.add("R $seat " + (if (suits.isEmpty()) "-" else suits.joinToString(",") { it.name }))
        startDoubling()
    }

    /** Reveals one more full suit of the partner's hand (the caller can keep going until [revealAllowed] suits are shown). */
    fun revealSuit(seat: Int, suit: Suit) {
        need(Phase.REVEAL); mine(seat)
        if (suit in revealedSuits) return
        if (revealedSuits.size >= revealAllowed) throw IllegalMoveException("may reveal at most $revealAllowed suits")
        revealedSuits = revealedSuits + suit
        moves.add("V $seat ${suit.name}")
    }

    /** The caller may cancel the call (the round is dealt again) while at most one suit has been revealed. */
    fun canCancel(seat: Int): Boolean = phase == Phase.REVEAL && seat == bidder && seat == turn && revealedSuits.size <= 1

    fun skipReveal(seat: Int) {
        need(Phase.REVEAL); mine(seat)
        moves.add("S $seat")
        startDoubling()
    }

    // ---- double / redouble ----
    // Opponents of the bidder are asked in turn order (one then the other). The first Double ends the
    // opponents' round; then the bidder may Redouble. Nothing is allowed after a Redouble.
    private fun startDoubling() {
        // Doubled during the auction: the opponents are not asked again, but the bidder keeps the redouble option.
        if (multiplier != Multiplier.NORMAL) { phase = Phase.DOUBLING; doublingAsked = 2; turn = bidder; return }
        phase = Phase.DOUBLING
        doublingAsked = 0
        turn = nextSeat(bidder)
    }

    fun double(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
        if (teamOf(seat) == teamOf(bidder)) throw IllegalMoveException("only opponents may double")
        if (multiplier != Multiplier.NORMAL) throw IllegalMoveException("already doubled")
        multiplier = Multiplier.DOUBLED
        moves.add("D $seat")
        turn = bidder
    }

    fun redouble(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
        if (seat != bidder || multiplier != Multiplier.DOUBLED) throw IllegalMoveException("only the bidder may redouble a double")
        multiplier = Multiplier.REDOUBLED
        moves.add("X $seat")
        startPlaying()
    }

    /** Opponent declines to double, or the bidder declines to redouble. */
    fun declineDouble(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
        moves.add("N $seat")
        if (multiplier == Multiplier.DOUBLED) { startPlaying(); return } // bidder declines redouble
        doublingAsked++
        if (doublingAsked == 2) { startPlaying(); return }
        turn = nextSeat(seat).let { if (teamOf(it) == teamOf(bidder)) nextSeat(it) else it }
    }

    private fun startPlaying() {
        phase = Phase.PLAYING
        leader = bidder      // the bidder leads the first trick
        turn = bidder
    }

    // ---- play ----
    fun legalCards(seat: Int): List<Card> {
        if (phase != Phase.PLAYING || seat != turn) return emptyList()
        val h = _hands[seat]
        if (currentPlays.isEmpty()) return h.toList()
        val led = currentPlays[0].second.suit
        val follow = h.filter { it.suit == led }
        return if (follow.isNotEmpty()) follow else h.toList() // no forced trump
    }

    fun play(seat: Int, card: Card) {
        need(Phase.PLAYING); mine(seat)
        if (card !in _hands[seat]) throw IllegalMoveException("seat $seat does not hold $card")
        if (card !in legalCards(seat)) throw IllegalMoveException("must follow suit ${currentPlays[0].second.suit}")
        _hands[seat].remove(card)
        moves.add("C $seat ${card.suit.name} ${card.rank}")
        currentPlays.add(seat to card)
        if (currentPlays.size < 4) { turn = nextSeat(seat); return }
        val winner = trickWinner(currentPlays, trump)
        tricks.add(Trick(leader, currentPlays.toList(), winner))
        tricksWon[teamOf(winner)]++
        tricksBySeat[winner]++
        currentPlays = mutableListOf()
        if (tricks.size == 13) {
            phase = Phase.FINISHED
            score = Scoring.score(teamOf(bidder), highBid!!, multiplier, tricksWon[teamOf(bidder)])
        } else { leader = winner; turn = winner }
    }

    /** Applies one line from [moves]. */
    fun replay(line: String) {
        val t = line.trim().split(" ")
        val seat = t[1].toInt()
        when (t[0]) {
            "K" -> announceDakek(seat)
            "B" -> bid(seat, Bid(t[2].toInt(), Strain.valueOf(t[3])))
            "P" -> pass(seat, PassSignal.valueOf(t[2]))
            "A" -> announce(seat, PassSignal.valueOf(t[2]))
            "Y" -> doubleCall(seat)
            "Q" -> askDouble(seat)
            "W" -> answerDouble(seat, t[2].toBoolean())
            "R" -> reveal(seat, if (t[2] == "-") emptySet() else t[2].split(",").map { Suit.valueOf(it) }.toSet())
            "S" -> skipReveal(seat)
            "V" -> revealSuit(seat, Suit.valueOf(t[2]))
            "D" -> double(seat)
            "X" -> redouble(seat)
            "N" -> declineDouble(seat)
            "O" -> confirmBid(seat)
            "C" -> play(seat, Card(Suit.valueOf(t[2]), t[3].toInt()))
            else -> throw IllegalMoveException("bad move line: $line")
        }
    }

    companion object {
        /** Highest trump wins; otherwise highest card of the led suit. */
        fun trickWinner(plays: List<Pair<Int, Card>>, trump: Suit?): Int {
            val led = plays[0].second.suit
            val trumps = if (trump == null) emptyList() else plays.filter { it.second.suit == trump }
            val pool = if (trumps.isNotEmpty()) trumps else plays.filter { it.second.suit == led }
            return pool.maxByOrNull { it.second.rank }!!.first
        }
    }
}
