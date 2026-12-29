package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage

/**
 * La version des textes acceptés à l'inscription, gardée avec le compte (P-30) : la date « En vigueur depuis » des pages
 * légales (`site-test.sh` les compare). À changer avec elle, quand un des textes ou la phrase des cases change.
 */
internal const val LEGAL_VERSION = "2027-01-01"

/** Les pages légales (P-14) : `deploy/k3s/base/site`. */
internal enum class LegalPage(private val path: String, private val anchor: String = "") {
    Privacy("confidentialite"),
    Terms("conditions"),

    /** « Mentions légales » : au bas des conditions. */
    Notice("conditions", "#mentions"),
    ;

    /** Sans `lang`, le site prendrait la langue du navigateur. */
    fun url(language: AppLanguage) = "https://serelina.candelaresi.fr/$path?lang=${language.code}$anchor"

    /** Son adresse dans la langue affichée. */
    @Composable
    fun url() = url(AppLanguage.of(currentLanguage()))
}

/** [text] avec [link] souligné, qui ouvre [url] quand on le touche. */
internal fun linked(text: String, link: String, url: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val start = text.lastIndexOf(link)
    if (start >= 0) {
        val underlined = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
        addLink(LinkAnnotation.Url(url, underlined), start, start + link.length)
    }
}
