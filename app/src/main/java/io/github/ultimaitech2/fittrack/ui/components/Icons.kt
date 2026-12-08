package io.github.ultimaitech2.fittrack.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The app's line icons: 24×24, 2-wide round strokes, drawn in the current text colour. */
enum class FitIcon(val path: String) {
    Dashboard("M4 20V10M10 20V4M16 20v-7M22 20H2"),
    Log("M9 4h6a1 1 0 0 1 1 1v1H8V5a1 1 0 0 1 1-1ZM8 5H6a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2h-2M8 12h8M8 16h5"),
    Plan("M8 6h13M8 12h13M8 18h13M3.5 6h.01M3.5 12h.01M3.5 18h.01"),
    Settings(
        "M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6ZM19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.9 2.9l-.1-.1a1.7 1.7 0 0 0-2.8 1.2V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-2.8-1.2l-.1.1a2 2 0 1 1-2.9-2.9l.1-.1a1.7 1.7 0 0 0-1.2-2.8H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.2-2.8l-.1-.1a2 2 0 1 1 2.9-2.9l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 2.8 1.2l.1-.1a2 2 0 1 1 2.9 2.9l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1Z",
    ),
    Back("M15 5l-7 7 7 7"),
    Forward("M9 5l7 7-7 7"),
    Up("M6 15l6-6 6 6"),
    Down("M6 9l6 6 6-6"),
    Plus("M12 5v14M5 12h14"),
    Close("M6 6l12 12M18 6L6 18"),
    Trash("M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V5a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2"),
    Check("M5 12.5l4.5 4.5L19 7.5"),
    Trophy("M8 4h8v5a4 4 0 0 1-8 0V4ZM8 6H5a3 3 0 0 0 3 4M16 6h3a3 3 0 0 1-3 4M12 13v4M8.5 20h7M10 17h4"),
    TrendUp("M4 16l5-5 4 4 7-8M15 7h5v5"),
    TrendDown("M4 8l5 5 4-4 7 8M15 17h5v-5"),
    Flat("M4 12h16M15 7l5 5-5 5"),
    Pause("M5 12h14"),
    Info("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18ZM12 11v5M12 8h.01"),
    Download("M12 4v11M7 11l5 5 5-5M5 20h14"),
    Upload("M12 16V5M7 9l5-5 5 5M5 20h14"),
    Swap("M7 4 3 8l4 4M3 8h18M17 12l4 4-4 4M21 16H3"),
    ;

    val vector: ImageVector by lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
    }
}

/** Decorative unless [description] is given. */
@Composable
fun Icon(icon: FitIcon, tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp, description: String? = null) {
    Icon(icon.vector, contentDescription = description, tint = tint, modifier = modifier.size(size))
}
