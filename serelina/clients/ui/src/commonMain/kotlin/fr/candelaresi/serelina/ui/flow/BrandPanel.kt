package fr.candelaresi.serelina.ui.flow

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.app_name
import fr.candelaresi.serelina.ui.resources.symbol_on_dark
import fr.candelaresi.serelina.ui.resources.wordmark_cream
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.brandGradient
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** La part de la marque sur une grande fenêtre (planches H10.13 et H10.16). */
internal const val BRAND_SHARE = 0.42f

/** Le dégradé de marque, son symbole et son nom, puis [content]. À gauche d'une grande fenêtre. */
@Composable
internal fun BrandPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit = {}) = Column(
    modifier.background(brandGradient()).windowInsetsPadding(WindowInsets.safeDrawing.exclude(WindowInsets.safeDrawing.only(WindowInsetsSides.End)))
        .verticalScroll(rememberScrollState()).padding(Space.xxl),
    Arrangement.spacedBy(Space.xl, Alignment.CenterVertically),
    Alignment.CenterHorizontally,
) {
    BrandMark()
    content()
}

/** Le symbole et le mot-symbole, en Crème : sur le dégradé, ou la nuit. [symbol] : le même, qui tourne pendant l'ouverture. */
@Composable
internal fun BrandMark(modifier: Modifier = Modifier, symbol: @Composable () -> Unit = { BrandSymbol() }) =
    Column(modifier, Arrangement.spacedBy(Space.xl), Alignment.CenterHorizontally) {
        symbol()
        Image(painterResource(Res.drawable.wordmark_cream), stringResource(Res.string.app_name), Modifier.height(16.dp))
    }

@Composable
private fun BrandSymbol() = Image(painterResource(Res.drawable.symbol_on_dark), contentDescription = null, Modifier.size(132.dp))
