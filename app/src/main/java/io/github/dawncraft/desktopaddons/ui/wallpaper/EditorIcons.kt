package io.github.dawncraft.desktopaddons.ui.wallpaper

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object EditorIcons {
    private const val STROKE_WIDTH = 1.45f

    val Move: ImageVector by lazy {
        ImageVector.Builder("Move", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 12f); lineTo(20.5f, 12f)
                moveTo(12f, 3.5f); lineTo(12f, 20.5f)
                moveTo(9.8f, 5.4f); lineTo(12f, 2.8f); lineTo(14.2f, 5.4f)
                moveTo(9.8f, 18.6f); lineTo(12f, 21.2f); lineTo(14.2f, 18.6f)
                moveTo(5.4f, 9.8f); lineTo(2.8f, 12f); lineTo(5.4f, 14.2f)
                moveTo(18.6f, 9.8f); lineTo(21.2f, 12f); lineTo(18.6f, 14.2f)
            }
        }.build()
    }

    val PanHorizontal: ImageVector by lazy {
        ImageVector.Builder("PanHorizontal", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 12f); lineTo(20.5f, 12f)
                moveTo(6.8f, 8.6f); lineTo(3.2f, 12f); lineTo(6.8f, 15.4f)
                moveTo(17.2f, 8.6f); lineTo(20.8f, 12f); lineTo(17.2f, 15.4f)
            }
        }.build()
    }

    val Scale: ImageVector by lazy {
        ImageVector.Builder("Scale", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 19.5f); lineTo(19.5f, 4.5f)
                moveTo(13.8f, 4.5f); lineTo(19.5f, 4.5f); lineTo(19.5f, 10.2f)
                moveTo(10.2f, 19.5f); lineTo(4.5f, 19.5f); lineTo(4.5f, 13.8f)
            }
        }.build()
    }

    val ResetView: ImageVector by lazy {
        ImageVector.Builder("ResetView", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 2.5f); lineTo(12f, 5.5f)
                moveTo(12f, 18.5f); lineTo(12f, 21.5f)
                moveTo(2.5f, 12f); lineTo(5.5f, 12f)
                moveTo(18.5f, 12f); lineTo(21.5f, 12f)
                moveTo(18.5f, 12f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 5.5f, 12f)
                arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.5f, 12f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(13.7f, 12f)
                arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.3f, 12f)
                arcTo(1.7f, 1.7f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.7f, 12f)
            }
        }.build()
    }

    val FullscreenEnter: ImageVector by lazy {
        ImageVector.Builder("FullscreenEnter", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 9f); lineTo(4f, 4f); lineTo(9f, 4f)
                moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f)
                moveTo(20f, 15f); lineTo(20f, 20f); lineTo(15f, 20f)
                moveTo(9f, 20f); lineTo(4f, 20f); lineTo(4f, 15f)
            }
        }.build()
    }

    val FullscreenExit: ImageVector by lazy {
        ImageVector.Builder("FullscreenExit", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9f, 4f); lineTo(9f, 9f); lineTo(4f, 9f)
                moveTo(20f, 9f); lineTo(15f, 9f); lineTo(15f, 4f)
                moveTo(15f, 20f); lineTo(15f, 15f); lineTo(20f, 15f)
                moveTo(4f, 15f); lineTo(9f, 15f); lineTo(9f, 20f)
            }
        }.build()
    }

    val Environment: ImageVector by lazy {
        ImageVector.Builder("Environment", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.5f, 18f); lineTo(21.5f, 18f)
                moveTo(6.5f, 18f)
                arcTo(5.5f, 5.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.5f, 18f)
                moveTo(12f, 4.2f); lineTo(12f, 7.5f)
                moveTo(4.9f, 7.8f); lineTo(7.2f, 10.1f)
                moveTo(19.1f, 7.8f); lineTo(16.8f, 10.1f)
            }
        }.build()
    }

    val OrientationPortrait: ImageVector by lazy {
        ImageVector.Builder("OrientationPortrait", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.5f, 4.5f); lineTo(14.5f, 4.5f)
                quadTo(16.5f, 4.5f, 16.5f, 6.5f); lineTo(16.5f, 17.5f)
                quadTo(16.5f, 19.5f, 14.5f, 19.5f); lineTo(8.5f, 19.5f)
                quadTo(6.5f, 19.5f, 6.5f, 17.5f); lineTo(6.5f, 6.5f)
                quadTo(6.5f, 4.5f, 8.5f, 4.5f)
                moveTo(10.5f, 16.8f); lineTo(12.5f, 16.8f)
                moveTo(19.5f, 9f); arcTo(3.5f, 3.5f, 0f, false, true, 19.5f, 15f)
                moveTo(18.5f, 13.5f); lineTo(19.5f, 15.3f); lineTo(21.2f, 14.2f)
            }
        }.build()
    }

    val OrientationLandscape: ImageVector by lazy {
        ImageVector.Builder("OrientationLandscape", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.5f, 7.5f); lineTo(17.5f, 7.5f)
                quadTo(19.5f, 7.5f, 19.5f, 9.5f); lineTo(19.5f, 15.5f)
                quadTo(19.5f, 17.5f, 17.5f, 17.5f); lineTo(6.5f, 17.5f)
                quadTo(4.5f, 17.5f, 4.5f, 15.5f); lineTo(4.5f, 9.5f)
                quadTo(4.5f, 7.5f, 6.5f, 7.5f)
                moveTo(16.8f, 11.5f); lineTo(16.8f, 13.5f)
                moveTo(9f, 4.5f); arcTo(3.5f, 3.5f, 0f, false, true, 15f, 4.5f)
                moveTo(13.5f, 5.5f); lineTo(15.3f, 4.5f); lineTo(14.2f, 2.8f)
            }
        }.build()
    }

    val DragHandle: ImageVector by lazy {
        ImageVector.Builder("DragHandle", 24.dp, 24.dp, 24f, 24f).apply {
            val r = 1.25f
            val xs = floatArrayOf(9f, 15f)
            val ys = floatArrayOf(6.5f, 12f, 17.5f)
            path(fill = SolidColor(Color.White)) {
                for (x in xs) {
                    for (y in ys) {
                        moveTo(x + r, y)
                        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x - r, y)
                        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, x + r, y)
                    }
                }
            }
        }.build()
    }

    val TouchTap: ImageVector by lazy {
        ImageVector.Builder("TouchTap", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.37f, 5.3f)
                arcTo(4.4f, 4.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.63f, 5.3f)
                moveTo(9.0f, 14.5f)
                lineTo(9.0f, 7.2f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12.0f, 7.2f)
                lineTo(12.0f, 11.2f)
                moveTo(12.0f, 10.5f)
                curveTo(16.5f, 10.3f, 18.2f, 11.8f, 18.0f, 15.2f)
                curveTo(17.8f, 18.8f, 15.5f, 20.5f, 12.2f, 20.5f)
                lineTo(10.0f, 20.5f)
                curveTo(8.0f, 20.5f, 6.4f, 17.5f, 5.6f, 15.2f)
                curveTo(5.2f, 13.8f, 7.2f, 13.0f, 9.0f, 14.5f)
            }
        }.build()
    }

    val FpsGauge: ImageVector by lazy {
        ImageVector.Builder("FpsGauge", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.12f, 18.02f)
                arcTo(8.4f, 8.4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.88f, 18.02f)
                moveTo(12f, 13.2f)
                lineTo(16.5f, 8.9f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(13.3f, 13.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.7f, 13.2f)
                arcTo(1.3f, 1.3f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.3f, 13.2f)
            }
        }.build()
    }

    val Wallpaper: ImageVector by lazy {
        ImageVector.Builder("Wallpaper", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5.4f, 7.0f)
                curveTo(4.4f, 7.0f, 4.2f, 7.5f, 4.2f, 8.6f)
                lineTo(4.2f, 12.2f)
                curveTo(4.2f, 16.51f, 7.69f, 20.0f, 12.0f, 20.0f)
                curveTo(16.31f, 20.0f, 19.8f, 16.51f, 19.8f, 12.2f)
                lineTo(19.8f, 8.6f)
                curveTo(19.8f, 7.5f, 19.6f, 7.0f, 18.6f, 7.0f)
                moveTo(5.4f, 7.0f)
                curveTo(10.2f, 7.2f, 13.8f, 11.4f, 13.2f, 19.91f)
                moveTo(18.6f, 7.0f)
                curveTo(15.8f, 7.0f, 13.4f, 8.3f, 11.75f, 10.75f)
                moveTo(9.09f, 8.12f)
                curveTo(9.9f, 6.1f, 11.0f, 4.6f, 12.0f, 4.5f)
                curveTo(13.0f, 4.6f, 14.2f, 6.0f, 15.09f, 7.77f)
            }
        }.build()
    }

    val Video: ImageVector by lazy {
        ImageVector.Builder("Video", 24.dp, 24.dp, 24f, 24f).apply {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = STROKE_WIDTH,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.5f, 6.5f); lineTo(14.5f, 6.5f)
                quadTo(16.5f, 6.5f, 16.5f, 8.5f); lineTo(16.5f, 15.5f)
                quadTo(16.5f, 17.5f, 14.5f, 17.5f); lineTo(4.5f, 17.5f)
                quadTo(2.5f, 17.5f, 2.5f, 15.5f); lineTo(2.5f, 8.5f)
                quadTo(2.5f, 6.5f, 4.5f, 6.5f)
                moveTo(16.5f, 10.2f); lineTo(21.2f, 7.6f); lineTo(21.2f, 16.4f); lineTo(16.5f, 13.8f)
            }
        }.build()
    }
}
