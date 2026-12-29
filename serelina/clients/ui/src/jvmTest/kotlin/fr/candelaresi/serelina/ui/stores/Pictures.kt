package fr.candelaresi.serelina.ui.stores

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import fr.candelaresi.serelina.ui.WithLanguage
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** L'image de [content], en pixels exacts. [prepare] : ce qu'il faut toucher avant. */
@OptIn(ExperimentalTestApi::class)
internal fun picture(
    language: AppLanguage,
    width: Int,
    height: Int,
    density: Float,
    prepare: ComposeUiTest.() -> Unit = {},
    content: @Composable () -> Unit,
): ImageBitmap {
    lateinit var focus: FocusManager
    lateinit var image: ImageBitmap
    runDesktopComposeUiTest(width, height) {
        setContent {
            focus = LocalFocusManager.current
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                WithLanguage(language, {}) { SerelinaTheme { content() } }
            }
        }
        waitForIdle()
        prepare()
        // Un doigt ne laisse pas de voile sur ce qu'une feuille ouverte vise au clavier.
        runOnIdle { focus.clearFocus() }
        waitForIdle()
        // Une feuille ouverte a sa propre racine, qui contient aussi ce qu'il y a derrière.
        image = onAllNodes(isRoot()).onLast().captureToImage()
    }
    return image
}

/** Apple et Google refusent la transparence, sauf pour l'icône de Google Play, qui la demande. */
internal fun ImageBitmap.save(target: File, opaque: Boolean = true) {
    val pixels = IntArray(width * height).also { readPixels(it) }
    val image = BufferedImage(width, height, if (opaque) BufferedImage.TYPE_INT_RGB else BufferedImage.TYPE_INT_ARGB)
    image.setRGB(0, 0, width, height, pixels, 0, width)
    ImageIO.write(image, "png", target)
}

internal fun storeFile(language: AppLanguage, path: String) =
    File(System.getProperty("serelina.stores.folder"), "${language.code}/$path").apply { parentFile.mkdirs() }
