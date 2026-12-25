package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.BRAND_SLATE_UNTIL
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.brandGradient

/**
 * Le dégradé de marque sur tout l'écran, et [content] au milieu, en Crème. Le même en thème clair et sombre.
 *
 * [slateUntil] : jusqu'où descend l'Ardoise avant le Sable (`brandGradient`). [night] : le fond Nuit à la place, pour
 * une ouverture en pleine nuit.
 */
@Composable
internal fun BrandScreen(slateUntil: Float = BRAND_SLATE_UNTIL, night: Boolean = false, content: @Composable ColumnScope.() -> Unit) =
    BoxWithConstraints(Modifier.fillMaxSize().background(brandGround(slateUntil, night)).safeDrawingPadding()) {
        val visible = maxHeight
        CompositionLocalProvider(LocalContentColor provides BrandColors.Cream) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = visible).padding(Space.l),
                Arrangement.spacedBy(Space.xl, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
                content = content,
            )
        }
    }

/** Sur le Sable du bas, l'Indigo se lit ; le Crème de la planche, non. Le Sable commence plus haut pour ça. */
private const val PHONE_SLATE_UNTIL = 0.5f

/**
 * La marque sur un téléphone : [mark] au milieu de la place libre, [bottom] sous le pouce, et [top] pour une annonce.
 * L'ouverture et Bienvenue le partagent : la marque ne bouge pas de l'une à l'autre. [night] : comme [BrandScreen].
 */
@Composable
internal fun PhoneBrandScreen(
    night: Boolean = false,
    top: @Composable () -> Unit = {},
    mark: @Composable ColumnScope.() -> Unit,
    bottom: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(brandGround(PHONE_SLATE_UNTIL, night)).safeDrawingPadding()) {
    val visible = maxHeight
    CompositionLocalProvider(LocalContentColor provides BrandColors.Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = visible)
                .padding(horizontal = Space.l, vertical = Space.m),
            Arrangement.SpaceBetween,
            Alignment.CenterHorizontally,
        ) {
            // Toujours là, même vide : c'est ce qui garde la marque au milieu.
            Box { top() }
            Column(Modifier.padding(vertical = Space.xl), Arrangement.spacedBy(Space.xl), Alignment.CenterHorizontally, mark)
            Column(
                Modifier.fillMaxWidth().heightIn(min = DoorsHeight),
                Arrangement.spacedBy(10.dp),
                Alignment.CenterHorizontally,
                bottom,
            )
        }
    }
}

private fun brandGround(slateUntil: Float, night: Boolean): Brush = if (night) SolidColor(BrandColors.Night) else brandGradient(slateUntil)

/** La hauteur des portes de Bienvenue. */
private val DoorsHeight = 230.dp

/**
 * Les boutons posés sur le dégradé. Ils ne suivent pas le thème, comme lui : [BrandColors] directement.
 *
 * Le second est plein, en Indigo, et pas en contour comme sur la planche H7.1 : sur le Sable du bas, un texte Crème sans
 * fond ne se lisait pas (3 pour 1, il en faut 4,5).
 */
@Composable
internal fun WelcomePrimaryButton(text: String, busy: Boolean = false, onClick: () -> Unit) =
    BrandButton(text, onClick, fill = BrandColors.Cream, content = BrandColors.Indigo, busy = busy)

@Composable
internal fun WelcomeSecondaryButton(text: String, onClick: () -> Unit) =
    BrandButton(text, onClick, fill = BrandColors.Indigo, content = BrandColors.Cream, line = BrandColors.Cream)
