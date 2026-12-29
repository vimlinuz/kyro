package io.github.vimlinuz.kyro

internal data class Slot(
    val id: Int,
    val height: Int,
)

internal fun slots(raw: String?): List<Slot> =
    raw
        .orEmpty()
        .split(',')
        .mapNotNull {
            val id = it.substringBefore(':').toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val height = it.substringAfter(':', "").toIntOrNull() ?: return@mapNotNull null
            Slot(id, height.coerceIn(48, 900))
        }.distinctBy { it.id }

internal fun List<Slot>.encodeSlots() = joinToString(",") { "${it.id}:${it.height}" }

internal fun List<Slot>.move(
    id: Int,
    by: Int,
): List<Slot> {
    val from = indexOfFirst { it.id == id }
    if (from < 0 || from + by !in indices) return this
    return toMutableList().apply { add(from + by, removeAt(from)) }
}
