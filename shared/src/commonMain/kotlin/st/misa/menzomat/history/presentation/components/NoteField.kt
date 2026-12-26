package st.misa.menzomat.history.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import org.jetbrains.compose.resources.stringResource
import st.misa.menzomat.history.domain.model.cutToNote
import st.misa.menzomat.history.domain.model.noteToKeep
import st.misa.menzomat.shared.resources.Res
import st.misa.menzomat.shared.resources.card_save_confirm
import st.misa.menzomat.shared.resources.history_note_add
import st.misa.menzomat.shared.resources.history_note_edit
import st.misa.menzomat.ui.components.ButtonLabel
import st.misa.menzomat.ui.theme.spacing

private val FIELD_LINE = 2.dp

/** What is being written, or null while the note is not open. */
internal val DraftSaver: Saver<TextFieldValue?, Any> = Saver(
    save = { draft -> draft?.let { with(TextFieldValue.Saver) { save(it) } } },
    restore = { TextFieldValue.Saver.restore(it) },
)

/**
 * The [note] of a meal, or the offer to add one. A tap turns it into a text field for the [draft]. [onSave] gets the text
 * with the Save button in its box, when the field loses the focus or goes away and when the app is left, but only if it changed.
 */
@Composable
internal fun NoteField(note: String?, mealName: String, draft: MutableState<TextFieldValue?>, onSave: (String) -> Unit) {
    // The last one saved, which shows until it comes back as the note.
    var saved by remember(note) { mutableStateOf(note.orEmpty()) }
    val save by rememberUpdatedState {
        val text = draft.value?.let { noteToKeep(it.text).orEmpty() }
        if (text != null && text != saved) {
            saved = text
            onSave(text)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            save()
            // The next meal of the day has its note closed.
            draft.value = null
        }
    }

    val edit = stringResource(Res.string.history_note_edit, mealName)
    val written = draft.value
    if (written == null) {
        val spacing = MaterialTheme.spacing
        Text(
            saved.ifEmpty { stringResource(Res.string.history_note_add) },
            style = if (saved.isEmpty()) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
            color = if (saved.isEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                // The text stays in line with the name of the meal.
                .overlapping(sides = spacing.small)
                .clip(MaterialTheme.shapes.small)
                .clickable(role = Role.Button, onClickLabel = edit) { draft.value = TextFieldValue(saved, TextRange(saved.length)) }
                .padding(horizontal = spacing.small, vertical = spacing.extraSmall),
        )
    } else {
        val focus = remember { FocusRequester() }
        var hadFocus by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { focus.requestFocus() }
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { save() }
        // One box for the text and the button. The field brings itself above the keyboard, but not what is under it.
        val whole = remember { BringIntoViewRequester() }
        val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
        LaunchedEffect(keyboard) { if (keyboard > 0) whole.bringIntoView() }
        val shape = MaterialTheme.shapes.large
        Column(
            Modifier
                .padding(top = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.extraSmall)
                .bringIntoViewRequester(whole)
                .background(MaterialTheme.colorScheme.surface, shape)
                .border(FIELD_LINE, MaterialTheme.colorScheme.primary, shape)
                // The sheet would take a tap beside the button for one beside the note.
                .pointerInput(focus) { detectTapGestures { focus.requestFocus() } },
            horizontalAlignment = Alignment.End,
        ) {
            TextField(
                value = written,
                onValueChange = { new ->
                    val text = cutToNote(new.text)
                    // In the middle of a full note nothing is added, since the cut would take the end of the note.
                    if (text.length == new.text.length || new.selection.end == new.text.length) draft.value = new.copy(text)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .onFocusChanged {
                        if (hadFocus && !it.isFocused) {
                            save()
                            draft.value = null
                        }
                        hadFocus = it.isFocused
                    },
                // The name for a screen reader, in a node of its own as a label is: Android is told only what is written in
                // the field's own node. A label would show, and a suffix this small does not.
                suffix = { Box(Modifier.size(1.dp).semantics { text = AnnotatedString(edit) }) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            Button(
                onClick = {
                    save()
                    draft.value = null
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.padding(end = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.small),
            ) { ButtonLabel(stringResource(Res.string.card_save_confirm)) }
        }
    }
}
