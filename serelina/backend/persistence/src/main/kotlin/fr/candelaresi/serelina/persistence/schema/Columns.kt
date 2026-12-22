package fr.candelaresi.serelina.persistence.schema

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.AnnouncementId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.Role
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ColumnType
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.postgresql.util.PGobject
import java.time.Instant
import java.time.ZoneOffset

// Les types de colonnes de Serelina pour Exposed (le « DSL », l'équivalent de LINQ to SQL : les requêtes
// s'écrivent en Kotlin sur des tables décrites ici, et le compilateur vérifie noms de colonnes et types).
// Décision de Thomas du 2026-12-20 (B-105). Les tables elles-mêmes sont créées par les migrations Flyway,
// jamais par Exposed : ces objets ne font que les décrire.
//
// Chaque identifiant est lu et écrit directement dans son type (DDD léger) : une colonne `AccountId` ne
// se compare pas par erreur à un `HouseholdId`.

fun Table.accountId(name: String): Column<AccountId> = javaUUID(name).transform({ AccountId(it) }, { it.value })

fun Table.householdId(name: String): Column<HouseholdId> = javaUUID(name).transform({ HouseholdId(it) }, { it.value })

fun Table.personId(name: String): Column<PersonId> = javaUUID(name).transform({ PersonId(it) }, { it.value })

fun Table.invitationId(name: String): Column<InvitationId> = javaUUID(name).transform({ InvitationId(it) }, { it.value })

fun Table.eventId(name: String): Column<EventId> = javaUUID(name).transform({ EventId(it) }, { it.value })

fun Table.medicationId(name: String): Column<MedicationId> = javaUUID(name).transform({ MedicationId(it) }, { it.value })

fun Table.growthMeasurementId(name: String): Column<GrowthMeasurementId> = javaUUID(name).transform({ GrowthMeasurementId(it) }, { it.value })

fun Table.freezerBagId(name: String): Column<FreezerBagId> = javaUUID(name).transform({ FreezerBagId(it) }, { it.value })

fun Table.announcementId(name: String): Column<AnnouncementId> = javaUUID(name).transform({ AnnouncementId(it) }, { it.value })

/**
 * Une colonne `jsonb`, lue et écrite comme un [JsonObject]. Exposed n'a de colonne JSON que dans un module à
 * part : ce petit type suffit (le contenu est vérifié par le domaine, la base vérifie que c'est un objet).
 */
fun Table.jsonb(name: String): Column<JsonObject> = registerColumn(name, JsonbColumnType())

class JsonbColumnType : ColumnType<JsonObject>() {
    override fun sqlType(): String = "JSONB"

    override fun valueFromDB(value: Any): JsonObject = Json.parseToJsonElement(
        when (value) {
            is PGobject -> checkNotNull(value.value)
            else -> value.toString()
        },
    ).jsonObject

    override fun notNullValueToDB(value: JsonObject): Any = PGobject().apply {
        type = "jsonb"
        this.value = value.toString()
    }

    override fun nonNullValueToString(value: JsonObject): String = "'${value.toString().replace("'", "''")}'"
}

/** `parent` ou `caregiver` en base, [Role] en Kotlin. */
fun Table.role(name: String): Column<Role> = text(name).transform({ Role.trusted(it) }, { it.code })

/**
 * Un `timestamptz` lu et écrit comme un [Instant] (UTC). Passe par `OffsetDateTime` : le fuseau de la
 * machine ou de la session n'entre jamais en jeu (les tests tournent en `Asia/Kolkata` pour le vérifier).
 */
fun Table.instant(name: String): Column<Instant> =
    timestampWithTimeZone(name).transform({ it.toInstant() }, { it.atOffset(ZoneOffset.UTC) })

/** Une colonne `jsonb` qui tient un tableau (`display_preferences.dismissed_suggestions`, B-112). */
fun Table.jsonbArray(name: String): Column<JsonArray> = registerColumn(name, JsonbArrayColumnType())

class JsonbArrayColumnType : ColumnType<JsonArray>() {
    override fun sqlType(): String = "JSONB"

    override fun valueFromDB(value: Any): JsonArray = Json.parseToJsonElement(
        when (value) {
            is PGobject -> checkNotNull(value.value)
            else -> value.toString()
        },
    ).jsonArray

    override fun notNullValueToDB(value: JsonArray): Any = PGobject().apply {
        type = "jsonb"
        this.value = value.toString()
    }

    override fun nonNullValueToString(value: JsonArray): String = "'${value.toString().replace("'", "''")}'"
}
