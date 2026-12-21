package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Le temps réel (B-107, docs/v1/api.md « Temps réel »).

/**
 * Un avis du temps réel (`GET /v1/households/{householdId}/live`, WebSocket) : quelque chose a changé, l'app
 * recharge l'écran concerné avec les appels habituels. Jamais de données. `kind` : `ready` (premier message :
 * la connexion reçoit les avis, l'app recharge son écran), `event` (avec `personId` et `id`), `household`,
 * `medication` (avec `personId`), `growth` (avec `personId`, parents seulement), `freezer`.
 */
@Serializable
data class LiveNotice(
    val kind: String,
    val personId: String? = null,
    val id: String? = null,
)

/** Les valeurs de `kind` d'un [LiveNotice]. */
object LiveKind {
    const val EVENT = "event"
    const val HOUSEHOLD = "household"
    const val MEDICATION = "medication"
    const val FREEZER = "freezer"

    /** Les mesures de croissance de `personId` ont changé (B-109) : seulement pour les parents. */
    const val GROWTH = "growth"

    /** Le premier message d'une connexion : elle est branchée, l'app (re)charge son écran (jamais envoyé par `NOTIFY`). */
    const val READY = "ready"
}
