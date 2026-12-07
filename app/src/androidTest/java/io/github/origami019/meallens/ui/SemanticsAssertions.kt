package io.github.origami019.meallens.ui

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasClickAction

/**
 * Minimal accessibility guard: every enabled clickable node must expose visible
 * text or a content description for screen readers.
 */
internal fun SemanticsNodeInteractionsProvider.assertClickableNodesHaveLabels() {
    val unlabeled = onAllNodes(hasClickAction())
        .fetchSemanticsNodes()
        .filter { it.config.getOrNull(SemanticsProperties.Disabled) == null }
        .filter { node ->
            val text = node.config.getOrNull(SemanticsProperties.Text)
                ?.joinToString(" ") { it.text }
                .orEmpty()
            val description = node.config.getOrNull(SemanticsProperties.ContentDescription)
                ?.joinToString(" ")
                .orEmpty()
            text.isBlank() && description.isBlank()
        }

    check(unlabeled.isEmpty()) {
        "Clickable nodes without accessibility label: " +
            unlabeled.joinToString { it.id.toString() }
    }
}
