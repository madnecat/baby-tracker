package fr.candelaresi.serelina.ui.opening

import androidx.compose.ui.graphics.Color
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.math.PI
import kotlinx.cinterop.CValue
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGAffineTransformMakeRotation
import platform.CoreGraphics.CGAffineTransformMakeScale
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRect
import platform.CoreGraphics.CGRectMake
import platform.QuartzCore.CALayer
import platform.QuartzCore.CAShapeLayer
import platform.UIKit.UIBezierPath
import platform.UIKit.UIColor
import platform.UIKit.UIView
import platform.UIKit.UIViewAutoresizingFlexibleHeight
import platform.UIKit.UIViewAutoresizingFlexibleWidth

/** La fleur de [OpeningCover] avant qu'elle tourne, au même endroit, dessinée avec les outils d'iOS. */
@OptIn(ExperimentalForeignApi::class)
internal fun stillFlower(theme: ThemeMode, bounds: CValue<CGRect>): UIView {
    val colors = if (theme.colors.isDark) SymbolColors.OnDark else SymbolColors.OnLight
    val symbol = CALayer().apply {
        this.bounds = CGRectMake(0.0, 0.0, 100.0, 100.0)
        position = bounds.useContents { CGPointMake(size.width / 2, size.height / 2) }
        setAffineTransform((SymbolSize.value / 100.0).let { CGAffineTransformMakeScale(it, it) })
        opacity = if (theme == ThemeMode.Night) NIGHT_SYMBOL_ALPHA else 1f
        Dots.forEach { addSublayer(ovalLayer(it, colors.dots)) }
        Petals.forEach { addSublayer(ovalLayer(it, colors.petals)) }
    }
    return UIView(frame = bounds).apply {
        backgroundColor = theme.colors.page.background.toUIColor()
        autoresizingMask = UIViewAutoresizingFlexibleWidth or UIViewAutoresizingFlexibleHeight
        layer.addSublayer(symbol)
    }
}

/** Un calque de tout le carré : il tourne autour de son centre. */
@OptIn(ExperimentalForeignApi::class)
private fun ovalLayer(oval: Oval, color: Color) = CAShapeLayer().apply {
    frame = CGRectMake(0.0, 0.0, 100.0, 100.0)
    path = with(oval.bounds) { UIBezierPath.bezierPathWithOvalInRect(CGRectMake(left.toDouble(), top.toDouble(), width.toDouble(), height.toDouble())) }.CGPath
    fillColor = color.copy(alpha = color.alpha * oval.alpha).toUIColor().CGColor
    setAffineTransform(CGAffineTransformMakeRotation(oval.degrees * PI / 180))
    // Sans ça, les bords seraient flous une fois agrandis.
    contentsScale = 4.0
}

private fun Color.toUIColor() = UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
