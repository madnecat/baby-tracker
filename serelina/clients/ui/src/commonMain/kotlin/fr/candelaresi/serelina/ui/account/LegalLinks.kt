package fr.candelaresi.serelina.ui.account

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import io.ktor.http.Url

/** Les pages que les cases de l'écran « Le compte » font lire (P-14) : `deploy/k3s/base/site`, qui choisit la langue du téléphone. */
internal const val PRIVACY_URL = "https://serelina.candelaresi.fr/confidentialite"
internal const val TERMS_URL = "https://serelina.candelaresi.fr/conditions"

/** [text] avec [link] souligné, qui ouvre [url] quand on le touche. */
internal fun linked(text: String, link: String, url: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val start = text.lastIndexOf(link)
    if (start >= 0) {
        val underlined = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
        addLink(LinkAnnotation.Url(url, underlined), start, start + link.length)
    }
}
