package io.github.vimlinuz.kyro

internal class SearchIndex<T>(
    entries: List<T>,
    private val frequency: (T) -> Long = { 0L },
    name: (T) -> String,
) {
    private val names = entries.map { it to name(it).lowercase() }

    fun find(input: String): List<T> {
        val query = input.trim().lowercase()
        if (query.isEmpty()) return names.map { it.first }
        return names
            .mapNotNull { (app, label) ->
                val rank =
                    when {
                        label == query -> 0
                        label.startsWith(query) -> 1
                        label.indices.any { it > 0 && !label[it - 1].isLetterOrDigit() && label.startsWith(query, it) } -> 2
                        query in label -> 3
                        query.length > 1 && label.containsInOrder(query) -> 4
                        else -> return@mapNotNull null
                    }
                app to rank
            }.sortedWith(compareBy<Pair<T, Int>> { it.second }.thenByDescending { frequency(it.first) })
            .map { it.first }
    }

    private fun String.containsInOrder(query: String): Boolean {
        var next = 0
        for (character in this) {
            if (query[next] == character && ++next == query.length) return true
        }
        return false
    }
}
