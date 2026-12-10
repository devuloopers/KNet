package com.devuloopers.knet.ui.desktop.tools

import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive

/** Counts changed pairs separately from inserted and deleted rows. */
internal data class ChangeCounts(val changed: Int, val added: Int, val removed: Int) {
    val summary: String
        get() = listOfNotNull(
            "$changed changed".takeIf { changed > 0 },
            "$added added".takeIf { added > 0 },
            "$removed removed".takeIf { removed > 0 },
        ).joinToString(" · ").ifEmpty { "No differences" }
}

internal enum class Change { Same, Changed, Added, Removed }

/** A logical line, its original line number, and the character spans specific to this side. */
internal data class ComparedLine(val number: Int, val text: String, val changedSpans: List<IntRange> = emptyList())

/** Null sides are alignment gaps and carry no line number. */
internal data class TextDiffRow(val original: ComparedLine?, val modified: ComparedLine?, val change: Change)

internal data class TextComparison(val rows: List<TextDiffRow>, val counts: ChangeCounts, val bounded: Boolean)

private data class Match(val original: Int, val modified: Int)
private data class Alignment(val matches: List<Match>, val bounded: Boolean)

/** Normalizes line separators while preserving empty lines, including a final newline. */
internal fun compareText(original: String, modified: String, job: Job? = null): TextComparison {
    val before = if (original.isEmpty()) emptyList() else original.lines()
    val after = if (modified.isEmpty()) emptyList() else modified.lines()
    val alignment = align(before.size, after.size, job) { left, right -> before[left] == after[right] }
    var bounded = alignment.bounded
    val rows = buildList {
        var left = 0
        var right = 0
        for ((leftEnd, rightEnd) in alignment.matches + Match(before.size, after.size)) {
            job?.ensureActive()
            while (left < leftEnd && right < rightEnd) {
                val leftLine = before[left]
                val rightLine = after[right]
                if (leftLine == rightLine) {
                    add(TextDiffRow(ComparedLine(left + 1, leftLine), ComparedLine(right + 1, rightLine), Change.Same))
                } else {
                    val beforeLetters = CodePoints(leftLine)
                    val afterLetters = CodePoints(rightLine)
                    val letters = align(beforeLetters.values.size, afterLetters.values.size, job) { a, b ->
                        beforeLetters.values[a] == afterLetters.values[b]
                    }
                    bounded = bounded || letters.bounded
                    add(TextDiffRow(
                        ComparedLine(left + 1, leftLine, beforeLetters.changedSpans(letters.matches.map(Match::original))),
                        ComparedLine(right + 1, rightLine, afterLetters.changedSpans(letters.matches.map(Match::modified))),
                        Change.Changed,
                    ))
                }
                left++
                right++
            }
            while (left < leftEnd) add(TextDiffRow(ComparedLine(left + 1, before[left++]), null, Change.Removed))
            while (right < rightEnd) add(TextDiffRow(null, ComparedLine(right + 1, after[right++]), Change.Added))
            if (left < before.size && right < after.size) {
                add(TextDiffRow(ComparedLine(left + 1, before[left++]), ComparedLine(right + 1, after[right++]), Change.Same))
            }
        }
    }
    return TextComparison(rows, countChanges(rows, TextDiffRow::change), bounded)
}

internal fun <T> countChanges(rows: List<T>, changeOf: (T) -> Change): ChangeCounts {
    var changed = 0
    var added = 0
    var removed = 0
    for (row in rows) {
        when (changeOf(row)) {
            Change.Same -> Unit
            Change.Changed -> changed++
            Change.Added -> added++
            Change.Removed -> removed++
        }
    }
    return ChangeCounts(changed, added, removed)
}

/** Offset mapping keeps highlighting on complete Unicode code points. */
private class CodePoints(text: String) {
    val values = text.codePoints().toArray()
    private val offsets = IntArray(values.size + 1).apply {
        for (index in values.indices) this[index + 1] = this[index] + Character.charCount(values[index])
    }

