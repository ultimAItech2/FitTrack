package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitMotion
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitSpace
import io.github.ultimaitech2.fittrack.ui.theme.FitType

/** Shrinks a control a little while it is pressed. */
@Composable
fun Modifier.pressable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    role: Role = Role.Button,
    label: String? = null,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) pressedScale else 1f, tween(FitMotion.PRESS, easing = FitMotion.easeOut), label = "press")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(interaction, indication = androidx.compose.material3.ripple(), enabled = enabled, role = role, onClickLabel = label, onClick = onClick)
}

@Composable
fun Card(modifier: Modifier = Modifier, padding: Dp = FitSpace.md, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(FitShapes.card)
            .background(Fit.colors.surface)
            .padding(padding),
        content = content,
    )
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = FitType.cardTitle, color = Fit.colors.text, modifier = modifier.semantics { heading() })
}

@Composable
fun CardNote(text: String, modifier: Modifier = Modifier) {
    Text(text, style = FitType.note, color = Fit.colors.text2, modifier = modifier.padding(top = 4.dp))
}

@Composable
fun PageHead(title: String, sub: String? = null) {
    Column {
        Text(title.uppercase(), style = FitType.pageTitle, color = Fit.colors.text, modifier = Modifier.semantics { heading() })
        if (sub != null) Text(sub, style = FitType.bodySmall, color = Fit.colors.text2, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
fun SectionTitle(text: String, note: String? = null) {
    Column(Modifier.padding(top = FitSpace.sm)) {
        Text(text.uppercase(), style = FitType.sectionTitle, color = Fit.colors.text, modifier = Modifier.semantics { heading() })
        if (note != null) Text(note, style = FitType.note, color = Fit.colors.text2, modifier = Modifier.padding(top = 2.dp))
    }
}

/** "‹ Progress": back to the page above. */
@Composable
fun BackLink(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .padding(start = 0.dp)
            .clip(FitShapes.control)
            .pressable(onClick, pressedScale = 1f, label = "Back to $label")
            .heightIn(min = FitSpace.target)
            .padding(end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(FitIcon.Back, Fit.colors.primaryText, size = 18.dp)
        Text(label, style = FitType.strong, color = Fit.colors.primaryText)
    }
}

enum class ButtonKind { PRIMARY, OUTLINE, QUIET, DANGER, DANGER_QUIET }

@Composable
fun FitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.OUTLINE,
    icon: FitIcon? = null,
    enabled: Boolean = true,
    fill: Boolean = true,
) {
    val c = Fit.colors
    val (background, content) = when (kind) {
        ButtonKind.PRIMARY -> c.primary to c.onPrimary
        ButtonKind.OUTLINE -> Color.Transparent to c.text
        ButtonKind.QUIET -> Color.Transparent to c.primaryText
        ButtonKind.DANGER -> c.badSolid to c.onBad
        ButtonKind.DANGER_QUIET -> Color.Transparent to c.bad
    }
    val style = if (kind == ButtonKind.PRIMARY) FitType.button else FitType.strong
    val label = if (kind == ButtonKind.PRIMARY) text.uppercase() else text
    Row(
        modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(FitShapes.control)
            .background(background)
            .then(if (kind == ButtonKind.OUTLINE) Modifier.border(2.dp, c.borderStrong, FitShapes.control) else Modifier)
            .pressable(onClick, enabled)
            .heightIn(min = FitSpace.control)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (fill) Alignment.CenterHorizontally else Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, content)
        Text(label, style = style, color = content, textAlign = TextAlign.Center)
    }
}

@Composable
fun IconButton(icon: FitIcon, description: String, onClick: () -> Unit, enabled: Boolean = true, tint: Color = Fit.colors.text2, size: Dp = 20.dp) {
    Box(
        Modifier
            .size(FitSpace.target)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(FitShapes.control)
            .pressable(onClick, enabled, label = description),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, tint, size = size, description = description)
    }
}

enum class ChipKind { NORMAL, QUIET, SOLID }

@Composable
fun Chip(text: String, onClick: () -> Unit, kind: ChipKind = ChipKind.NORMAL, icon: FitIcon? = null, enabled: Boolean = true, modifier: Modifier = Modifier) {
    val c = Fit.colors
    val (background, content) = when (kind) {
        ChipKind.NORMAL -> c.primaryWash to c.primaryText
        ChipKind.QUIET -> c.surface2 to c.text
        ChipKind.SOLID -> c.primary to c.onPrimary
    }
    Row(
        modifier
            .alpha(if (enabled) 1f else 0.4f)
            .clip(FitShapes.control)
            .background(background)
            .pressable(onClick, enabled)
            .heightIn(min = FitSpace.target)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, content, size = 18.dp)
        Text(text, style = FitType.bodySmall.copy(fontWeight = FitType.strong.fontWeight), color = content)
    }
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, onPage: Boolean = false, modifier: Modifier = Modifier) {
    val c = Fit.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(FitShapes.control)
            .background(if (onPage) c.surface else c.surface2)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for ((value, label) in options) {
            val on = value == selected
            val background by animateColorAsState(if (on) c.primary else Color.Transparent, tween(FitMotion.STATE), label = "segment")
            Box(
                Modifier
                    .weight(1f)
                    .clip(FitShapes.small)
                    .background(background)
                    .toggleable(on, role = Role.RadioButton, onValueChange = { onSelect(value) })
                    .heightIn(min = FitSpace.target)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = FitType.bodySmall.copy(fontWeight = FitType.strong.fontWeight), color = if (on) c.onPrimary else c.text2, textAlign = TextAlign.Center)
            }
        }
    }
}

