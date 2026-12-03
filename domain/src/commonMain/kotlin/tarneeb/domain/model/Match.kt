package tarneeb.domain.model

import kotlin.random.Random

/** Match target: first to +target wins, or a team at -target loses. Egyptian modes: 31, 41, 61. */
enum class MatchMode(val target: Int) { M31(31), M41(41), M61(61) }

/** A whole match: deals hands, rotates the dealer, accumulates scores, decides the winner. */
class Match(val mode: MatchMode, seed: Long = Random.nextLong(), firstDealer: Int = 0) {
    private val random = Random(seed)
    val scores = IntArray(2)
    val history = mutableListOf<RoundScore>()
    var dealer = firstDealer; private set
    var winner: Int? = null; private set
    var round: Round = newRound(); private set

    private fun newRound() = Round(Deck.deal(random), dealer)

    /** Call after the current round is FINISHED or REDEAL. Applies the score and starts the next round. */
    fun completeRound() {
        when (round.phase) {
            Phase.REDEAL -> {}
            Phase.FINISHED -> {
                val s = round.score!!
                history.add(s)
                for (t in 0..1) scores[t] += s.points[t]
                winner = decideWinner(scores[0], scores[1], mode.target)
            }
            else -> throw IllegalMoveException("round not finished")
        }
        if (winner == null) { dealer = nextSeat(dealer); round = newRound() }
    }

    companion object {
        /** A team at >= target wins (checked first). Otherwise a team at <= -target loses, so the other wins. */
        fun decideWinner(a: Int, b: Int, target: Int): Int? = when {
            a >= target && b >= target -> if (a >= b) 0 else 1
            a >= target -> 0
            b >= target -> 1
            a <= -target -> 1
            b <= -target -> 0
            else -> null
        }
    }
}
