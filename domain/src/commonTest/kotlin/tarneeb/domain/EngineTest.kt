package tarneeb.domain

import tarneeb.domain.model.*
import kotlin.random.Random
import kotlin.test.*

class EngineTest {
    private fun b(l: Int, s: Strain) = Bid(l, s)

    @Test fun bidTricksNeeded() {
        assertEquals(7, b(1, Strain.CLUBS).tricksNeeded)
        assertEquals(8, b(2, Strain.CLUBS).tricksNeeded)
        assertEquals(12, b(6, Strain.SANS).tricksNeeded)
        assertEquals(13, b(7, Strain.CLUBS).tricksNeeded)
    }

    @Test fun suitOrderAndRaises() {
        assertTrue(b(1, Strain.DIAMONDS) > b(1, Strain.CLUBS))
        assertTrue(b(1, Strain.HEARTS) > b(1, Strain.DIAMONDS))
        assertTrue(b(1, Strain.SPADES) > b(1, Strain.HEARTS))
        assertTrue(b(1, Strain.SANS) > b(1, Strain.SPADES))
        assertTrue(b(2, Strain.CLUBS) > b(1, Strain.SANS))
        assertTrue(b(7, Strain.CLUBS) > b(6, Strain.SANS))
    }

    @Test fun deckAndDeal() {
        assertEquals(52, Deck.full().toSet().size)
        val h = Deck.deal(Random(1))
        assertEquals(52, h.flatten().toSet().size)
        assertTrue(h.all { it.size == 13 })
    }

    private fun round(dealer: Int = 3) = Round(Deck.deal(Random(7)), dealer, dakekRules = false)

    @Test fun allPassIsRedeal() {
        val r = round()
        repeat(4) { r.pass(r.turn) }
        assertEquals(Phase.REDEAL, r.phase)
    }

    @Test fun biddingEndsAfterThreePassesAndPassedPlayerCanBidAgain() {
        val r = round() // dealer 3, seat 0 starts
        r.bid(0, b(1, Strain.CLUBS))
        r.pass(1)
        r.bid(2, b(1, Strain.HEARTS))
        r.pass(3)
        r.bid(0, b(2, Strain.CLUBS)) // seat 0 bids again
        r.pass(1); r.pass(2)
        assertEquals(Phase.BIDDING, r.phase)
        r.pass(3)
        assertEquals(Phase.DOUBLING, r.phase)
        assertEquals(0, r.bidder)
    }

    @Test fun mustRaiseAndTurnOrder() {
        val r = round()
        r.bid(0, b(2, Strain.SPADES))
        assertFailsWith<IllegalMoveException> { r.bid(1, b(2, Strain.HEARTS)) }
        assertFailsWith<IllegalMoveException> { r.bid(2, b(3, Strain.CLUBS)) } // not seat 2's turn
        r.bid(1, b(2, Strain.SANS))
    }

    private fun toPlay(mult: Int = 0): Round {
        val r = round()
        r.bid(0, b(1, Strain.SPADES)); r.pass(1); r.pass(2); r.pass(3)
        when (mult) {
            0 -> { r.declineDouble(1); r.declineDouble(3) }
            1 -> { r.double(1); r.declineDouble(0) }
            2 -> { r.double(1); r.redouble(0) }
        }
        assertEquals(Phase.PLAYING, r.phase)
        return r
    }

    @Test fun doubleFlow() {
        assertEquals(Multiplier.NORMAL, toPlay(0).multiplier)
        assertEquals(Multiplier.DOUBLED, toPlay(1).multiplier)
        assertEquals(Multiplier.REDOUBLED, toPlay(2).multiplier)
        val r = round(); r.bid(0, b(1, Strain.CLUBS)); r.pass(1); r.pass(2); r.pass(3)
        assertFailsWith<IllegalMoveException> { r.double(2) }
    }

    @Test fun bidderLeadsAndMustFollowSuit() {
        val r = toPlay()
        assertEquals(0, r.turn)
        val lead = r.hand(0).first()
        r.play(0, lead)
        val h1 = r.hand(1)
        if (h1.any { it.suit == lead.suit }) {
            val off = h1.first { it.suit != lead.suit }
            assertFailsWith<IllegalMoveException> { r.play(1, off) }
        }
    }

    @Test fun noForcedTrumpWhenVoid() {
        val hands = listOf(
            listOf(Card(Suit.CLUBS, 14)) + (2..13).map { Card(Suit.DIAMONDS, it) },
            (2..14).map { Card(Suit.HEARTS, it) },
            (2..14).map { Card(Suit.SPADES, it) },
            (2..13).map { Card(Suit.CLUBS, it) } + Card(Suit.DIAMONDS, 14),
        )
        val r = Round(hands, 3, dakekRules = false)
        r.bid(0, b(1, Strain.SPADES)); r.pass(1); r.pass(2); r.pass(3); r.declineDouble(1); r.declineDouble(3)
        r.play(0, Card(Suit.CLUBS, 14))
        assertEquals(13, r.legalCards(1).size) // no clubs: any card is legal, trump not forced
        r.play(1, Card(Suit.HEARTS, 2))
        assertEquals(1, r.currentTrick.size.minus(1))
    }

