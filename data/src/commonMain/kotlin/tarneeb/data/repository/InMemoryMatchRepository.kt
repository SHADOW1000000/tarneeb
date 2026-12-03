package tarneeb.data.repository

import tarneeb.domain.repository.MatchRecord
import tarneeb.domain.repository.MatchRepository

/** Placeholder implementation. Replace or add Room/SQLDelight/Firebase implementations here later. */
class InMemoryMatchRepository : MatchRepository {
    private val store = LinkedHashMap<String, MatchRecord>()
    override suspend fun save(record: MatchRecord) { store[record.id] = record }
    override suspend fun get(id: String) = store[id]
    override suspend fun all() = store.values.toList()
}
