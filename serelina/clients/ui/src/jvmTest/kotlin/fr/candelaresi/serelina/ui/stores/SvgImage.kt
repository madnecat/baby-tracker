package fr.candelaresi.serelina.ui.stores

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.io.File
import org.jetbrains.skia.Data
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import org.jetbrains.skia.svg.SVGLength

/** Un SVG de design/assets/svg. */
internal fun svgImage(name: String, width: Int): ImageBitmap {
    val svg = SVGDOM(Data.makeFromBytes(File(System.getProperty("serelina.stores.svg"), name).readBytes()))
    val root = svg.root!!
    val box = checkNotNull(root.viewBox) { "Pas de viewBox dans $name" }
    val scale = width / box.width
    val height = (box.height * scale).toInt()
    svg.setContainerSize(width.toFloat(), height.toFloat())
    root.width = SVGLength(width.toFloat())
    root.height = SVGLength(height.toFloat())
    val surface = Surface.makeRasterN32Premul(width, height)
    svg.render(surface.canvas)
    return surface.makeImageSnapshot().toComposeImageBitmap()
}
