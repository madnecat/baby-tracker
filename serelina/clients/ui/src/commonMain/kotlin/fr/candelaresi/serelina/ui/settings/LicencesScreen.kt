package fr.candelaresi.serelina.ui.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.about_licences_intro
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** Un travail d'autrui livré avec l'app. [file] : le texte de sa licence, dans `files/licences`. */
private class ThirdParty(val name: String, val licence: String, val file: String)

/**
 * Leurs licences demandent toutes d'être lisibles dans l'app. Une bibliothèque ajoutée au build s'ajoute ici : la liste vaut
 * pour toutes les apps (js-joda ne sert qu'au web, SLF4J qu'à Android). Skia dessine l'app sur iPhone et le web, avec des
 * bibliothèques incluses dans son code. Le scanner de QR code d'Android est à Google, sous ses propres conditions.
 */
private val ThirdParties = listOf(
    ThirdParty("Kotlin, Compose Multiplatform, AndroidX, Ktor, OkHttp, Okio, kaml", "Apache 2.0", "apache-2.txt"),
    ThirdParty("Inter", "SIL Open Font License 1.1", "inter-ofl.txt"),
    ThirdParty("Lucide", "ISC", "lucide-isc.txt"),
    ThirdParty("QRose", "MIT", "qrose-mit.txt"),
    ThirdParty("Skia", "BSD", "skia-bsd.txt"),
    ThirdParty("ICU", "Unicode", "icu-unicode.txt"),
    ThirdParty("HarfBuzz, FreeType, Expat", "MIT, FreeType", "text-libraries.txt"),
    ThirdParty("libjpeg-turbo, libpng, libwebp, zlib", "IJG, BSD, libpng, zlib", "image-libraries.txt"),
    ThirdParty("js-joda", "BSD", "js-joda-bsd.txt"),
    ThirdParty("SLF4J", "MIT", "slf4j-mit.txt"),
)

/** « Bibliothèques tierces », ouvert depuis « À propos ». Le texte d'une licence se déplie sur place. */
@Composable
internal fun LicencesScreen(place: SettingsPlace) {
    val back = BackLink(stringResource(SettingKind.About.title)) { place.navigator.back(Screen.Setting(SettingKind.Licences)) }
    SettingScreen(place, SettingKind.Licences, back) {
        CardLabel(stringResource(Res.string.about_licences_intro))
        ListCard {
            ThirdParties.forEachIndexed { index, work ->
                Unfolding(work.name, detail = work.licence, divider = index < ThirdParties.lastIndex) { LicenceText(work.file) }
            }
        }
    }
}

@Composable
private fun LicenceText(file: String) {
    val text by produceState("", file) { value = Res.readBytes("files/licences/$file").decodeToString() }
    Text(text, color = Serelina.colors.text2, style = Serelina.type.caption)
}
