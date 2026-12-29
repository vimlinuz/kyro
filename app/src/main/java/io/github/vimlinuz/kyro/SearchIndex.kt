package io.github.vimlinuz.kyro

internal class SearchIndex<T>(
    entries: List<T>,
    frequency: (T) -> Long = { 0L },
    aliases: (T) -> Set<String> = { emptySet() },
    name: (T) -> String,
) {
    private data class Entry<T>(
        val app: T,
        val label: String,
        val names: List<String>,
        val count: Long,
    )

    private val names = entries.map { Entry(it, name(it).lowercase(), aliases(it).map(String::lowercase), frequency(it)) }

    fun find(input: String): List<T> {
        val query = input.trim().lowercase()
        if (query.isEmpty()) return names.map { it.app }
        return names
            .mapNotNull { entry ->
                val label = entry.label
                val rank =
                    when {
                        label == query -> 0
                        label.startsWith(query) -> 1
                        label.indices.any { it > 0 && !label[it - 1].isLetterOrDigit() && label.startsWith(query, it) } -> 2
                        entry.names.any { it.startsWith(query) } -> 3
                        query in label -> 4
                        query.length > 1 && label.containsInOrder(query) -> 5
                        else -> return@mapNotNull null
                    }
                entry to rank
            }.sortedWith(compareBy<Pair<Entry<T>, Int>> { it.second }.thenByDescending { it.first.count })
            .map { it.first.app }
    }

    private fun String.containsInOrder(query: String): Boolean {
        var next = 0
        for (character in this) {
            if (query[next] == character && ++next == query.length) return true
        }
        return false
    }
}
