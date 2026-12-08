package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.ultimaitech2.fittrack.ui.theme.Fit
import io.github.ultimaitech2.fittrack.ui.theme.FitShapes
import io.github.ultimaitech2.fittrack.ui.theme.FitSpace
import io.github.ultimaitech2.fittrack.ui.theme.FitType
import kotlinx.coroutines.launch

/** Inside a sheet: closes it with its animation, then runs [then]. */
class SheetScope(val dismiss: (then: () -> Unit) -> Unit)

/**
 * A panel that slides up from the bottom. Closes on the back button, a tap
 * outside or a swipe down, always with its animation.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.(SheetScope) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val sheet = SheetScope { then ->
        scope.launch { state.hide() }.invokeOnCompletion {
            onClose()
            then()
        }
    }
    val c = Fit.colors
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = state,
        shape = FitShapes.sheet,
        containerColor = c.surface,
        contentColor = c.text,
        scrimColor = c.scrim,
        dragHandle = null,
        sheetMaxWidth = FitSpace.maxWidth,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = FitType.sheetTitle, color = c.text, modifier = Modifier.weight(1f).semantics { heading() })
                IconButton(FitIcon.Close, "Close", { sheet.dismiss {} })
            }
            Column(Modifier.padding(end = 8.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content(sheet)
            }
        }
    }
}

/** "Delete …?" with a red confirm button and Cancel. [extra] holds optional checkboxes. */
@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onClose: () -> Unit,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Sheet(title, onClose) { sheet ->
        Text(message, style = FitType.body, color = Fit.colors.text2)
        extra()
        Column(Modifier.widthIn(max = FitSpace.maxWidth).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FitButton(confirmLabel, { sheet.dismiss(onConfirm) }, kind = ButtonKind.DANGER)
            FitButton("Cancel", { sheet.dismiss {} })
        }
    }
}
