package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.BRAND_SHARE
import fr.candelaresi.serelina.ui.flow.BrandMark
import fr.candelaresi.serelina.ui.flow.FormWidth
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_qr_code
import fr.candelaresi.serelina.ui.resources.welcome_invitation
import fr.candelaresi.serelina.ui.resources.welcome_login
import fr.candelaresi.serelina.ui.resources.welcome_promise
import fr.candelaresi.serelina.ui.resources.welcome_signup
import fr.candelaresi.serelina.ui.resources.welcome_tagline
import fr.candelaresi.serelina.ui.theme.BrandColors
import fr.candelaresi.serelina.ui.theme.BrandColors.Cream
import fr.candelaresi.serelina.ui.theme.BrandColors.Indigo
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.brandGradient
import io.ktor.client.call.body
import org.jetbrains.compose.resources.stringResource

/** Où mène chaque porte de l'écran de bienvenue. */
internal class WelcomeDoors(val onSignup: () -> Unit, val onLogin: () -> Unit, val onInvitation: () -> Unit)

/**
 * « Bienvenue » : le premier écran sans compte (planches H7.1, H10.16 et H10.20), et l'annonce en cours (H1.19).
 *
 * [onLogoLongPress] : l'entrée de la page de démonstration, dans les versions de test seulement.
 */
@Composable
internal fun WelcomeScreen(
    doors: WelcomeDoors,
    announcement: AnnouncementModel,
    language: LanguageChoice,
    onLogoLongPress: (() -> Unit)? = null,
) = BoxWithConstraints {
    val mark = @Composable { BrandMark(Modifier.onLongPress(onLogoLongPress)) }
    when (WindowClass.of(maxWidth)) {
        WindowClass.Compact -> PhoneWelcome(doors, announcement, language, mark)
        // L'Ardoise descend plus bas : ici, les portes sont au milieu de l'écran, et leur texte Crème doit s'y lire.
        WindowClass.Medium -> BrandScreen(slateUntil = 0.8f) {
            Column(Modifier.widthIn(max = FormWidth), Arrangement.spacedBy(Space.xl), Alignment.CenterHorizontally) {
                AnnouncementBanner(announcement)
                mark()
                Promise()
                DoorsOnGradient(doors, language, linkColor = BrandColors.Cream)
            }
        }
        WindowClass.Large -> Row(Modifier.fillMaxSize().background(Serelina.surface.background)) {
            Column(
                Modifier.weight(BRAND_SHARE).fillMaxHeight().background(brandGradient()).safeDrawingPadding()
                    .verticalScroll(rememberScrollState()).padding(Space.xxl),
                Arrangement.spacedBy(Space.xl, Alignment.CenterVertically),
                Alignment.CenterHorizontally,
            ) {
                CompositionLocalProvider(LocalContentColor provides BrandColors.Cream) {
                    mark()
                    Promise()
                }
            }
            Column(
                Modifier.weight(1 - BRAND_SHARE).fillMaxHeight().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(Space.xxl),
                Arrangement.Center,
                Alignment.CenterHorizontally,
            ) { DoorsOnPage(doors, announcement, language) }
        }
    }
}

/** Sur téléphone, la marque au milieu et les portes en bas, sous le pouce. */
@Composable
private fun PhoneWelcome(
    doors: WelcomeDoors,
    announcement: AnnouncementModel,
    language: LanguageChoice,
    mark: @Composable () -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(brandGradient(slateUntil = 0.5f)).safeDrawingPadding()) {
    val visible = maxHeight
    CompositionLocalProvider(LocalContentColor provides BrandColors.Cream) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = visible)
                .padding(horizontal = Space.l, vertical = Space.m),
            Arrangement.SpaceBetween,
            Alignment.CenterHorizontally,
        ) {
            AnnouncementBanner(announcement)
            Column(Modifier.padding(vertical = Space.xl), Arrangement.spacedBy(Space.xl), Alignment.CenterHorizontally) {
                mark()
                Promise()
            }
            // Sur le Sable du bas, l'Indigo se lit ; le Crème de la planche, non. Le Sable commence plus haut pour ça.
            DoorsOnGradient(doors, language, linkColor = BrandColors.Indigo)
        }
    }
}

@Composable
private fun Promise() = Column(
    Modifier.widthIn(max = 300.dp),
    Arrangement.spacedBy(Space.xl),
    Alignment.CenterHorizontally,
) {
    Text(
        stringResource(Res.string.welcome_tagline),
        textAlign = TextAlign.Center,
        style = Serelina.type.body.copy(fontSize = 17.sp, lineHeight = 24.sp),
    )
    Text(stringResource(Res.string.welcome_promise), textAlign = TextAlign.Center, style = Serelina.type.label)
}

@Composable
private fun DoorsOnGradient(doors: WelcomeDoors, language: LanguageChoice, linkColor: Color) = Column(
    Modifier.fillMaxWidth(),
    Arrangement.spacedBy(10.dp),
    Alignment.CenterHorizontally,
) {
    WelcomePrimaryButton(stringResource(Res.string.welcome_signup), onClick = doors.onSignup)
    WelcomeSecondaryButton(stringResource(Res.string.welcome_login), onClick = doors.onLogin)
    TextAction(stringResource(Res.string.welcome_invitation), doors.onInvitation, color = linkColor, icon = Res.drawable.ic_qr_code)
    LanguageMenu(language, linkColor)
}

/** Sur une grande fenêtre, les portes sont sur la page, à côté de la marque : les boutons ordinaires. */
@Composable
private fun DoorsOnPage(doors: WelcomeDoors, announcement: AnnouncementModel, language: LanguageChoice) = Column(
    Modifier.widthIn(max = FormWidth).fillMaxWidth(),
    Arrangement.spacedBy(Space.m),
    Alignment.CenterHorizontally,
) {
    AnnouncementBanner(announcement)
    PrimaryButton(stringResource(Res.string.welcome_signup), doors.onSignup, Modifier.fillMaxWidth())
    SecondaryButton(stringResource(Res.string.welcome_login), doors.onLogin, Modifier.fillMaxWidth())
    TextAction(stringResource(Res.string.welcome_invitation), doors.onInvitation, icon = Res.drawable.ic_qr_code)
    ListDivider()
    LanguageMenu(language, Serelina.colors.text)
}

private fun Modifier.onLongPress(action: (() -> Unit)?) = if (action == null) this else pointerInput(action) {
    detectTapGestures(onLongPress = { action() })
}
