package tarneeb.domain.model

data class Trick(val leader: Int, val plays: List<Pair<Int, Card>>, val winner: Int)

/**
 * One hand (deal) of Egyptian Tarneeb for 4 players. Pure logic, no UI, no randomness inside
 * (give it the dealt hands).
 *
 * Flow: BIDDING -> (DOUBLING) -> PLAYING -> FINISHED, or BIDDING -> REDEAL if all four pass.
 */
class Round(hands: List<List<Card>>, val dealer: Int) {
    init {
        require(hands.size == 4 && hands.all { it.size == 13 }) { "need 4 hands of 13" }
        require(hands.flatten().toSet().size == 52) { "hands must be 52 distinct cards" }
    }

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
    fun legalBids(): List<Bid> = if (phase != Phase.BIDDING) emptyList() else
        (1..7).flatMap { l -> Strain.entries.map { Bid(l, it) } }.filter { highBid == null || it > highBid!! }

    fun bid(seat: Int, bid: Bid) {
        need(Phase.BIDDING); mine(seat)
        highBid?.let { if (bid <= it) throw IllegalMoveException("bid $bid does not beat $it") }
        highBid = bid; bidder = seat; passesSinceBid = 0; bidsMade++
        turn = nextSeat(seat)
    }

    fun pass(seat: Int) {
        need(Phase.BIDDING); mine(seat)
        if (highBid == null) {
            passesSinceBid++
            if (passesSinceBid == 4) { phase = Phase.REDEAL; return }
        } else {
            passesSinceBid++
            if (passesSinceBid == 3) { startDoubling(); return }
        }
        turn = nextSeat(seat)
    }

    // ---- double / redouble ----
    // Opponents of the bidder are asked in turn order (one then the other). The first Double ends the
    // opponents' round; then the bidder may Redouble. Nothing is allowed after a Redouble.
    private fun startDoubling() {
        phase = Phase.DOUBLING
        doublingAsked = 0
        turn = nextSeat(bidder)
    }

    fun double(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
        if (teamOf(seat) == teamOf(bidder)) throw IllegalMoveException("only opponents may double")
        if (multiplier != Multiplier.NORMAL) throw IllegalMoveException("already doubled")
        multiplier = Multiplier.DOUBLED
        turn = bidder
    }

    fun redouble(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
        if (seat != bidder || multiplier != Multiplier.DOUBLED) throw IllegalMoveException("only the bidder may redouble a double")
        multiplier = Multiplier.REDOUBLED
        startPlaying()
    }

    /** Opponent declines to double, or the bidder declines to redouble. */
    fun declineDouble(seat: Int) {
        need(Phase.DOUBLING); mine(seat)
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
        currentPlays.add(seat to card)
        if (currentPlays.size < 4) { turn = nextSeat(seat); return }
        val winner = trickWinner(currentPlays, trump)
        tricks.add(Trick(leader, currentPlays.toList(), winner))
        tricksWon[teamOf(winner)]++
        currentPlays = mutableListOf()
        if (tricks.size == 13) {
            phase = Phase.FINISHED
            score = Scoring.score(teamOf(bidder), highBid!!, multiplier, tricksWon[teamOf(bidder)])
        } else { leader = winner; turn = winner }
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
