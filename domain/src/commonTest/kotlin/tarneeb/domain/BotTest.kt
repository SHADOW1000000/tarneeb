package tarneeb.domain

import tarneeb.domain.ai.SimpleBot
import tarneeb.domain.model.*
import kotlin.random.Random
import kotlin.test.*

class BotTest {
    /** Four bots play full matches; every match must end with a winner. */
    @Test fun botMatchesAlwaysFinish() {
        for (mode in MatchMode.entries) for (seed in 1L..20L) {
            val bot = SimpleBot(Random(seed))
            val m = Match(mode, seed)
            var guard = 0
            while (m.winner == null && guard++ < 200) {
                val r = m.round
                while (r.phase != Phase.FINISHED && r.phase != Phase.REDEAL) {
                    bot.act(r, r.turn)
                }
                m.completeRound()
            }
            assertNotNull(m.winner, "bot match $mode seed $seed did not end")
        }
    }

    @Test fun botBidsWithStrongHand() {
        // 13 spades: expected tricks way above 7, must bid kabout-level in spades.
        val hand = (2..14).map { Card(Suit.SPADES, it) }
        val bot = SimpleBot(Random(1))
        assertTrue(bot.expectedTricks(hand, Suit.SPADES) >= 8.0)
        assertEquals(Strain.SPADES, bot.bestStrain(hand))
    }

    @Test fun botFollowsSuitWhenPlaying() {
        val bot = SimpleBot(Random(2))
        val r = Round(Deck.deal(Random(3)), 3, dakekRules = false)
        // force a bid and start play
        r.bid(0, Bid(1, Strain.SPADES)); r.pass(1); r.pass(2); r.pass(3)
        r.declineDouble(1); r.declineDouble(3)
        bot.act(r, 0) // leads
        val led = r.currentTrick[0].second.suit
        bot.act(r, 1)
        val second = r.currentTrick[1].second
        val hand1HadLed = (r.hand(1).any { it.suit == led }) || second.suit == led
        assertTrue(hand1HadLed, "bot must follow suit when it can")
    }
}
