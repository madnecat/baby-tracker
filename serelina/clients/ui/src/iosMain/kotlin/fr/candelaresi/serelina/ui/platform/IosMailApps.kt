package fr.candelaresi.serelina.ui.platform

import platform.Foundation.NSURL
import platform.UIKit.UIApplication

/**
 * Les messageries cherchées sur l'iPhone, qui n'a pas de sélecteur : leur nom, et le début d'adresse qui les ouvre.
 *
 * Chaque début est déclaré dans Info.plist (`LSApplicationQueriesSchemes`), sans quoi iOS répond toujours non. Leurs
 * éditeurs ne les documentent pas : ceux-ci sont ceux des bibliothèques ThirdPartyMailer et react-native-email-link.
 * Un début qui changerait ferait seulement disparaître l'app de la liste.
 */
private val KnownMailApps = listOf(
    "Mail" to "message",
    "Gmail" to "googlegmail",
    "Outlook" to "ms-outlook",
    "Yahoo Mail" to "ymail",
    "Proton Mail" to "protonmail",
    "Spark" to "readdle-spark",
)

internal fun installedMailApps(): List<MailApp> {
    val phone = UIApplication.sharedApplication
    return KnownMailApps.mapNotNull { (name, scheme) ->
        val address = NSURL(string = "$scheme://")
        if (phone.canOpenURL(address)) MailApp(name) { phone.openURL(address, emptyMap<Any?, Any>(), null) } else null
    }
}
