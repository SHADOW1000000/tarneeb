package tarneeb.domain.model

/** Trump choice of a bid. SANS means no trump. Order: clubs < diamonds < hearts < spades < sans. */
enum class Strain { CLUBS, DIAMONDS, HEARTS, SPADES, SANS;
    val trump: Suit? get() = if (this == SANS) null else Suit.entries[ordinal]
}

/**
 * A bid. [level] 1..6 means the bidder's team must take 6+level tricks (1 = 7 tricks ... 6 = 12 tricks).
 * [level] 7 is "kabout": all 13 tricks.
 */
data class Bid(val level: Int, val strain: Strain) : Comparable<Bid> {
    init { require(level in 1..7) { "bid level must be 1..7" } }
    val tricksNeeded: Int get() = if (level == 7) 13 else 6 + level
    val isKabout: Boolean get() = level == 7
    private val strength: Int get() = level * 5 + strain.ordinal
    override fun compareTo(other: Bid) = strength.compareTo(other.strength)
    override fun toString() = (if (isKabout) "Kabout" else "$level") + " " + strain
}

enum class Phase { BIDDING, DOUBLING, PLAYING, FINISHED, REDEAL }

class IllegalMoveException(message: String) : Exception(message)
