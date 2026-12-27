package io.github.dawncraft.desktopaddons.ui.settings

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object SettingsIcons {
    val DarkMode by outline("DarkMode") {
        moveTo(10.2f, 3.8f)
        arcTo(8.4f, 8.4f, 0f, true, false, 20.2f, 13.8f)
        arcTo(7.8f, 7.8f, 0f, false, true, 10.2f, 3.8f)
        close()
    }

    val KeepAlive by outline("KeepAlive") {
        moveTo(9f, 3.6f)
        horizontalLineTo(15f)
        curveTo(19.1f, 3.6f, 20.4f, 4.9f, 20.4f, 9f)
        verticalLineTo(15f)
        curveTo(20.4f, 19.1f, 19.1f, 20.4f, 15f, 20.4f)
        horizontalLineTo(9f)
        curveTo(4.9f, 20.4f, 3.6f, 19.1f, 3.6f, 15f)
        verticalLineTo(9f)
        curveTo(3.6f, 4.9f, 4.9f, 3.6f, 9f, 3.6f)
        close()

        moveTo(6.8f, 12.5f)
        horizontalLineTo(9f)
        lineTo(10.9f, 8.5f)
        lineTo(13.25f, 15.5f)
        lineTo(15.1f, 11.5f)
        horizontalLineTo(17.2f)
    }

    private fun outline(name: String, draw: PathBuilder.() -> Unit) = lazy {
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.55f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                draw()
            }
        }.build()
    }
}
