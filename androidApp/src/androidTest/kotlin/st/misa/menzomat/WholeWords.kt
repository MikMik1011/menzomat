package st.misa.menzomat

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.text.TextLayoutResult
import kotlin.test.assertEquals

/** Every text on screen goes on to a new line between words only, or after a hyphen. */
fun ComposeContentTestRule.assertNoWordIsBroken() {
    val texts = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true)
        .fetchSemanticsNodes()
        .mapNotNull { it.textLayout() }
    val broken = texts.flatMap { layout ->
        val text = layout.layoutInput.text.text
        (0 until layout.lineCount - 1).map { text.take(layout.getLineEnd(it)) }.filterNot { it.last().isWhitespace() || it.last() == '-' || it.last() == '\u200B' }
    }
    assertEquals(emptyList(), broken)
}

private fun SemanticsNode.textLayout(): TextLayoutResult? {
    val results = mutableListOf<TextLayoutResult>()
    config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
    return results.firstOrNull()
}
