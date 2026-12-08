package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.domain.jsNumber
import io.github.ultimaitech2.fittrack.domain.parseNumber
import io.github.ultimaitech2.fittrack.model.MAX_SETS
import io.github.ultimaitech2.fittrack.rest.formatClock
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitSpace
import io.github.ultimaitech2.fittrack.ui.theme.FitType

/** A labelled form field: small uppercase label above the control. */
@Composable
fun Field(label: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label(label, style = FitType.fieldLabel)
        content()
    }
}

/** The bordered box around inputs; blue border while focused. */
@Composable
private fun Modifier.inputBox(focused: Boolean, quiet: Boolean = false): Modifier {
    val c = Fit.colors
    return this
        .fillMaxWidth()
        .heightIn(min = if (quiet) FitSpace.target else FitSpace.control)
        .clip(FitShapes.control)
        .background(if (quiet) Color.Transparent else c.surface)
        .border(2.dp, if (focused) c.primary else if (quiet) Color.Transparent else c.borderStrong, FitShapes.control)
}

@Composable
fun TextInput(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    maxLength: Int = 60,
    style: TextStyle = FitType.body,
    autoFocus: Boolean = false,
    capitalize: Boolean = true,
    onDone: (() -> Unit)? = null,
    onBlur: (() -> Unit)? = null,
    description: String? = null,
    boxed: Boolean = true,
    /** No border until focused, as for the day names on the Plan screen. */
    quiet: Boolean = false,
) {
    val c = Fit.colors
    var focused by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    if (autoFocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    BasicTextField(
        value = value,
        onValueChange = { onChange(it.take(maxLength)) },
        singleLine = true,
        textStyle = style.copy(color = c.text),
        cursorBrush = SolidColor(c.primary),
        keyboardOptions = KeyboardOptions(
            capitalization = if (capitalize) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = modifier
            .focusRequester(focus)
            .onFocusChanged {
                if (focused && !it.isFocused) onBlur?.invoke()
                focused = it.isFocused
            }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier),
        decorationBox = { inner ->
            Box(
                (if (boxed) Modifier.inputBox(focused, quiet) else Modifier.fillMaxWidth().heightIn(min = FitSpace.target))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, style = style, color = c.text2.copy(alpha = 0.85f))
                inner()
            }
        },
    )
}

private val DECIMAL = Regex("""^\d{0,4}([.,]\d{0,2})?$""")
private val INTEGER = Regex("""^\d{0,3}$""")

private fun show(v: Double?) = if (v == null) "" else jsNumber(v)

/**
 * A number input with the numeric keypad that accepts both "82.5" and "82,5".
 * It keeps its own text while focused so that half-typed values such as "82."
 * are not rewritten under the cursor.
 */
@Composable
fun NumberField(value: Double?, onChange: (Double?) -> Unit, label: String, placeholder: String = "", decimal: Boolean = false, modifier: Modifier = Modifier) {
    val c = Fit.colors
    var text by remember { mutableStateOf(TextFieldValue(show(value))) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) {
        if (!focused && text.text != show(value)) text = TextFieldValue(show(value))
    }
    val pattern = if (decimal) DECIMAL else INTEGER
    val style = FitType.number.copy(color = c.text, textAlign = TextAlign.Center)
    BasicTextField(
        value = text,
        onValueChange = { next ->
            if (!pattern.matches(next.text)) return@BasicTextField
            val changed = next.text != text.text
            text = next
            if (changed) onChange(parseNumber(next.text))
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(c.primary),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number, imeAction = ImeAction.Next),
        modifier = modifier
            .onFocusChanged {
                if (it.isFocused && !focused) text = text.copy(selection = TextRange(0, text.text.length))
                focused = it.isFocused
            }
            .semantics { contentDescription = label },
        decorationBox = { inner ->
            Box(Modifier.inputBox(focused).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                if (text.text.isEmpty()) Text(placeholder, style = style.copy(color = c.text2.copy(alpha = 0.85f)), modifier = Modifier.fillMaxWidth())
                inner()
            }
        },
    )
}

/** − 3 + for the number of sets. */
@Composable
fun SetsStepper(value: Int, onChange: (Int) -> Unit) {
    val c = Fit.colors
    Field("Sets") {
        Row(
            Modifier
                .heightIn(min = FitSpace.control)
                .clip(FitShapes.control)
                .border(2.dp, c.borderStrong, FitShapes.control)
                .semantics { stateDescription = "$value sets" },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton("−", "One set fewer", value > 1) { onChange(value - 1) }
            Text(value.toString(), style = FitType.number.copy(fontSize = FitType.cardTitle.fontSize), color = c.text, textAlign = TextAlign.Center, modifier = Modifier.width(40.dp))
            StepButton("+", "One set more", value < MAX_SETS) { onChange(value + 1) }
        }
    }
}

@Composable
private fun StepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Fit.colors
    Box(
        Modifier
            .width(48.dp)
            .heightIn(min = FitSpace.control)
            .fillMaxHeight()
            .background(c.surface2)
            .pressable(onClick, enabled, label = description)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = FitType.cardTitle, color = if (enabled) c.text else c.text2.copy(alpha = 0.5f))
    }
}

private val REST_CHOICES = listOf(30, 45, 60, 90, 120, 150, 180, 240, 300)

/**
 * A rest time: seconds, 0 for no timer, or null for "use the default" (only
 * offered when [defaultSeconds] is given).
 */
@Composable
fun RestSelect(value: Int?, onChange: (Int?) -> Unit, label: String, defaultSeconds: Int? = null) {
    val c = Fit.colors
    val choices = if (value != null && value > 0 && value !in REST_CHOICES) (REST_CHOICES + value).sorted() else REST_CHOICES
    val options = buildList<Pair<Int?, String>> {
        if (defaultSeconds != null) add(null to "Default (${if (defaultSeconds > 0) formatClock(defaultSeconds.toDouble()) else "no timer"})")
        add(0 to "No timer")
        for (s in choices) add(s to "${formatClock(s.toDouble())} min")
    }
    val current = options.firstOrNull { it.first == value }?.second ?: options.first().second
    var open by remember { mutableStateOf(false) }
    Field(label) {
        Box {
            Row(
                Modifier
                    .inputBox(open)
                    .pressable({ open = true }, pressedScale = 1f, role = Role.DropdownList, label = label)
                    .semantics { stateDescription = current }
                    .padding(start = 12.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(current, style = FitType.body, color = c.text, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                Icon(FitIcon.Down, c.text2, size = 18.dp)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = c.surface) {
                for ((seconds, text) in options) {
                    DropdownMenuItem(
                        text = { Text(text, style = FitType.body, color = if (seconds == value) c.primaryText else c.text) },
                        onClick = {
                            open = false
                            onChange(seconds)
                        },
                    )
                }
            }
        }
    }
}
