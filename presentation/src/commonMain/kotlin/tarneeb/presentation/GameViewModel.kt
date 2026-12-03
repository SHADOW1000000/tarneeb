package tarneeb.presentation

import tarneeb.data.repository.InMemoryMatchRepository
import tarneeb.domain.model.*
import tarneeb.domain.usecase.*

/** UI state for a game screen. A Compose/SwiftUI screen will observe this later. */
data class GameUiState(val phase: Phase, val turn: Int, val scores: List<Int>, val winner: Int?)

/** Plain state holder (no Android classes yet). Wire to a Compose ViewModel in the app module. */
class GameViewModel(mode: MatchMode = MatchMode.M31, seed: Long = 1L) {
    private val repository = InMemoryMatchRepository()   // later: injected, e.g. Firebase-backed
    private val match = StartMatchUseCase()(mode, seed)
    private val complete = CompleteRoundUseCase(repository)

    fun state() = GameUiState(match.round.phase, match.round.turn, match.scores.toList(), match.winner)
}