    fun changedSpans(matches: List<Int>): List<IntRange> = buildList {
        var start = 0
        for (match in matches) {
            if (start < match) add(offsets[start] until offsets[match])
            start = match + 1
        }
        if (start < values.size) add(offsets[start] until offsets.last())
    }
}

// Keep worst-case trace storage below 2 MiB per alignment. Very dissimilar middles
// still show every line in order, with exact matching prefixes and suffixes.
private const val MAX_EDIT_DISTANCE = 480

private inline fun align(
    originalSize: Int, modifiedSize: Int, job: Job?, same: (Int, Int) -> Boolean,
): Alignment {
    var prefix = 0
    val overlap = minOf(originalSize, modifiedSize)
    while (prefix < overlap && same(prefix, prefix)) prefix++
    var suffix = 0
    while (suffix < overlap - prefix && same(originalSize - suffix - 1, modifiedSize - suffix - 1)) suffix++
    val leftMiddle = originalSize - prefix - suffix
    val rightMiddle = modifiedSize - prefix - suffix
    val middle = if (leftMiddle == 0 || rightMiddle == 0) emptyList() else
        myersMatches(leftMiddle, rightMiddle, job) { left, right -> same(left + prefix, right + prefix) }
    return Alignment(buildList {
        repeat(prefix) { add(Match(it, it)) }
        middle?.forEach { add(Match(it.original + prefix, it.modified + prefix)) }
        repeat(suffix) { add(Match(originalSize - suffix + it, modifiedSize - suffix + it)) }
    }, bounded = middle == null)
}

/** Myers shortest edit path. The frontier records the furthest original position for each diagonal. */
private inline fun myersMatches(
    originalSize: Int, modifiedSize: Int, job: Job?, same: (Int, Int) -> Boolean,
): List<Match>? {
    val limit = minOf(originalSize + modifiedSize, MAX_EDIT_DISTANCE)
    if (kotlin.math.abs(originalSize - modifiedSize) > limit) return null
    val offset = limit + 1
    val frontier = IntArray(2 * limit + 3)
    val trace = ArrayList<IntArray>(limit)
    for (distance in 0..limit) {
        job?.ensureActive()
        for (diagonal in -distance..distance step 2) {
            val slot = offset + diagonal
            val previousSlot = precedingSlot(frontier, slot, diagonal, distance)
            var left = frontier[previousSlot] + if (previousSlot < slot) 1 else 0
            var right = left - diagonal
            while (left < originalSize && right < modifiedSize && same(left, right)) {
                left++
                right++
            }
            frontier[slot] = left
            if (left >= originalSize && right >= modifiedSize) {
                return backtrack(trace, offset, originalSize, modifiedSize)
            }
        }
        trace.add(frontier.copyOf())
    }
    return null
}

private fun precedingSlot(frontier: IntArray, slot: Int, diagonal: Int, distance: Int): Int =
    if (diagonal == -distance || (diagonal != distance && frontier[slot - 1] < frontier[slot + 1])) slot + 1 else slot - 1

private fun backtrack(trace: List<IntArray>, offset: Int, originalSize: Int, modifiedSize: Int): List<Match> {
    val matches = mutableListOf<Match>()
    var left = originalSize
    var right = modifiedSize
    for (distance in trace.size downTo 1) {
        val diagonal = left - right
        val frontier = trace[distance - 1]
        val previousSlot = precedingSlot(frontier, offset + diagonal, diagonal, distance)
        val previousLeft = frontier[previousSlot]
        val previousRight = previousLeft - (previousSlot - offset)
        while (left > previousLeft && right > previousRight) matches.add(Match(--left, --right))
        left = previousLeft
        right = previousRight
    }
    while (left > 0 && right > 0) matches.add(Match(--left, --right))
    return matches.asReversed()
}
