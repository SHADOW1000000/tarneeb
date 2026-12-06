package tarneeb.domain.usecase

import tarneeb.domain.model.*
import tarneeb.domain.repository.MatchRecord
import tarneeb.domain.repository.MatchRepository

/** Starts a new match in the chosen mode (31, 41 or 61). */
class StartMatchUseCase { operator fun invoke(mode: MatchMode, seed: Long, confirmSeat: Int = -1): Match = Match(mode, seed, confirmSeat = confirmSeat) }

class PlaceBidUseCase { operator fun invoke(round: Round, seat: Int, bid: Bid) = round.bid(seat, bid) }
class PassBidUseCase { operator fun invoke(round: Round, seat: Int) = round.pass(seat) }
class PlayCardUseCase { operator fun invoke(round: Round, seat: Int, card: Card) = round.play(seat, card) }
class GetLegalCardsUseCase { operator fun invoke(round: Round, seat: Int): List<Card> = round.legalCards(seat) }

/** Applies a finished round's score without dealing the next round; stores the result when the match ends. */
class ScoreRoundUseCase(private val repository: MatchRepository) {
    suspend operator fun invoke(matchId: String, match: Match) {
        if (match.hasScoredCurrentRound()) return
        match.applyRoundScore()
        if (match.winner != null) {
            repository.save(MatchRecord(matchId, match.mode, match.scores.toList(), match.winner, match.history.toList()))
        }
    }
}

/** Applies a finished round to the match and stores the result when the match ends. */
class CompleteRoundUseCase(private val repository: MatchRepository) {
    suspend operator fun invoke(matchId: String, match: Match) {
        match.completeRound()
        if (match.winner != null) {
            repository.save(MatchRecord(matchId, match.mode, match.scores.toList(), match.winner, match.history.toList()))
        }
    }
}

class DoubleUseCase { operator fun invoke(round: Round, seat: Int) = round.double(seat) }
class RedoubleUseCase { operator fun invoke(round: Round, seat: Int) = round.redouble(seat) }
class DeclineDoubleUseCase { operator fun invoke(round: Round, seat: Int) = round.declineDouble(seat) }
