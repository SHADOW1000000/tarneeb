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

enum class Phase { BIDDING, REVEAL, DOUBLING, PLAYING, FINISHED, REDEAL }

class IllegalMoveException(message: String) : Exception(message)

/** What a player says when passing: nothing, "Helper" (I have help for you) or "Just in". */
/**
 * What a player says instead of a plain pass while the partner holds the call.
 * HELPER: 3+ cards of the called suit including a master. JUST_IN_HELPER: exactly 2 cards, one of them a master.
 * JUST_IN: exactly 2 cards with no master, or a single master card. NONE: a plain pass.
 */
enum class PassSignal { NONE, HELPER, JUST_IN, JUST_IN_HELPER, FIRST_HELPER }
