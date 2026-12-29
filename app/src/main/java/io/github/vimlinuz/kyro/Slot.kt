package io.github.vimlinuz.kyro

import kotlin.math.roundToInt

internal enum class Placement { Start, Center, End }

internal data class Slot(
    val id: Int,
    val height: Int,
    val width: Int = 0,
    val stack: Int = 0,
    val placement: Placement = Placement.Center,
)

internal fun slots(raw: String?): List<Slot> =
    raw
        .orEmpty()
        .split(',')
        .mapNotNull {
            val id = it.substringBefore(':').toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val height = it.substringAfter(':', "").substringBefore(':').toIntOrNull() ?: return@mapNotNull null
            val parts = it.split(':')
            val width = parts.getOrNull(2)?.toIntOrNull() ?: 0
            val stack = parts.getOrNull(3)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val placement = Placement.entries.firstOrNull { p -> p.name == parts.getOrNull(4) } ?: Placement.Center
            Slot(id, height.coerceIn(48, 900), width.coerceAtLeast(0), stack, placement)
        }.distinctBy { it.id }

internal fun List<Slot>.encodeSlots() = joinToString(",") { "${it.id}:${it.height}:${it.width}:${it.stack}:${it.placement}" }

internal fun List<Slot>.move(
    id: Int,
    by: Int,
): List<Slot> {
    val from = indexOfFirst { it.id == id }
    if (from < 0 || from + by !in indices) return this
    return toMutableList().apply { add(from + by, removeAt(from)) }
}

internal fun List<Slot>.groups() = groupBy { if (it.stack == 0) -it.id else it.stack }.values.toList()

private fun List<List<Slot>>.normalized() =
    flatMap { group ->
        val key = if (group.size > 1) group.first().id else 0
        group.map { it.copy(stack = key) }
    }

internal fun List<Slot>.moveGroup(
    id: Int,
    target: Int,
): List<Slot> {
    val groups = groups().toMutableList()
    val index = groups.indexOfFirst { group -> group.any { it.id == id } }
    if (index < 0 || target !in groups.indices) return this
    groups.add(target, groups.removeAt(index))
    return groups.normalized()
}

internal fun List<Slot>.stackAbove(id: Int): List<Slot> {
    val groups = groups().toMutableList()
    val index = groups.indexOfFirst { it.singleOrNull()?.id == id }
    if (index <= 0) return this
    groups[index - 1] = groups[index - 1] + groups.removeAt(index)
    return groups.normalized()
}

internal fun List<Slot>.detach(id: Int): List<Slot> =
    groups()
        .flatMap { group ->
            if (group.size > 1 &&
                group.any { it.id == id }
            ) {
                listOf(group.filterNot { it.id == id }, group.filter { it.id == id })
            } else {
                listOf(group)
            }
        }.normalized()

internal fun dropIndex(
    heights: IntArray,
    start: Int,
    offset: Float,
): Int {
    val step = if (offset > 0) 1 else -1
    var index = start
    var remaining = kotlin.math.abs(offset)
    while (index + step in heights.indices) {
        val next = heights[index + step]
        if (next <= 0 || remaining < next / 2f) break
        index += step
        remaining -= next
    }
    return index
}

internal fun List<Slot>.restoreIds(
    old: IntArray,
    new: IntArray,
): List<Slot> {
    if (old.any { it <= 0 } || old.distinct().size != old.size || old.size != new.size || new.any { it <= 0 } ||
        new.distinct().size != new.size
    ) {
        return this
    }
    val mapping = old.indices.associate { old[it] to new[it] }
    val restored = map { it.copy(id = mapping[it.id] ?: it.id, stack = mapping[it.stack] ?: it.stack) }
    return if (restored.distinctBy { it.id }.size == size) restored else this
}

internal fun dropOffset(
    heights: IntArray,
    start: Int,
    target: Int,
): Float =
    when {
        target > start -> (start + 1..target).sumOf { heights[it] }.toFloat()
        target < start -> -(target until start).sumOf { heights[it] }.toFloat()
        else -> 0f
    }

internal fun resizeWidth(
    width: Int,
    drag: Float,
    placement: Placement,
    rtl: Boolean,
    bounds: IntRange,
): Int {
    val scale =
        when (placement) {
            Placement.Start -> 1
            Placement.Center -> 2
            Placement.End -> -1
        }
    return (width + (drag * scale * (if (rtl) -1 else 1)).roundToInt()).coerceIn(bounds)
}

internal fun boundedDrag(
    drag: androidx.compose.ui.geometry.Offset,
    width: Int,
    height: Int,
    widths: IntRange,
    heights: IntRange,
    placement: Placement,
    rtl: Boolean,
    density: Float,
    horizontal: Boolean,
    vertical: Boolean,
): androidx.compose.ui.geometry.Offset {
    val factor = (if (placement == Placement.Center) 2 else 1) * (if ((placement == Placement.End) != rtl) -1 else 1)
    val x = (drag.x * factor).coerceIn((widths.first - width) * density, (widths.last - width) * density) / factor
    val y = drag.y.coerceIn((heights.first - height) * density, (heights.last - height) * density)
    return androidx.compose.ui.geometry
        .Offset(if (horizontal) x else 0f, if (vertical) y else 0f)
}
