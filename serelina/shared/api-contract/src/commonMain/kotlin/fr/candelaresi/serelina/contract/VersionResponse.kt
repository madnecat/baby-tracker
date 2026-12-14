package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

/** Réponse de `GET /v1/version`, l'appel public qui sert à vérifier les clients dès les fondations. */
@Serializable
data class VersionResponse(
    /** Version du backend, par exemple `0.1.0`. */
    val version: String,
    /** Heure du serveur (ISO 8601 UTC) : elle fait foi pour les chronos des clients. */
    val serverNow: String,
)
