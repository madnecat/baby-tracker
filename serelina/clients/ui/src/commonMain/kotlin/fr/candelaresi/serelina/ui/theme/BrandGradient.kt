package fr.candelaresi.serelina.ui.theme

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.BrandColors.Sand
import fr.candelaresi.serelina.ui.theme.BrandColors.Slate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** Où l'Ardoise laisse place au Sable, de 0 (en haut) à 1 (en bas). */
internal const val BRAND_SLATE_UNTIL = 0.58f

/** Le dégradé de marque à 165° (design-system.md) : réservé à l'identité, dont l'écran de bienvenue. */
internal fun brandGradient(slateUntil: Float = BRAND_SLATE_UNTIL): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val (start, end) = gradientLine(size, degrees = 165.0)
        return LinearGradientShader(
            from = start,
            to = end,
            colors = listOf(BrandColors.Indigo, BrandColors.Slate, BrandColors.Sand),
            colorStops = listOf(0f, slateUntil, 1f),
        )
    }
}

/** Les deux bouts d'un dégradé pour un angle donné, comme `linear-gradient` en CSS : 0° vers le haut, sens horaire. */
internal fun gradientLine(size: Size, degrees: Double): Pair<Offset, Offset> {
    val angle = degrees * PI / 180
    val dx = sin(angle).toFloat()
    val dy = -cos(angle).toFloat()
    val half = (abs(size.width * dx) + abs(size.height * dy)) / 2
    val center = Offset(size.width / 2, size.height / 2)
    return center - Offset(dx * half, dy * half) to center + Offset(dx * half, dy * half)
}
