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
            Phase.BIDDING -> {
                if (round.dakek[seat] == DakekLevel.DAKEK && round.dakekTag(seat) == null && random.nextBoolean()) round.announceDakek(seat)
                // Good cards against the opponents' call: ask the partner whether to double it.
                if (round.doubleQuestionBy() == -1 && wantsDouble(round, seat)) round.askDouble(seat)
                val bid = chooseBid(round, seat)
                if (bid != null) round.bid(seat, bid) else round.pass(seat, Signals.suggest(round, seat))
            }
            Phase.REVEAL -> actReveal(round, seat)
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

    /**
     * Set by [act] when the last bid was a Helper call (the bot calling its own 4-card suit with a master).
     * Kept for the tests and the simulation only: it is NOT shown on the table, so HELPER and JUST IN on screen
     * always mean the Helper / Just in answer of rule 15 and never a call.
     */
    var lastBidLabel: String? = null; private set

    /** Honor points A=4 K=3 Q=2 J=1 plus 1 per card beyond the 4th in the longest suit. Void/singleton bonus only outside trump. */
    fun points(hand: List<Card>, trump: Suit?): Int {
        var pts = 0
        for (c in hand) pts += when (c.rank) { 14 -> 4; 13 -> 3; 12 -> 2; 11 -> 1; else -> 0 }
        val longest = hand.groupBy { it.suit }.values.maxOfOrNull { it.size } ?: 0
        pts += (longest - 4).coerceAtLeast(0)
        for (suit in Suit.entries) {
            if (suit == trump) continue
            val n = hand.count { it.suit == suit }
            if (trump != null) pts += when (n) { 0 -> 2; 1 -> 1; else -> 0 }
        }
        return pts
    }

    /** Highest level the hand supports in [strain] given [pts]. 0 = pass. */
    private fun levelFor(pts: Int, len: Int, sans: Boolean): Int {
        val byPts = when {
            pts >= 30 -> 7
            pts >= 27 -> 6
            pts >= 24 -> 5
            pts >= 21 -> 4
            pts >= 18 -> 3
            pts >= 15 -> 2
            pts >= 11 -> 1
            else -> 0
        }
        if (sans) return byPts.coerceAtMost(if (pts >= 16) 3 else 1)
        return when {
            len >= 7 -> byPts
            len >= 6 -> byPts.coerceAtMost(4)
            len >= 5 -> byPts.coerceAtMost(2)
            len >= 4 && pts >= 14 -> byPts.coerceAtMost(1)
            else -> 0
        }
    }

    /** Honor points A=4 K=3 Q=2 J=1 for the cards of the hand outside [suit]. */
    fun pointsOutside(hand: List<Card>, suit: Suit): Int {
        var pts = 0
        for (c in hand) if (c.suit != suit) pts += when (c.rank) { 14 -> 4; 13 -> 3; 12 -> 2; 11 -> 1; else -> 0 }
        return pts
    }

    /**
     * True when the bot asks its partner "double?": the opponents hold the current call, the bot holds the FOURTH
     * master of that called suit (the J, with the A K Q all out of its hand) and 9+ points in the rest of its hand.
     */
    fun wantsDouble(round: Round, seat: Int): Boolean {
        val b = round.highBid ?: return false
        if (teamOf(round.bidder) == teamOf(seat)) return false
        val suit = b.strain.trump ?: return false
        val hand = round.hand(seat)
        val inSuit = hand.filter { it.suit == suit }
        val fourthMaster = inSuit.any { it.rank == 11 } && inSuit.none { it.rank >= 12 }
        return fourthMaster && pointsOutside(hand, suit) >= 9
    }

    /**
     * The suit the partner asked for with a first helper: in ITS hand, a suit of 4 or 5 cards holding a master.
     * Best = most cards, then the highest master. Null when the partner has no such suit.
     */
    fun firstHelperSuit(round: Round, partner: Int): Suit? {
        val hand = round.hand(partner)
        return Suit.entries.filter { s -> val g = hand.filter { it.suit == s }; g.size in 4..5 && g.any { it.rank >= 11 } }
            .maxByOrNull { s -> hand.count { it.suit == s } * 100 + hand.filter { it.suit == s }.maxOf { it.rank } }
    }

    /** The bid the bot wants to make, or null to pass. */
    fun chooseBid(round: Round, seat: Int): Bid? {
        lastBidLabel = null
        // A bot never raises its own call: while its own bid is still the highest, it passes.
        if (round.bidder == seat) return null
        // The partner said "first helper": call the suit he asked for, at the level this hand justifies. The level is
        // the hand's own - no floor, and no climbing to beat a call (his 5 Dec 9:43 rule).
        if (round.signals[(seat + 2) % 4] == PassSignal.FIRST_HELPER) {
            val asked = firstHelperSuit(round, (seat + 2) % 4) ?: return null   // nothing to help with: pass
            val hand = round.hand(seat)
            val level = levelFor(points(hand, asked), hand.count { it.suit == asked }, false)
            if (level <= 0) return null
            val bid = Bid(level, Strain.entries[asked.ordinal])
            val high = round.highBid
            if (high != null && bid <= high) return null
            return bid.takeIf { round.allowedByDakek(seat, it) }
        }
        // The partner said HELPER: name our own LONGEST suit, at the level our own hand justifies. The opponents' call
        // and their suit never enter the choice; if that bid does not beat the current call, the bot passes.
        if (round.signals[(seat + 2) % 4] == PassSignal.HELPER ||
            round.signals[(seat + 2) % 4] == PassSignal.JUST_IN_HELPER
        ) {
            val hand = round.hand(seat)
            val strain = bestStrain(hand)
            val trump = strain.trump ?: return null
            val level = levelFor(points(hand, trump), hand.count { it.suit == trump }, false)
            if (level <= 0) return null
            val bid = Bid(level, strain)
            val high = round.highBid
            if (high != null && bid <= high) return null
            return bid.takeIf { round.allowedByDakek(seat, it) }
        }
        val wanted = preferredBid(round, seat)
        if (wanted != null && round.allowedByDakek(seat, wanted)) return wanted
        lastBidLabel = null
        // Dakek restrictions: take the cheapest allowed bid the hand can honestly back up.
        val hand = round.hand(seat)
        return round.legalBidsFor(seat).filter { b -> expectedTricks(hand, b.strain.trump) + 1.5 >= b.tricksNeeded }.minOrNull()
    }

    private fun cheapestIn(round: Round, strain: Strain, maxLevel: Int): Bid? {
        val high = round.highBid
        return (1..maxLevel).map { Bid(it, strain) }.firstOrNull { high == null || it > high }
    }

    private fun preferredBid(round: Round, seat: Int): Bid? {
        val hand = round.hand(seat)
        val high = round.highBid
        val partnerCalled = high != null && round.bidder == (seat + 2) % 4
        val opponentCalled = high != null && !partnerCalled
        val strain = bestStrain(hand)
        val len = hand.groupBy { it.suit }.values.maxOfOrNull { it.size } ?: 0
        val longSuit = len >= 5
        val pickedStrain = if (longSuit || hand.groupBy { it.suit }.values.any { g -> g.size >= 4 && g.any { it.rank >= 11 } }) strain else Strain.SANS
        val sans = pickedStrain == Strain.SANS
        var pts = points(hand, pickedStrain.trump)
        // Competing against a call, or over the partner's call, costs 3 extra points.
        if (partnerCalled || opponentCalled) pts -= 3
        // The dealer speaking last with no call yet takes a little more risk instead of forcing a redeal.
        if (high == null && seat == round.dealer) pts += 1
        val strainLen = if (sans) 0 else hand.count { it.suit == pickedStrain.trump }
        val level = levelFor(pts, strainLen, sans)

        // (3) Partner called, we would only say Just in, but hold another good suit: switch the trump normally.
        if (partnerCalled && Signals.suggest(round, seat) == PassSignal.JUST_IN) {
            val other = Suit.entries.filter { it != round.trump }.maxByOrNull { s -> hand.count { it.suit == s } * 100 + hand.filter { it.suit == s }.sumOf { it.rank } }
            if (other != null) {
                val cards = hand.filter { it.suit == other }
                if (cards.size >= 5 && points(hand, other) >= 11 && cards.any { it.rank >= 11 }) {
                    cheapestIn(round, Strain.entries[other.ordinal], 3)?.let { return it }
                }
            }
        }

        // Normal points bid: the cheapest bid that beats the high bid, never above what the hand supports.
        if (level > 0) {
            // Opening: bid what the hand supports. Over a call: the cheapest bid that beats it.
            val b = if (high == null) Bid(level, pickedStrain) else cheapestIn(round, pickedStrain, level)
            if (b != null) return b
            // Same level in a stronger strain (strains go clubs..spades, then suns).
            var s = pickedStrain
            while (s.ordinal < Strain.SANS.ordinal) {
                s = Strain.entries[s.ordinal + 1]
                val stronger = Bid(level, s)
                if (high == null || stronger > high) return if (sans || hand.count { it.suit == s.trump } >= 4) stronger else null
            }
        }

        // Extra triggers when nobody on our side has called. Honor points: A=4 K=3 Q=2 J=1; "outside" = honor points in the other suits.
        if (!partnerCalled) {
            fun hp(c: Card) = when (c.rank) { 14 -> 4; 13 -> 3; 12 -> 2; 11 -> 1; else -> 0 }
            val total = hand.sumOf { hp(it) }
            val candidates = Suit.entries.mapNotNull { s ->
                val g = hand.filter { it.suit == s }
                val suitPts = g.sumOf { hp(it) }
                val outside = total - suitPts
                val bigMaster = g.any { it.rank >= 13 }
                val masters = g.count { it.rank >= 13 }
                // Case 2: a 5+ card suit headed by an Ace or King. More outside points make the call more likely and the level higher:
                // one master needs 2+ outside to call (two masters: any), level 2 needs 8+ outside (two masters: 6+).
                val case2 = g.size >= 5 && bigMaster && (masters >= 2 || outside >= 2)
                // Case 3: 7+ honor points in a 6+ card suit with 3+ outside; a 4 or 5 card suit with 7+ points needs 8+ outside.
                val case3 = suitPts >= 7 && ((g.size >= 6 && outside >= 3) || (g.size in 4..5 && outside >= 8))
                val level2At = if (masters >= 2) 6 else 8
                if (!(case2 || case3)) null else Triple(s, if (outside >= level2At) 2 else 1, g.size * 100 + suitPts * 10 + masters)
            }.sortedByDescending { it.third }
            for ((s, maxLevel, _) in candidates) cheapestIn(round, Strain.entries[s.ordinal], maxLevel)?.let { return it }
        }

        // (1)(2) Helper call: nobody on our side has called. Call a 4-card suit that holds a master (A, K, Q or J),
        // at level 1, or level 2 to outbid. If two suits qualify, take the one that fits the current bidding best.
        if (!partnerCalled && (pts + (if (high != null) 3 else 0) >= 6 || (high == null && seat == round.dealer))) {
            val qualifying = Suit.entries.filter { s -> val g = hand.filter { it.suit == s }; g.size >= 4 && g.any { it.rank >= 11 } }
                .sortedByDescending { s -> hand.count { it.suit == s } * 100 + hand.filter { it.suit == s }.sumOf { it.rank } }
            for (s in qualifying) {
                val b = cheapestIn(round, Strain.entries[s.ordinal], 2) ?: continue
                lastBidLabel = "HELPER"
                return b
            }
        }
        return null
    }

    // ---- reveal (5 Suns / Kabout against Dakek Zero) ----
    // The bot never gets to look at the partner's hand through the UI; it just takes the option without using it.
    private fun actReveal(round: Round, seat: Int) {
        val partner = round.hand((seat + 2) % 4)
        // Ask for the suits where the partner holds the most points (ties: more cards).
        val picks = Suit.entries.sortedByDescending { s -> partner.filter { it.suit == s }.map { c -> if (c.rank >= 11) c.rank - 10 else 0 }.sum() * 20 + partner.count { it.suit == s } }
            .take(round.revealAllowed).toSet()
        round.reveal(seat, picks)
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

    /** Suits in which [seat] has shown itself void: it discarded a different suit on a led suit. */
    fun knownVoids(round: Round, seat: Int): Set<Suit> {
        val voids = mutableSetOf<Suit>()
        val all = round.tricks.map { it.plays } + listOf(round.currentTrick)
        for (plays in all) {
            if (plays.isEmpty()) continue
            val led = plays[0].second.suit
            plays.forEach { (s, c) -> if (s == seat && c.suit != led) voids.add(led) }
        }
        return voids
    }

    /**
     * Suits [seat] has thrown off ("baskarat"): it could not follow the led suit and discarded a card of another suit.
     * The partner reads that as "do not lead this suit back to me".
     */
    fun discardedSuits(round: Round, seat: Int): Set<Suit> {
        val out = mutableSetOf<Suit>()
        val all = round.tricks.map { it.plays } + listOf(round.currentTrick)
        for (plays in all) {
            if (plays.isEmpty()) continue
            val led = plays[0].second.suit
            plays.forEach { (s, c) -> if (s == seat && c.suit != led) out.add(c.suit) }
        }
        return out
    }

    // ---- card counting ----

    /** Every card that has been played in this round, including the trick in progress. */
    fun playedCards(round: Round): Set<Card> =
        (round.tricks.flatMap { t -> t.plays.map { it.second } } + round.currentTrick.map { it.second }).toSet()

    /** Cards that [seat] cannot see: not played yet and not in its own hand (so held by the other three players). */
    fun unseenCards(round: Round, seat: Int): List<Card> {
        val gone = playedCards(round) + round.hand(seat)
        return Deck.full().filter { it !in gone }
    }

    /**
     * A master is the highest card of its suit still in play, judged from what [seat] has seen:
     * every higher card of the suit has been played or is in [seat]'s own hand.
     */
    fun isMaster(round: Round, seat: Int, card: Card): Boolean =
        unseenCards(round, seat).none { it.suit == card.suit && it.rank > card.rank }

    /**
     * True when the card [seat]'s partner is winning with cannot be beaten by anyone still to play after [seat]:
     * it is a master, and (in a suit that is not trump) no later opponent is known to be void while trumps are still out.
     */
    /**
     * Trumps the two opponents still hold, seen from [seat]'s side: every unseen trump that is not in the partner's
     * own hand. The partner's trumps are never counted, so the bot never pulls them.
     */
    fun opponentTrumps(round: Round, seat: Int): Int {
        val trump = round.trump ?: return 0
        val unseen = unseenCards(round, seat).count { it.suit == trump }
        val partnerHolds = round.hand((seat + 2) % 4).count { it.suit == trump }
        return (unseen - partnerHolds).coerceAtLeast(0)
    }

    /** True when [card] beats [target] on the table: a trump beats a plain card, a higher card of the same suit beats. */
    fun beats(card: Card, target: Card, trump: Suit?): Boolean = when {
        trump != null && card.suit == trump && target.suit != trump -> true
        card.suit != target.suit -> false
        else -> card.rank > target.rank
    }

    /**
     * True when the trick on the table is going to OUR side: the card winning it now is ours and no opponent who still
     * has to play holds a card that beats it. The partner's remaining trumps count as cards that can win it back for us
     * (an opponent that beats the winning card loses the trick again when our partner plays after it with a trump).
     */
    fun trickIsOurs(round: Round, seat: Int): Boolean {
        val trick = round.currentTrick
        if (trick.isEmpty()) return false
        val trump = round.trump
        val winnerSeat = Round.trickWinner(trick, trump)
        if (teamOf(winnerSeat) != teamOf(seat)) return false      // an opponent is winning it right now
        val winnerCard = trick.first { it.first == winnerSeat }.second
        val partner = (seat + 2) % 4
        val partnerToPlay = trick.none { it.first == partner }
        val partnerTrumps = if (partnerToPlay && trump != null) round.hand(partner).count { it.suit == trump } else 0
        val order = listOf(nextSeat(seat), nextSeat(nextSeat(seat)), nextSeat(nextSeat(nextSeat(seat))))
        for (o in order) {
            if (teamOf(o) == teamOf(seat) || trick.any { it.first == o }) continue
            val holds = round.hand(o).any { beats(it, winnerCard, trump) }
            if (!holds) continue
            // It beats the winning card, but our partner plays after it with a trump: the trick comes back to us.
            val partnerAfter = partnerToPlay && partnerTrumps > 0 && order.indexOf(partner) > order.indexOf(o)
            if (!partnerAfter) return false
        }
        return true
    }

    fun partnerWinIsSafe(round: Round, seat: Int): Boolean {
        val trick = round.currentTrick
        if (trick.isEmpty()) return false
        val trump = round.trump
        val winner = Round.trickWinner(trick, trump)
        if (winner != (seat + 2) % 4) return false
        val winCard = trick.first { it.first == winner }.second
        if (!isMaster(round, seat, winCard)) return false
        if (trump == null || winCard.suit == trump) return true
        val led = trick[0].second.suit
        val later = (0..3).filter { o -> teamOf(o) != teamOf(seat) && trick.none { it.first == o } && o != seat }
        val trumpsOut = unseenCards(round, seat).any { it.suit == trump }
        return !(trumpsOut && later.any { led in knownVoids(round, it) })
    }

    /** The card to throw when not winning the trick: the lowest card of a plain suit, keeping trumps; trumps only if nothing else. */
    private fun discard(round: Round, legal: List<Card>): Card {
        val trump = round.trump
        val plain = legal.filter { it.suit != trump }
        val pool = plain.ifEmpty { legal }
        return pool.minWith(compareBy({ it.rank }, { c -> -pool.count { it.suit == c.suit } }))
    }

    private val MAX_TRUMP_LEADS = 3

    fun chooseCard(round: Round, seat: Int): Card {
        val legal = round.legalCards(seat)
        require(legal.isNotEmpty()) { "no legal cards" }
        val trick = round.currentTrick
        val trump = round.trump
        val unseen = unseenCards(round, seat)
        if (trick.isEmpty()) {
            val opponents = (0..3).filter { teamOf(it) != teamOf(seat) }
            val oppVoids = opponents.flatMap { knownVoids(round, it) }.toSet()
            val trumpsOut = trump != null && unseen.any { it.suit == trump }
            // Opponents only: while both of them hold no trump there is nothing left to pull.
            val oppTrumpsLeft = opponentTrumps(round, seat)
            // The partner threw this suit off, so it does not want it led back (trumps are never a "don't lead" suit).
            val partnerAvoid = discardedSuits(round, (seat + 2) % 4).filter { it != trump }.toSet()
            // 0. Declarer side: pull the opponents' trumps first (about 3 trump leads), and only then cash plain-suit masters.
            if (trump != null && oppTrumpsLeft > 0 && teamOf(round.bidder) == teamOf(seat)) {
                val trumpLeads = round.tricks.count { teamOf(it.leader) == teamOf(seat) && it.plays[0].second.suit == trump }
                val myTrumps = legal.filter { it.suit == trump }
                if (trumpLeads < MAX_TRUMP_LEADS && myTrumps.isNotEmpty() &&
                    (myTrumps.size >= 2 || myTrumps.any { isMaster(round, seat, it) })
                ) {
                    // The partner answered "Just in Helper" (two cards with a master): the caller's first lead in the
                    // called suit is its SMALLEST card, so the partner's master wins the trick. High cards come after.
                    val partnerSaid = round.signals[(seat + 2) % 4]
                    if (seat == round.bidder && trumpLeads == 0 && partnerSaid == PassSignal.JUST_IN_HELPER) {
                        return myTrumps.minBy { it.rank }
                    }
                    return myTrumps.maxBy { it.rank }
                }
            }
            // 1. Lead a master of a plain suit that cannot be cut: no opponent is known void in it (or no trumps are left).
            val safeMasters = legal.filter { c ->
                c.suit != trump && c.suit !in partnerAvoid && isMaster(round, seat, c) && (c.suit !in oppVoids || !trumpsOut)
            }
            if (safeMasters.isNotEmpty()) {
                // Lead from the suit where we hold the most cards first, so the long suit keeps running.
                return safeMasters.maxWith(compareBy({ c -> legal.count { it.suit == c.suit } }, { it.rank }))
            }
            // 2. Draw trumps with a master trump while opponents still hold some.
            if (trump != null && oppTrumpsLeft > 0) {
                val myMasterTrump = legal.filter { it.suit == trump && isMaster(round, seat, it) }.maxByOrNull { it.rank }
                if (myMasterTrump != null) return myMasterTrump
            }
            // 3. Otherwise the top card of the longest suit, but not a plain suit an opponent is void in (they would cut it),
            //    and no trump lead either once both opponents are out of trumps: there is nothing left to pull.
            val badSuits = (oppVoids.filter { it != trump } + partnerAvoid).toSet()
            val allSuits = legal.groupBy { it.suit }
            val bySuit = if (trump != null && oppTrumpsLeft == 0 && teamOf(round.bidder) == teamOf(seat))
                allSuits.filterKeys { it != trump }.ifEmpty { allSuits } else allSuits
            val safe = bySuit.filterKeys { it !in badSuits }
            val pool = safe.ifEmpty { bySuit }
            val suit = pool.entries.maxWithOrNull(compareBy({ it.value.size }, { it.value.maxOf { c -> c.rank } }))!!.key
            return pool.getValue(suit).maxBy { it.rank }
        }
        val partner = (seat + 2) % 4
        val winner = Round.trickWinner(trick, trump)
        val partnerWinning = winner == partner
        val toFollow = 3 - trick.size   // players still to play after this seat
        val led = trick[0].second.suit
        val follow = legal.filter { it.suit == led }
        val later = (0..3).filter { o -> trick.none { it.first == o } && o != seat }
        val oppLater = later.filter { teamOf(it) != teamOf(seat) }
        if (follow.isNotEmpty()) {
            // The caller's partner, on the called suit the caller led: take it with the highest card of the suit.
            // It must not duck the trick and must not leave it to the last player.
            if (trump != null && led == trump && trick[0].first == round.bidder && seat == (round.bidder + 2) % 4) {
                return follow.maxBy { it.rank }
            }
            val bestLed = trick.filter { it.second.suit == led }.maxOf { it.second.rank }
            val trumpsInTrick = if (trump == null || led == trump) emptyList() else trick.filter { it.second.suit == trump }
            val winners = if (trumpsInTrick.isEmpty()) follow.filter { it.rank > bestLed } else emptyList()
            if (partnerWinning) {
                if (partnerWinIsSafe(round, seat)) return follow.minBy { it.rank }   // never waste a high card under a safe winner
                // Partner's card can still be beaten and an opponent is still to play: back it up only with a master.
                val masters = winners.filter { isMaster(round, seat, it) }
                return if (oppLater.isNotEmpty() && masters.isNotEmpty()) masters.minBy { it.rank } else follow.minBy { it.rank }
            }
            if (winners.isNotEmpty()) {
                if (toFollow == 0) return winners.minBy { it.rank }     // last to play: the cheapest winner is enough
                val masters = winners.filter { isMaster(round, seat, it) }
                // A master wins for sure (unless cut): spend the lowest one. Otherwise go high to have the best chance.
                return if (masters.isNotEmpty()) masters.minBy { it.rank } else winners.maxBy { it.rank }
            }
            return follow.minBy { it.rank }
        }
        // Void in the led suit.
        val trumps = if (trump == null) emptyList() else legal.filter { it.suit == trump }
        if (trumps.isEmpty()) return discard(round, legal)
        // The trick is going to our side (the partner's card cannot be beaten by an opponent still to play, or our
        // partner wins it back with a trump): keep the trump and throw a plain card.
        if (trickIsOurs(round, seat)) return discard(round, legal)
        // The trick is going to the opponents: cut it with the cheapest trump that wins it.
        val bestOnTable = trick.map { it.second }.maxWithOrNull(
            compareBy({ c -> if (trump != null && c.suit == trump) 1 else 0 }, { it.rank })
        )!!
        val winningTrumps = trumps.filter { beats(it, bestOnTable, trump) }
        return winningTrumps.minByOrNull { it.rank } ?: discard(round, legal)
    }
}
