package com.woka.support

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction

/**
 * A row of the settings card's category list, found by its name. Matched on its only
 * text rather than on containing it: the card absorbs clicks too, and merges the open
 * panel's title — the same word as the row — into its own text (R110-003).
 */
@OptIn(ExperimentalTestApi::class)
fun ComposeUiTest.settingsCategory(name: String) = onNode(
    hasClickAction() and SemanticsMatcher("only text is '$name'") {
        it.config.getOrNull(SemanticsProperties.Text)?.map { text -> text.text } == listOf(name)
    }
)
