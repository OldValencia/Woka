package com.woka.core.ui.components

import java.io.File

/**
 * What [file]'s grid tile says in its chip, or null for a tile that has nothing to add
 * (R111-119): read from the carousel's chip, so the grid and the carousel never disagree.
 * Opens the file at most once per modification time; the carousel's probe keeps the answer.
 */
expect suspend fun tileChipOf(file: File): TileChipLabel?
