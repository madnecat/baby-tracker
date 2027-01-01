package fr.candelaresi.serelina.ui.stores

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescriptionExactly
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.welcome_tagline
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.test.AfterTest
import kotlin.test.Test
import org.jetbrains.compose.resources.stringResource

/** Dessine toutes les images des stores. Pas un test : `./gradlew :clients:ui:storeImages`, et docs/v1/stores.md. */
@OptIn(ExperimentalTestApi::class)
internal abstract class StoreImages(private val language: AppLanguage) : ModelTest() {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    @Test
    fun captures() = StoreFormat.entries.forEach { format -> format.screens.forEach { draw(format, it) } }

    @Test
    fun textes_alternatifs() = storeFile(language, "google-play/textes-alternatifs.txt").writeText(
        StoreScreen.entries.joinToString("\n", postfix = "\n") { screen ->
            val alt = screen.alt.of(language)
            check(alt.length <= 140) { "Trop long pour Google Play : $alt" }
            "${screen.name.lowercase()} : $alt"
        },
    )

    private fun draw(format: StoreFormat, screen: StoreScreen) {
        val target = storeFile(language, "${format.folder}/${format.screens.indexOf(screen) + 1}-${screen.name.lowercase()}.png")
        val frame = format.frame ?: return capture(format, format.width, format.height, format.density, screen).save(target)
        val width = format.width - (2 * frame.side * format.density).roundToInt()
        val height = format.height - ((frame.captionHeight + frame.top + frame.bottom) * format.density).roundToInt()
        // Dessinée à la taille de son cadre, l'app reste nette.
        val app = capture(format, width, height, width / frame.appWidth.toFloat(), screen)
        picture(language, format.width, format.height, format.density) { FramedScreen(frame.caption(screen.caption.of(language)), app, frame) }.save(target)
    }

    private fun capture(format: StoreFormat, width: Int, height: Int, density: Float, screen: StoreScreen) = picture(
        language,
        width,
        height,
        density,
        prepare = { format.pressesFor(screen).forEach { press(it.of(language)) } },
    ) { SampleMain(ThemeMode.Light, {}, family = StoreFamily, start = screen.start, onQuit = {}) }

    /** Sans pointeur : un vrai appui laisserait son voile sur l'image. */
    private fun ComposeUiTest.press(text: String) {
        val button = (hasClickAction() or isSelectable()) and (hasText(text) or hasContentDescriptionExactly(text))
        onAllNodes(button).onFirst().performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
    }

    @Test
    fun banniere_de_google_play() {
        val logo = svgImage("serelina-logo-horizontal-sur-fond-sombre.svg", width = 560)
        picture(language, 1024, 500, density = 1f) { FeatureGraphic(logo, stringResource(Res.string.welcome_tagline)) }
            .save(storeFile(language, "google-play/banniere.png"))
    }

    /** Celle de Google Play en plus grand : le logo et la phrase tiennent dans la zone sûre d'Apple, 1646 × 661 au centre. */
    @Test
    fun banniere_de_l_app_store() {
        val logo = svgImage("serelina-logo-horizontal-sur-fond-sombre.svg", width = 1500)
        picture(language, 3840, 1646, density = 2.68f) { FeatureGraphic(logo, stringResource(Res.string.welcome_tagline)) }
            .save(storeFile(language, "app-store/banniere.png"))
    }

    @Test
    fun resultats_de_recherche_de_l_app_store() {
        val logo = svgImage("serelina-logo-horizontal-sur-fond-sombre.svg", width = 960)
        val width = SEARCH_SCREEN_WIDTH * 3
        val (day, night) = listOf(StoreScreen.Today to 750, StoreScreen.Night to 600)
            .map { (screen, height) -> capture(StoreFormat.IphoneMedium, width, height * 3, width / 402f, screen) }
        picture(language, 3840, 2560, density = 3f) { SearchCard(logo, stringResource(Res.string.welcome_tagline), day, night) }
            .save(storeFile(language, "app-store/resultats-de-recherche.png"))
    }

    /** La même pour toutes les langues. Celle de l'App Store part avec l'app. */
    @Test
    fun icone_de_google_play() = svgImage("serelina-icone-app-1024.svg", width = 512).save(storeFile(language, "google-play/icone.png"), opaque = false)
}

internal class FrenchStoreImages : StoreImages(AppLanguage.French)

internal class EnglishStoreImages : StoreImages(AppLanguage.English)
