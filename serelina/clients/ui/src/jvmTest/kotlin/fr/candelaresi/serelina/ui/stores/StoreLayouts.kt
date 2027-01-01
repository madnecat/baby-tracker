package fr.candelaresi.serelina.ui.stores

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.brandGradient

private val FrameShape = RoundedCornerShape(28.dp)

/** Une capture de l'app sous sa phrase. Pas de téléphone dessiné : Apple impose les siens, Google les déconseille. */
@Composable
internal fun FramedScreen(caption: String, app: ImageBitmap, frame: Frame) = Column(Modifier.fillMaxSize().background(BrandColors.Indigo)) {
    Box(Modifier.fillMaxWidth().height(frame.captionHeight.dp).padding(horizontal = Space.xl), Alignment.Center) {
        Text(caption, color = BrandColors.Cream, style = Serelina.type.screenTitle, textAlign = TextAlign.Center, onTextLayout = {
            check(it.lineCount <= 2) { "Trop long pour deux lignes : $caption" }
        })
    }
    Box(
        Modifier.padding(start = frame.side.dp, end = frame.side.dp, bottom = frame.bottom.dp).fillMaxSize().clip(FrameShape)
            // La première ligne de l'app, étirée : la bande du haut a la couleur de l'écran, même assombri par une feuille.
            .drawBehind { drawImage(app, IntOffset.Zero, IntSize(app.width, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt())) }
            .border(1.dp, BrandColors.Slate, FrameShape)
            .padding(top = frame.top.dp),
    ) {
        Image(BitmapPainter(app), contentDescription = null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.FillWidth)
    }
}

/** La bannière des deux stores. Rien d'important au bord : ils la recadrent. */
@Composable
internal fun FeatureGraphic(logo: ImageBitmap, tagline: String) = Column(
    Modifier.fillMaxSize().background(brandGradient()),
    Arrangement.spacedBy(Space.xl, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    Image(logo, contentDescription = null)
    Text(tagline, color = BrandColors.Cream, style = Serelina.type.screenTitle)
}
