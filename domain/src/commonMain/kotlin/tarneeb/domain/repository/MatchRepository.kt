package tarneeb.domain.repository

import tarneeb.domain.model.RoundScore
import tarneeb.domain.model.MatchMode

/** Port implemented by the data layer (local storage now, Firebase later). Domain never knows how. */
data class MatchRecord(val id: String, val mode: MatchMode, val scores: List<Int>, val winnerTeam: Int?, val rounds: List<RoundScore>)

interface MatchRepository {
    suspend fun save(record: MatchRecord)
    suspend fun get(id: String): MatchRecord?
    suspend fun all(): List<MatchRecord>
}
