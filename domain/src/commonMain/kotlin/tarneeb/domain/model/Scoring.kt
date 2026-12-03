package tarneeb.domain.model

/** Multiplier from Double (x2, by an opponent) and Redouble (x4, by the bidder). */
enum class Multiplier(val value: Int) { NORMAL(1), DOUBLED(2), REDOUBLED(4) }

data class RoundScore(
    val bidderTeam: Int,
    val bid: Bid,
    val multiplier: Multiplier,
    val bidderTricks: Int,
    val success: Boolean,
    val massive: Boolean,
    /** Points added to each team (index = team), may be negative. */
    val points: List<Int>,
)

object Scoring {
    /**
     * Success (bidder took >= needed): bidder +tricks*m, opponents 0.
     * Failure: bidder -(needed)*m, opponents +their tricks.
     * Massive (bid level >= 2, doubled or not, opponents took >= needed): opponents +their tricks*m.
     */
    fun score(bidderTeam: Int, bid: Bid, multiplier: Multiplier, bidderTricks: Int): RoundScore {
        require(bidderTricks in 0..13)
        val m = multiplier.value
        val need = bid.tricksNeeded
        val oppTricks = 13 - bidderTricks
        val success = bidderTricks >= need
        val massive = !success && bid.level >= 2 && oppTricks >= need
        val bidderPts: Int
        val oppPts: Int
        if (success) {
            bidderPts = bidderTricks * m; oppPts = 0
        } else {
            bidderPts = -need * m
            oppPts = if (massive) oppTricks * m else oppTricks
        }
        val pts = MutableList(2) { 0 }
        pts[bidderTeam] = bidderPts
        pts[1 - bidderTeam] = oppPts
        return RoundScore(bidderTeam, bid, multiplier, bidderTricks, success, massive, pts)
    }
}
