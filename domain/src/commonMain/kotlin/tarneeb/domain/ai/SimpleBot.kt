package tarneeb.domain.ai

import tarneeb.domain.model.*
import kotlin.random.Random

/**
 * A simple computer opponent. Pure logic, no UI: give it a Round and a seat, it makes one legal move.
 * Deliberately modest: it estimates tricks from high cards and trump length, plays the cheapest
 * winning card, and never sacrifices a trick its partner is already winning.
 */
class SimpleBot(private val random: Random = Random.Default) {

    /** Makes one legal move for [seat] in [round], following the round's phase. */
    fun act(round: Round, seat: Int) {
        when (round.phase) {
            Phase.BIDDING -> chooseBid(round, seat)?.let { round.bid(seat, it) } ?: round.pass(seat)
            Phase.DOUBLING -> actDoubling(round, seat)
            Phase.PLAYING -> round.play(seat, chooseCard(round, seat))
            else -> {}
        }
    }

    // ---- evaluation ----

    /** Rough trick expectation of a hand for the given trump (null = sans). */
    fun expectedTricks(hand: List<Card>, trump: Suit?): Double {
        var e = 0.0
        for ((suit, cards) in hand.groupBy { it.suit }) {
            val ranks = cards.map { it.rank }
            val len = cards.size
            if (14 in ranks) e += 1.0
            if (13 in ranks && len >= 2) e += 0.75
            if (12 in ranks && len >= 3) e += 0.35
            if (trump != null && suit == trump && len > 4) e += (len - 4) * 0.8
        }
        return e
    }

    /** The bot's preferred strain: its longest suit (ties broken by high cards), SANS if nothing fits. */
    fun bestStrain(hand: List<Card>): Strain {
        val best = Suit.entries.maxByOrNull { s ->
            val cards = hand.filter { it.suit == s }
            cards.size * 100 + cards.sumOf { it.rank }
        } ?: return Strain.SANS
        return Strain.entries[best.ordinal]
    }

    // ---- bidding ----

    /** The bid the bot wants to make, or null to pass. */
    fun chooseBid(round: Round, seat: Int): Bid? {
        val hand = round.hand(seat)
        val strain = bestStrain(hand)
        val exp = expectedTricks(hand, strain.trump)
        // Assume the partner contributes about 1.5 tricks; contract levels start at 7 tricks.
        val support = 1.5
        var level = (exp + support - 5.0).toInt().coerceIn(0, 7)
        if (exp >= 11.5) level = 7
        if (level == 0) return null
        val high = round.highBid
        var bid = Bid(level, strain)
        if (high == null || bid > high) return bid
        // Try one level higher with the same strain when the hand is almost good enough.
        if (level < 7 && exp + support >= (level + 1) + 5.0) {
            val raised = Bid(level + 1, strain)
            if (raised > high) return raised
        }
        // Try the same level in a stronger strain.
        var s = strain
        while (s.ordinal < Strain.SANS.ordinal) {
            s = Strain.entries[s.ordinal + 1]
            val stronger = Bid(level, s)
            if (stronger <= high) continue
            if (expectedTricks(hand, s.trump) + support >= level + 5.0) return stronger
            return null
        }
        return null
    }

    // ---- doubling ----

    private fun actDoubling(round: Round, seat: Int) {
        val bid = round.highBid ?: return round.declineDouble(seat)
        val exp = expectedTricks(round.hand(seat), bid.strain.trump)
        if (seat == round.bidder) {
            // Redouble only when clearly confident.
            if (round.multiplier == Multiplier.DOUBLED && exp >= bid.tricksNeeded + 1.5) round.redouble(seat)
            else round.declineDouble(seat)
        } else {
            // Double when the bot expects to beat the contract on its own.
            if (round.multiplier == Multiplier.NORMAL && exp >= 5.0 && bid.tricksNeeded >= 9) round.double(seat)
            else round.declineDouble(seat)
        }
    }

    // ---- play ----

    fun chooseCard(round: Round, seat: Int): Card {
        val legal = round.legalCards(seat)
        require(legal.isNotEmpty()) { "no legal cards" }
        val trick = round.currentTrick
        val trump = round.trump
        if (trick.isEmpty()) {
            // Lead the top card of the longest suit (ties: the suit with the highest card).
            val bySuit = legal.groupBy { it.suit }
            val suit = bySuit.entries.maxWithOrNull(compareBy({ it.value.size }, { it.value.maxOf { c -> c.rank } }))!!.key
            return bySuit.getValue(suit).maxBy { it.rank }
        }
        val partner = (seat + 2) % 4
        val partnerWinning = Round.trickWinner(trick, trump) == partner
        val led = trick[0].second.suit
        val follow = legal.filter { it.suit == led }
        if (follow.isNotEmpty()) {
            val bestLed = trick.filter { it.second.suit == led }.maxOf { it.second.rank }
            val trumpsInTrick = if (trump == null) emptyList() else trick.filter { it.second.suit == trump }
            val winners = if (trumpsInTrick.isEmpty()) follow.filter { it.rank > bestLed } else emptyList()
            return if (winners.isNotEmpty() && !partnerWinning) winners.minBy { it.rank }
            else follow.minBy { it.rank }
        }
        // Void in the led suit: trump in cheaply, unless partner already wins.
        val trumps = if (trump == null) emptyList() else legal.filter { it.suit == trump }
        if (trumps.isNotEmpty() && !partnerWinning) {
            val oppTrumps = trick.filter { it.second.suit == trump }.map { it.second.rank }
            val beating = if (oppTrumps.isEmpty()) trumps else trumps.filter { it.rank > oppTrumps.max() }
            if (beating.isNotEmpty()) return beating.minBy { it.rank }
        }
        return legal.minBy { it.rank }
    }
}
