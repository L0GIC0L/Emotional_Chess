package com.emotionalchess.record

import com.emotionalchess.ui.TextStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The game that is being played, and the last ones that ended, the newest first. [scores] are the numbers of many more; null in
 * what 2.6 and earlier wrote.
 */
@Serializable
data class Book(val current: Record? = null, val games: List<Record> = emptyList(), val scores: List<Score>? = null)

/** Keeps the [Book] in a place of its own, one write at a time. Without a [storage] it is forgotten. */
class GameBook(private val storage: TextStorage? = null) {
    private val json = Json { ignoreUnknownKeys = true }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    fun load(): Book = runCatching { json.decodeFromString<Book>(storage?.read()!!) }.getOrDefault(Book())

    fun save(book: Book) {
        val to = storage ?: return
        scope.launch { runCatching { to.write(json.encodeToString(Book.serializer(), book)) } }
    }

    companion object {
        const val MOST_GAMES = 30
        const val MOST_SCORES = 1000
    }
}
