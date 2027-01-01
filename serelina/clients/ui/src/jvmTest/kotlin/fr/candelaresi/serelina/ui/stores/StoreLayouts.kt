package fr.candelaresi.serelina.ui.stores

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
    AppFrame(app, frame.top, Modifier.padding(start = frame.side.dp, end = frame.side.dp, bottom = frame.bottom.dp).fillMaxSize())
}

/** L'écran de l'app dans son cadre arrondi. [top] : en dp, l'air au-dessus. */
@Composable
private fun AppFrame(app: ImageBitmap, top: Int, modifier: Modifier) = Box(
    modifier.clip(FrameShape)
        // La première ligne de l'app, étirée : la bande du haut a la couleur de l'écran, même assombri par une feuille.
        .drawBehind { drawImage(app, IntOffset.Zero, IntSize(app.width, 1), dstSize = IntSize(size.width.toInt(), size.height.toInt())) }
        .border(1.dp, BrandColors.Slate, FrameShape)
        .padding(top = top.dp),
) {
    Image(BitmapPainter(app), contentDescription = null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.FillWidth)
}

/**
 * L'image des résultats de recherche de l'App Store, qui y remplace les captures : la marque et deux vrais écrans.
 * Le logo, la phrase et le haut du premier écran sont dans la zone sûre, 723 × 343 dp au centre ; le reste peut être recadré.
 * En bas, la barre d'onglets de chaque écran passe sous le bord.
 */
@Composable
internal fun SearchCard(logo: ImageBitmap, tagline: String, day: ImageBitmap, night: ImageBitmap) = Box(Modifier.fillMaxSize().background(brandGradient())) {
    Column(Modifier.padding(start = 288.dp).width(340.dp).fillMaxHeight(), Arrangement.spacedBy(Space.xl, Alignment.CenterVertically)) {
        Image(logo, contentDescription = null)
        Text(tagline, color = BrandColors.Cream, style = Serelina.type.screenTitle)
    }
    SearchScreen(day, x = 672, y = 244)
    SearchScreen(night, x = 1000, y = 308)
}

@Composable
private fun SearchScreen(app: ImageBitmap, x: Int, y: Int) =
    AppFrame(app, top = 12, Modifier.offset(x.dp, y.dp).width(SEARCH_SCREEN_WIDTH.dp).fillMaxHeight())

internal const val SEARCH_SCREEN_WIDTH = 304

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
