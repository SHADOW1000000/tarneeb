package tarneeb.domain.model

import kotlin.random.Random

/** Match target: first to +target wins, or a team at -target loses. Egyptian modes: 31, 41, 61. */
enum class MatchMode(val target: Int) { M31(31), M41(41), M61(61) }

/** A whole match: deals hands, rotates the dealer, accumulates scores, decides the winner. */
class Match(val mode: MatchMode, val seed: Long = Random.nextLong(), val firstDealer: Int = 0,
    /** Seat whose winning bid is not closed until it confirms (the human). -1 = bidding closes automatically. */
    val confirmSeat: Int = -1,
) {
    private val random = Random(seed)
    val scores = IntArray(2)
    val history = mutableListOf<RoundScore>()
    /** Moves of every completed (or redealt) round, oldest first. With [seed] and the current round's moves this is the whole match. */
    val roundMoves = mutableListOf<List<String>>()
    var dealer = firstDealer; private set
    var winner: Int? = null; private set
    var round: Round = newRound(); private set

    private fun newRound() = Round(Deck.deal(random), dealer, confirmSeat = confirmSeat)

    private var scoredRound: Round? = null

    /** True once the current round's score has been applied to the match. */
    fun hasScoredCurrentRound(): Boolean = scoredRound === round

    /**
     * Applies the finished round's score and decides the winner, WITHOUT dealing the next round: the table stops on
     * the round result until the player asks for the next deal (his 8:53 request). Calling it twice for the same round
     * does nothing.
     */
    fun applyRoundScore() {
        if (scoredRound === round) return
        val finishedMoves = round.moves.toList()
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
        roundMoves.add(finishedMoves)
        scoredRound = round
    }

    /** Deals the next round after the result screen. Does nothing once the match is won. */
    fun dealNext() {
        if (winner == null) { dealer = nextSeat(dealer); round = newRound() }
    }

    /** Applies the score and deals the next round in one step, for callers that do not stop for a result screen. */
    fun completeRound() {
        applyRoundScore()
        dealNext()
    }

    /** Abandons the current round and deals a new one for the same dealer. Scores do not change. */
    fun restartRound() {
        if (winner != null) return
        roundMoves.add(listOf("!"))
        round = newRound()
    }

    /** Text form of the whole match so far (for saving). One key per line. */
    fun encode(): String = buildString {
        appendLine("seed=$seed")
        appendLine("mode=${mode.name}")
        appendLine("firstDealer=$firstDealer")
        appendLine("confirmSeat=$confirmSeat")
        roundMoves.forEach { appendLine("round=" + it.joinToString(";")) }
        appendLine("current=" + round.moves.joinToString(";"))
    }

    companion object {
        /** Rebuilds a match from [encode] output, or null when the text is not a valid match. */
        fun decode(text: String): Match? = try {
            val lines = text.lines().filter { it.contains('=') }.map { it.substringBefore('=') to it.substringAfter('=') }
            val m = Match(
                MatchMode.valueOf(lines.first { it.first == "mode" }.second),
                lines.first { it.first == "seed" }.second.toLong(),
                lines.first { it.first == "firstDealer" }.second.toInt(),
                lines.firstOrNull { it.first == "confirmSeat" }?.second?.toInt() ?: -1,
            )
            fun moves(v: String) = if (v.isBlank()) emptyList() else v.split(";")
            for ((k, v) in lines) if (k == "round") { if (v == "!") m.restartRound() else { moves(v).forEach { m.round.replay(it) }; m.completeRound() } }
            if (m.winner == null) moves(lines.first { it.first == "current" }.second).forEach { m.round.replay(it) }
            m
        } catch (e: Exception) { null }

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
