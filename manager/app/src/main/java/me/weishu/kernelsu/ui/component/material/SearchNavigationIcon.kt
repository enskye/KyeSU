package me.weishu.kernelsu.ui.component.material

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Composable
internal fun SearchNavigationIcon(progress: () -> Float) {
    val color = LocalContentColor.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Canvas(Modifier.size(24.dp)) {
        val fraction = progress().coerceIn(0f, 1f)
        val scale = size.width / 24f

        fun point(searchX: Float, searchY: Float, backX: Float, backY: Float): Offset {
            val position = lerp(Offset(searchX, searchY), Offset(backX, backY), fraction)
            val x = if (isRtl) 24f - position.x else position.x
            return Offset(x, position.y) * scale
        }

        val tip = point(4.5f, 10f, 4f, 12f)
        val upperEnd = point(15.5f, 10f, 11f, 5f)
        val lowerEnd = point(15.5f, 10f, 11f, 19f)
        val upperStartControl = point(4.5f, 2.67f, 6.33f, 9.67f)
        val upperEndControl = point(15.5f, 2.67f, 8.67f, 7.33f)
        val lowerStartControl = point(4.5f, 17.33f, 6.33f, 14.33f)
        val lowerEndControl = point(15.5f, 17.33f, 8.67f, 16.67f)

        // The two halves of the lens open into the arrowhead as the handle straightens.
        val lens = Path().apply {
            moveTo(upperEnd.x, upperEnd.y)
            cubicTo(upperEndControl.x, upperEndControl.y, upperStartControl.x, upperStartControl.y, tip.x, tip.y)
            cubicTo(lowerStartControl.x, lowerStartControl.y, lowerEndControl.x, lowerEndControl.y, lowerEnd.x, lowerEnd.y)
        }
        drawPath(lens, color, style = Stroke(width = 2f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(
            color,
            start = point(14f, 14f, 4f, 12f),
            end = point(20f, 20f, 20f, 12f),
            strokeWidth = 2f * scale,
            cap = StrokeCap.Round,
        )
    }
}
