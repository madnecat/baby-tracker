package fr.candelaresi.serelina.persistence.live

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.util.UUID

/** Les sortes d'avis envoyés aux apps (`kind` de l'avis, api.md « Temps réel »). */
object LiveKind {
    const val EVENT = "event"
    const val HOUSEHOLD = "household"
    const val MEDICATION = "medication"
    const val FREEZER = "freezer"

    /** Le premier message d'une connexion : elle est branchée, l'app (re)charge son écran (jamais envoyé par `NOTIFY`). */
    const val READY = "ready"
}

/**
 * Ce qu'un pod dit aux autres par PostgreSQL (`NOTIFY`, api.md « Temps réel ») : un changement dans un foyer,
 * à relayer aux apps branchées, ou des droits à revérifier pour un compte. Jamais de données de santé : des
 * identifiants et une sorte de changement, rien d'autre.
 */
sealed interface LiveSignal {
    /**
     * Un avis à relayer aux apps du foyer : [kind] est une valeur de [LiveKind].
     * [parentsOnly] : l'avis concerne une fiche adulte ou un écran de parent, un aidant ne le reçoit pas.
     */
    data class Notice(
        val householdId: HouseholdId,
        val kind: String,
        val personId: PersonId? = null,
        val eventId: EventId? = null,
        val parentsOnly: Boolean = false,
    ) : LiveSignal

    /** Les droits du compte ont changé (déconnexion, rôle, retrait) : ses connexions sont revérifiées tout de suite. */
    data class Access(val accountId: AccountId) : LiveSignal

    companion object {
        /** Le canal `LISTEN` / `NOTIFY` de Serelina. */
        const val CHANNEL = "serelina_live"

        fun encode(signal: LiveSignal): String = when (signal) {
            is Notice -> buildJsonObject {
                put("h", signal.householdId.toString())
                put("k", signal.kind)
                signal.personId?.let { put("p", it.toString()) }
                signal.eventId?.let { put("e", it.toString()) }
                if (signal.parentsOnly) put("po", true)
            }
            is Access -> buildJsonObject { put("a", signal.accountId.toString()) }
        }.toString()

        /** Un avis reçu ; `null` s'il est illisible (il ne vient que de nos pods, mais on ne plante pas pour autant). */
        fun decode(payload: String): LiveSignal? = runCatching {
            val json = Json.parseToJsonElement(payload).jsonObject
            json.text("a")?.let { return@runCatching Access(AccountId(UUID.fromString(it))) }
            Notice(
                householdId = HouseholdId(UUID.fromString(checkNotNull(json.text("h")))),
                kind = checkNotNull(json.text("k")),
                personId = json.text("p")?.let { PersonId(UUID.fromString(it)) },
                eventId = json.text("e")?.let { EventId(UUID.fromString(it)) },
                parentsOnly = json["po"]?.jsonPrimitive?.content == "true",
            )
        }.getOrNull()

        private fun JsonObject.text(key: String): String? = this[key]?.jsonPrimitive?.content
    }
}

/**
 * Publie [signal] pour tous les pods. `NOTIFY` est transactionnel : l'avis ne part qu'au commit, et pas du
 * tout si la transaction est annulée. Si Exposed rejoue le bloc (erreur SQL), l'essai annulé n'a rien envoyé.
 * `pg_notify` est du SQL en texte : PostgreSQL l'impose (pas d'équivalent dans le DSL d'Exposed).
 */
fun JdbcTransaction.publishLive(signal: LiveSignal) {
    exec(
        "SELECT pg_notify(?, ?)",
        listOf(TextColumnType() to LiveSignal.CHANNEL, TextColumnType() to LiveSignal.encode(signal)),
    ) { it.next() }
}
