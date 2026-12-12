package com.woka.feature.viewer.document

import com.woka.core.pdf.PdfOutlineEntry

/** A key the Contents list takes while it has the keyboard (`tocKey`, `#viewer/pdf-contents-keys`). */
internal enum class TreeKey { Up, Down, Home, End, Right, Left }

/** Where the keyboard is in the list, and which entries are unfolded, after a [TreeKey]. */
internal data class TreeFocus(val focus: Int, val unfolded: Set<Int>)

/** True when entries sit under [index]: the next entry is deeper. */
internal fun List<PdfOutlineEntry>.hasChildren(index: Int): Boolean =
    index + 1 < size && this[index + 1].level > this[index].level

/** The entry [index] sits under, null for a top-level one. */
internal fun List<PdfOutlineEntry>.parentOf(index: Int): Int? =
    (index - 1 downTo 0).firstOrNull { this[it].level < this[index].level }

/** The entries over [index], up to the top level: the branch that holds it. */
internal fun List<PdfOutlineEntry>.branchOf(index: Int): Set<Int> =
    generateSequence(parentOf(index)) { parentOf(it) }.toSet()

/** The entries the list shows: each one whose entries over it are all [unfolded], in outline order. */
internal fun List<PdfOutlineEntry>.shownRows(unfolded: Set<Int>): List<Int> {
    val rows = ArrayList<Int>(size)
    var foldedAt = Int.MAX_VALUE
    for (index in indices) {
        val level = this[index].level
        if (level > foldedAt) continue
        foldedAt = Int.MAX_VALUE
        rows += index
        if (hasChildren(index) && index !in unfolded) foldedAt = level
    }
    return rows
}

/**
 * The row that stands for entry [current] in [rows]: itself, or the shown entry it is folded under.
 * The list does not unfold as the pages scroll (the author, 2026-12-12).
 */
internal fun List<PdfOutlineEntry>.shownCurrent(current: Int?, rows: List<Int>): Int? =
    generateSequence(current) { parentOf(it) }.firstOrNull { it in rows }

/**
 * [key] from the row [focus]: ↑ ↓ Home End move over the shown rows; → unfolds, or steps to the
 * first entry under; ← folds, or steps out to the entry over.
 */
internal fun List<PdfOutlineEntry>.step(focus: Int, unfolded: Set<Int>, key: TreeKey): TreeFocus {
    val rows = shownRows(unfolded)
    val at = rows.indexOf(focus).coerceAtLeast(0)
    val index = rows.getOrNull(at) ?: return TreeFocus(focus, unfolded)
    val open = hasChildren(index) && index in unfolded
    return when (key) {
        TreeKey.Up -> TreeFocus(rows[(at - 1).coerceAtLeast(0)], unfolded)
        TreeKey.Down -> TreeFocus(rows[(at + 1).coerceAtMost(rows.lastIndex)], unfolded)
        TreeKey.Home -> TreeFocus(rows.first(), unfolded)
        TreeKey.End -> TreeFocus(rows.last(), unfolded)
        TreeKey.Right -> when {
            hasChildren(index) && !open -> TreeFocus(index, unfolded + index)
            open -> TreeFocus(index + 1, unfolded)
            else -> TreeFocus(index, unfolded)
        }
        TreeKey.Left -> when {
            open -> TreeFocus(index, unfolded - index)
            else -> TreeFocus(parentOf(index) ?: index, unfolded)
        }
    }
}
