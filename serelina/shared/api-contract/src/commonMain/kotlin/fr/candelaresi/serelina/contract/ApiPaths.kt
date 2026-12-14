package fr.candelaresi.serelina.contract

/** Chemins des routes, partagés par le serveur et les clients. */
object ApiPaths {
    const val PREFIX = "/v1"
    const val VERSION = "$PREFIX/version"
}

/** En-têtes HTTP propres à Serelina. */
object ApiHeaders {
    /** Exigé sur toute requête autre que GET, HEAD et OPTIONS (protection contre les requêtes forgées). */
    const val REQUESTED_WITH = "X-Requested-With"
    const val REQUESTED_WITH_VALUE = "serelina"

    /** Identifiant de la requête, renvoyé par le serveur ; à citer quand on signale un problème. */
    const val REQUEST_ID = "X-Request-Id"
}