enum class Tone { NEUTRAL, UP, DOWN }

@Composable
fun Badge(text: String, tone: Tone = Tone.NEUTRAL, icon: FitIcon? = null, description: String? = null) {
    val c = Fit.colors
    val (background, content) = when (tone) {
        Tone.NEUTRAL -> c.surface2 to c.text2
        Tone.UP -> c.goodWash to c.good
        Tone.DOWN -> c.badWash to c.bad
    }
    Row(
        Modifier
            .clip(FitShapes.small)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .then(if (description != null) Modifier.clearAndSetSemantics { contentDescription = description } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) Icon(icon, content, size = 16.dp)
        Text(text, style = FitType.badge, color = content, maxLines = 1, softWrap = false)
    }
}

@Composable
fun Notice(text: String, ok: Boolean, modifier: Modifier = Modifier) {
    val c = Fit.colors
    Row(
        modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(FitShapes.control)
            .background(if (ok) c.primaryWash else c.badWash)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val color = if (ok) c.primaryText else c.bad
        Icon(if (ok) FitIcon.Check else FitIcon.Info, color, modifier = Modifier.padding(top = 2.dp))
        Text(text, style = FitType.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium), color = color)
    }
}

enum class SquareKind { OPEN, PARTIAL, DONE }

/** The small numbered square in front of a day or set. */
@Composable
fun StatusSquare(kind: SquareKind, size: Dp = 36.dp, content: String? = null) {
    val c = Fit.colors
    val (background, color) = when (kind) {
        SquareKind.OPEN -> c.surface2 to c.text2
        SquareKind.PARTIAL -> c.primaryWash to c.primaryText
        SquareKind.DONE -> c.goodSolid to c.onGood
    }
    Box(Modifier.size(size).clip(FitShapes.control).background(background), contentAlignment = Alignment.Center) {
        if (kind == SquareKind.DONE && content == null) Icon(FitIcon.Check, color, size = 18.dp)
        else Text(content.orEmpty(), style = FitType.square, color = color, maxLines = 1)
    }
}

@Composable
fun RowCard(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.85f)
            .clip(FitShapes.card)
            .background(Fit.colors.surface)
            .pressable(onClick, pressedScale = 0.985f)
            .heightIn(min = 72.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Title and sub line in a row card; takes the free width. */
@Composable
fun RowScope.RowText(title: String, sub: String?) {
    Column(Modifier.weight(1f)) {
        Text(title, style = FitType.cardTitle, color = Fit.colors.text)
        if (sub != null) Text(sub, style = FitType.note, color = Fit.colors.text2)
    }
}

@Composable
fun CheckRow(checked: Boolean, onChange: (Boolean) -> Unit, text: String, modifier: Modifier = Modifier) {
    val c = Fit.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(FitShapes.control)
            .background(c.surface2)
            .toggleable(checked, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = FitSpace.target)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = null,
            colors = CheckboxDefaults.colors(checkedColor = c.primary, uncheckedColor = c.borderStrong, checkmarkColor = c.onPrimary),
            modifier = Modifier.size(22.dp),
        )
        Text(text, style = FitType.bodySmall, color = c.text, modifier = Modifier.weight(1f))
    }
}

@Composable
fun EmptyState(icon: FitIcon?, title: String, text: String, content: @Composable ColumnScope.() -> Unit = {}) {
    val c = Fit.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FitShapes.card)
            .background(c.surface)
            .padding(start = 20.dp, end = 20.dp, top = 36.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Box(Modifier.size(56.dp).clip(FitShapes.card).background(c.primary), contentAlignment = Alignment.Center) {
                Icon(icon, c.onPrimary, size = 28.dp)
            }
        }
        Text(title.uppercase(), style = FitType.emptyTitle, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
        Text(text, style = FitType.bodySmall, color = c.text2, textAlign = TextAlign.Center, modifier = Modifier.sizeIn(maxWidth = 340.dp))
        Spacer(Modifier.size(0.dp))
        content()
    }
}

@Composable
fun Tile(label: String, value: String, modifier: Modifier = Modifier, small: String? = null, hero: Boolean = false, sub: @Composable ColumnScope.() -> Unit = {}) {
    val c = Fit.colors
    val content = if (hero) c.onPrimary else c.text
    val muted = if (hero) c.onPrimary else c.text2
    Column(
        modifier
            .clip(FitShapes.card)
            .background(if (hero) c.primary else c.surface)
            .padding(14.dp),
    ) {
        Text(label.uppercase(), style = FitType.label, color = muted)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = 2.dp)) {
            Text(value, style = FitType.tileValue, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (small != null) Text(small, style = FitType.tileSmall, color = muted, modifier = Modifier.padding(bottom = 5.dp))
        }
        sub()
    }
}

@Composable
fun TileSub(text: String, color: Color = Fit.colors.text2, icon: FitIcon? = null) {
    Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, color, size = 16.dp, modifier = Modifier.padding(end = 3.dp))
        Text(text, style = FitType.note.copy(fontSize = FitType.badge.fontSize), color = color)
    }
}

@Composable
fun Divider() = HorizontalDivider(thickness = 1.dp, color = Fit.colors.border)

/** Small uppercase label, as above table columns and fields. */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null, style: TextStyle = FitType.label) {
    Text(text.uppercase(), style = style, color = Fit.colors.text2, modifier = modifier, textAlign = textAlign)
}

val ControlShape = RoundedCornerShape(8.dp)
