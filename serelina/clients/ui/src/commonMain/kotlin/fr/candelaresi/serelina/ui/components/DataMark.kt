package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import kotlin.math.sqrt

/** Ce que mesure un minuteur. Ces noms, en minuscules, vont tels quels à la carte de l'iPhone (TypeMark.swift). */
internal enum class TimerKind { Sleep, Feeding, Outing, Contraction, Other }

/** Le repère de type devant un minuteur : un point, une bande hachurée pour une sortie, un bloc pour une contraction. Sans sémantique. */
@Composable
internal fun DataMark(kind: TimerKind) {
    val data = Serelina.colors.data
    val color = when (kind) {
        TimerKind.Sleep -> data.sleep
        TimerKind.Feeding -> data.feeding
        TimerKind.Outing -> data.outing
        TimerKind.Contraction, TimerKind.Other -> data.other
    }
    if (kind == TimerKind.Contraction) {
        BlockMark(12.dp)
        return
    }
    if (kind != TimerKind.Outing) {
        Box(Modifier.size(8.dp).background(color, Shapes.pill))
        return
    }
    Canvas(Modifier.size(width = 14.dp, height = 8.dp).clip(RoundedCornerShape(2.dp))) { hatch(color, Offset.Zero, size) }
}

/** Le repère d'une contraction : un bloc. Sans sémantique. */
@Composable
private fun BlockMark(width: Dp) = Box(Modifier.size(width, height = 8.dp).background(Serelina.colors.data.other, RoundedCornerShape(2.dp)))

/** La bande hachurée d'une sortie, dans le rectangle donné. */
internal fun DrawScope.hatch(color: Color, topLeft: Offset, size: Size) =
    clipRect(topLeft.x, topLeft.y, topLeft.x + size.width, topLeft.y + size.height) {
        // Des traits de 2 tous les 6, mesurés en travers : à 45°, cela fait 6 × √2 à l'horizontale.
        val step = 6.dp.toPx() * sqrt(2f)
        var x = topLeft.x - size.height
        while (x < topLeft.x + size.width) {
            drawLine(color, Offset(x, topLeft.y + size.height), Offset(x + size.height, topLeft.y), strokeWidth = 2.dp.toPx())
            x += step
        }
    }