    @Test fun trickWinnerRules() {
        val plays = listOf(0 to Card(Suit.CLUBS, 10), 1 to Card(Suit.CLUBS, 14), 2 to Card(Suit.HEARTS, 2), 3 to Card(Suit.SPADES, 3))
        assertEquals(1, Round.trickWinner(plays, null))              // sans: highest of led suit
        assertEquals(2, Round.trickWinner(plays, Suit.HEARTS))       // trump hearts
        assertEquals(3, Round.trickWinner(plays, Suit.SPADES))
        assertEquals(1, Round.trickWinner(plays, Suit.DIAMONDS))     // nobody has trump
    }

    @Test fun scoreSuccess() {
        val s = Scoring.score(0, b(1, Strain.CLUBS), Multiplier.NORMAL, 9)
        assertTrue(s.success); assertEquals(listOf(9, 0), s.points)
        assertEquals(listOf(18, 0), Scoring.score(0, b(1, Strain.CLUBS), Multiplier.DOUBLED, 9).points)
        assertEquals(listOf(36, 0), Scoring.score(0, b(1, Strain.CLUBS), Multiplier.REDOUBLED, 9).points)
        assertEquals(listOf(0, 13), Scoring.score(1, b(7, Strain.SANS), Multiplier.NORMAL, 13).points)
    }

    @Test fun scoreFailure() {
        val s = Scoring.score(1, b(1, Strain.CLUBS), Multiplier.NORMAL, 5)
        assertFalse(s.success); assertEquals(listOf(8, -7), s.points)
        // Doubled failure, bid 1: bidder -7*2, opponents their tricks (no massive for level 1)
        val d = Scoring.score(0, b(1, Strain.CLUBS), Multiplier.DOUBLED, 5)
        assertEquals(listOf(-14, 8), d.points); assertFalse(d.massive)
    }

    @Test fun massiveExamplesFromUser() {
        // Bid 2 (8 tricks), doubled; opponents take 8 -> bidder -16, opponents +16
        val a = Scoring.score(0, b(2, Strain.CLUBS), Multiplier.DOUBLED, 5)
        assertTrue(a.massive); assertEquals(listOf(-16, 16), a.points)
        // opponents take 9 -> +18
        val c = Scoring.score(0, b(2, Strain.CLUBS), Multiplier.DOUBLED, 4)
        assertEquals(listOf(-16, 18), c.points)
        // Bid 2 failing with opponents below 8 tricks: not massive
        val n = Scoring.score(0, b(2, Strain.CLUBS), Multiplier.DOUBLED, 7)
        assertFalse(n.massive); assertEquals(listOf(-16, 6), n.points)
    }

    @Test fun matchWinnerRules() {
        assertNull(Match.decideWinner(30, 10, 31))
        assertEquals(0, Match.decideWinner(31, 10, 31))
        assertEquals(1, Match.decideWinner(10, 41, 41))
        assertEquals(1, Match.decideWinner(-31, 5, 31))
        assertEquals(0, Match.decideWinner(5, -61, 61))
    }

    /** Plays whole random matches with random legal moves and checks nothing breaks. */
    @Test fun randomMatchesAlwaysFinish() {
        for (mode in MatchMode.entries) for (seed in 1L..30L) {
            val rnd = Random(seed)
            val m = Match(mode, seed)
            var guard = 0
            while (m.winner == null && guard++ < 2000) {
                val r = m.round
                while (r.phase != Phase.FINISHED && r.phase != Phase.REDEAL) {
                    when (r.phase) {
                        Phase.BIDDING -> if (r.highBid == null && rnd.nextInt(3) > 0 || r.highBid != null && rnd.nextInt(3) > 0 || r.legalBids().isEmpty())
                            r.pass(r.turn) else r.bid(r.turn, r.legalBids().random(rnd))
                        Phase.DOUBLING -> when {
                            teamOf(r.turn) == teamOf(r.bidder) && r.multiplier == Multiplier.DOUBLED ->
                                if (rnd.nextBoolean()) r.redouble(r.turn) else r.declineDouble(r.turn)
                            else -> if (rnd.nextInt(4) == 0) r.double(r.turn) else r.declineDouble(r.turn)
                        }
                        Phase.REVEAL -> if (rnd.nextBoolean()) r.skipReveal(r.turn) else r.reveal(r.turn, Suit.entries.shuffled(rnd).take(r.revealAllowed).toSet())
                        Phase.PLAYING -> r.play(r.turn, r.legalCards(r.turn).random(rnd))
                        else -> error("unreachable")
                    }
                }
                if (r.phase == Phase.FINISHED) assertEquals(13, r.tricksWon.sum())
                m.completeRound()
            }
            assertNotNull(m.winner, "match $mode seed $seed did not end")
        }
    }
}
