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
        val words: List<String>,
    )

    private val original = entries.toList()
    private val names =
        entries
            .map {
                val label = name(it).lowercase()
                val names = aliases(it).map(String::lowercase)
                Entry(it, label, names, frequency(it), label.split(' ', '-', '.') + names)
            }.sortedByDescending { it.count }

    fun find(input: String): List<T> {
        val query = input.trim().lowercase()
        if (query.isEmpty()) return original
        // Frequency order is stable within each tier. Avoid sorting and boxing every match per key.
        val tiers = List(7) { mutableListOf<T>() }
        for (entry in names) {
            val label = entry.label
            val rank =
                when {
                    label == query -> 0
                    label.startsWith(query) -> 1
                    label.indices.any { it > 0 && !label[it - 1].isLetterOrDigit() && label.startsWith(query, it) } -> 2
                    entry.names.any { it.startsWith(query) } -> 3
                    query in label -> 4
                    query.length > 1 && label.containsInOrder(query) -> 5
                    query.length >= 4 && entry.words.any { it.oneEditFrom(query) } -> 6
                    else -> continue
                }
            tiers[rank].add(entry.app)
        }
        return tiers.flatten()
    }

    private fun String.containsInOrder(query: String): Boolean {
        var next = 0
        for (character in this) {
            if (query[next] == character && ++next == query.length) return true
        }
        return false
    }
}

// One insertion, deletion, substitution or adjacent transposition. No distance matrix per keystroke.
private fun String.oneEditFrom(other: String): Boolean {
    if (kotlin.math.abs(length - other.length) > 1) return false
    val n = minOf(length, other.length)
    var i = 0
    while (i < n && this[i] == other[i]) i++
    if (i == n) return true
    if (length != other.length) return regionMatches(i + if (length > n) 1 else 0, other, i + if (other.length > n) 1 else 0, n - i)
    return regionMatches(i + 1, other, i + 1, n - i - 1) ||
        (i + 1 < n && this[i] == other[i + 1] && this[i + 1] == other[i] && regionMatches(i + 2, other, i + 2, n - i - 2))
}

// Prefer a contiguous match. Alias-only and typo matches may have no visible span.
internal fun matchRanges(
    label: String,
    input: String,
): List<IntRange> {
    val term = input.trim()
    if (term.isEmpty()) return emptyList()
    val start = label.indexOf(term, ignoreCase = true)
    if (start >= 0) return listOf(start until start + term.length)
    val ranges = mutableListOf<IntRange>()
    var next = 0
    for (character in term) {
        val index = label.indexOf(character, next, ignoreCase = true)
        if (index < 0) return emptyList()
        ranges.add(index..index)
        next = index + 1
    }
    return ranges
}
