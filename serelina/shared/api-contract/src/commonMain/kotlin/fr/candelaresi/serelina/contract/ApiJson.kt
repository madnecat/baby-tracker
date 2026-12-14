package fr.candelaresi.serelina.contract

import kotlinx.serialization.json.Json

/**
 * Réglages JSON communs au serveur et aux clients.
 *
 * `ignoreUnknownKeys` : en v1, le serveur ajoute des champs ; une app plus ancienne doit les ignorer.
 */
val ApiJson: Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}
