package tarneeb.domain.model

import kotlin.random.Random

/** Suits ordered from weakest to strongest for bidding: clubs < diamonds < hearts < spades. */
enum class Suit { CLUBS, DIAMONDS, HEARTS, SPADES }

/** Rank 2..14 (11=J, 12=Q, 13=K, 14=A). Ace is high. */
data class Card(val suit: Suit, val rank: Int) {
    init { require(rank in 2..14) { "bad rank $rank" } }
    override fun toString() = "${"??23456789TJQKA"[rank]}${"CDHS"[suit.ordinal]}"
}

object Deck {
    fun full(): List<Card> = Suit.entries.flatMap { s -> (2..14).map { Card(s, it) } }

    /** Shuffles with the given random source and deals 13 cards to each of 4 seats. */
    fun deal(random: Random): List<List<Card>> {
        val d = full().shuffled(random)
        return List(4) { seat -> d.subList(seat * 13, seat * 13 + 13).sortedWith(compareBy({ it.suit }, { it.rank })) }
    }
}

/** Seats 0..3 go clockwise. Teams: seats 0 and 2 are team 0, seats 1 and 3 are team 1. */
fun teamOf(seat: Int) = seat % 2
fun nextSeat(seat: Int) = (seat + 1) % 4

/** Display order of the human hand: spades, hearts, diamonds, clubs; high to low inside each suit. */
object HandOrder {
    private val suitOrder = listOf(Suit.SPADES, Suit.HEARTS, Suit.CLUBS, Suit.DIAMONDS)
    fun sorted(hand: List<Card>): List<Card> =
        hand.sortedWith(compareBy<Card>({ suitOrder.indexOf(it.suit) }, { -it.rank }))
}
