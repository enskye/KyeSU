package me.weishu.kernelsu.ui.component.material

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import kotlin.math.roundToInt

internal val LocalSymbolWeight = staticCompositionLocalOf { 400 }

@Composable
internal fun SymbolIcon(
    symbol: RoundedSymbol,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    selection: State<Float>? = null,
) {
    val resources = LocalContext.current.resources
    val weight = LocalSymbolWeight.current
    val paint = remember(resources, weight) {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = resources.getFont(R.font.material_symbols_rounded)
            textAlign = Paint.Align.CENTER
            if (weight != 400) fontVariationSettings = "'wght' $weight"
        }
    }
    // Resolve each intermediate face only once per navigation item.
    val faces = if (selection != null) remember(paint) {
        arrayOfNulls<Typeface>(21).apply { this[0] = paint.typeface }
    } else null
    val description = if (contentDescription == null) Modifier else Modifier.semantics {
        this.contentDescription = contentDescription
        role = Role.Image
    }
    Canvas(modifier.size(24.dp).then(description)) {
        // Read animation state during drawing so the tab row does not recompose per frame.
        if (selection != null && faces != null) {
            val step = (selection.value.coerceIn(0f, 1f) * 20).roundToInt()
            val face = faces[step]
            if (face == null) {
                paint.typeface = faces[0]
                paint.fontVariationSettings = "'FILL' ${step / 20f}, 'wght' ${400 + step * 10}"
                faces[step] = paint.typeface
            } else {
                paint.typeface = face
            }
        }
        paint.color = tint.toArgb()
        paint.textSize = size.minDimension
        val mirror = symbol.mirror && layoutDirection == LayoutDirection.Rtl
        scale(if (mirror) -1f else 1f, 1f) {
            val baseline = center.y - (paint.ascent() + paint.descent()) / 2f
            drawContext.canvas.nativeCanvas.drawText(symbol.glyph, center.x, baseline, paint)
        }
    }
}
