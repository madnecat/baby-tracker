package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.HouseholdExport
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// L'export JSON mis en tableaux pour un tableur (B-113, H6.8) : un par sujet, les prénoms à la place des
// identifiants, les heures dans le fuseau du foyer (et en UTC pour les saisies, sans ambiguïté au changement
// d'heure). Titres et valeurs sont les codes de l'API : le serveur ne traduit pas (api.md, « Textes affichés »).

internal fun csvTables(data: HouseholdExport, events: Sequence<EventResponse>): List<CsvTable> = with(CsvNames(data)) {
    listOf(
        accountTable(data),
        householdTable(data),
        membersTable(data),
        personsTable(data),
        eventsTable(events),
        medicationsTable(data),
        growthTable(data),
        freezerTable(data),
    )
}

/** Les noms à mettre à la place des identifiants, et les heures du foyer. */
private class CsvNames(data: HouseholdExport) {
    private val zone = ZoneId.of(data.household.timezone)
    private val persons = data.persons.associate { it.id to it.displayName }
    private val members = data.members.associate { it.accountId to it.displayName }
    private val medications = data.medications.associate { it.id to it.name }

    fun person(id: String): String? = persons[id]

    /** Vide pour un ancien membre. */
    fun member(id: String?): String? = id?.let(members::get)

    fun medication(id: String?): String? = id?.let(medications::get)

    fun local(instant: String?): String? = instant?.let { LOCAL.format(Instant.parse(it).atZone(zone)) }

    private companion object {
        val LOCAL: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    }
}

private fun CsvNames.accountTable(data: HouseholdExport) = CsvTable(
    "account",
    listOf("displayName", "email", "language", "units", "theme", "healthConsentAt"),
    sequenceOf(data.account.run { listOf(displayName, email, language, units, theme, local(healthConsentAt)) }),
)

private fun householdTable(data: HouseholdExport) = CsvTable(
    "household",
    listOf("timezone", "nightStart", "nightEnd", "freezerEnabled", "exportedAtUtc"),
    sequenceOf(data.household.run { listOf(timezone, nightStart, nightEnd, freezerEnabled, data.exportedAt) }),
)

private fun CsvNames.membersTable(data: HouseholdExport) = CsvTable(
    "members",
    listOf("displayName", "role", "joinedAt", "entryCount"),
    data.members.asSequence().map { listOf(it.displayName, it.role, local(it.joinedAt), it.entryCount) },
)

private fun personsTable(data: HouseholdExport) = CsvTable(
    "persons",
    listOf("displayName", "kind", "sex", "birthDate", "dueDate", "growthReference", "features", "id"),
    data.persons.asSequence().map {
        listOf(
            it.displayName,
            it.kind,
            it.sex,
            it.birthDate,
            it.dueDate,
            it.growthReference,
            it.features.joinToString(" "),
            it.id,
        )
    },
)

/** Une colonne qui porte le nom de son champ. */
private fun field(key: String): Pair<String, (JsonObject) -> Any?> = key to { it.value(key) }

/** Les colonnes de `details` d'une saisie, une par champ (vide si ce type ne l'a pas). Les pauses ne sont que dans le JSON. */
private val DETAIL_COLUMNS: List<Pair<String, (JsonObject) -> Any?>> = listOf(
    field("firstSide"),
    "leftSeconds" to { (it["sides"] as? JsonObject)?.value("left") },
    "rightSeconds" to { (it["sides"] as? JsonObject)?.value("right") },
    field("quality"),
    field("afterFeed"),
    field("volumeMl"),
    field("contents"),
    field("wet"),
    field("dirty"),
    field("consistency"),
    field("location"),
    field("doseAmount"),
    field("doseUnit"),
    "temperatureC" to { (it.value("tenthsC") as? BigDecimal)?.movePointLeft(1) },
    field("intensity"),
)

/** Un champ simple de `details` : texte, booléen ou nombre ; `null` s'il est absent. */
private fun JsonObject.value(key: String): Any? {
    val primitive = this[key] as? JsonPrimitive ?: return null
    return if (primitive.isString) primitive.contentOrNull else primitive.booleanOrNull ?: primitive.contentOrNull?.toBigDecimalOrNull()
}

private fun CsvNames.eventsTable(events: Sequence<EventResponse>) = CsvTable(
    "events",
    listOf("person", "type", "startedAt", "endedAt", "durationMinutes", "medication") + DETAIL_COLUMNS.map { it.first } +
        listOf("enteredBy", "startedAtUtc", "endedAtUtc", "id"),
    events.map { e ->
        listOf(person(e.personId), e.type, local(e.startedAt), local(e.endedAt), e.durationMinutes(), medication(e.medicationId)) +
            DETAIL_COLUMNS.map { (_, read) -> read(e.details) } +
            listOf(member(e.enteredBy), e.startedAt, e.endedAt, e.id)
    },
)

/** La durée totale, pauses comprises ; vide pour un minuteur en cours. */
private fun EventResponse.durationMinutes(): Long? =
    endedAt?.let { Duration.between(Instant.parse(startedAt), Instant.parse(it)).toMinutes() }

private fun CsvNames.medicationsTable(data: HouseholdExport) = CsvTable(
    "medications",
    listOf("person", "name", "presetKey", "doseAmount", "doseUnit", "intervalMinutes", "daily", "maxDosesPer24h", "archived", "id"),
    data.medications.asSequence().map {
        listOf(
            person(it.personId),
            it.name,
            it.presetKey,
            it.doseAmount?.toBigDecimal()?.stripTrailingZeros(),
            it.doseUnit,
            it.intervalMinutes,
            it.daily,
            it.maxDosesPer24h,
            it.archived,
            it.id,
        )
    },
)

private fun CsvNames.growthTable(data: HouseholdExport) = CsvTable(
    "growth",
    listOf("person", "measuredOn", "weightG", "lengthMm", "headCircumferenceMm", "notes", "enteredBy", "id"),
    data.growthMeasurements.asSequence().map {
        listOf(
            person(it.personId),
            it.measuredOn,
            it.weightG,
            it.lengthMm,
            it.headCircumferenceMm,
            it.notes,
            member(it.enteredBy),
            it.id,
        )
    },
)

private fun CsvNames.freezerTable(data: HouseholdExport) = CsvTable(
    "freezer",
    listOf("reference", "quantityMl", "frozenOn", "expiresOn", "status", "statusAt", "notes", "enteredBy", "id"),
    data.freezerBags.asSequence().map {
        listOf(
            it.reference,
            it.quantityMl,
            it.frozenOn,
            it.expiresOn,
            it.status,
            local(it.statusAt),
            it.notes,
            member(it.enteredBy),
            it.id,
        )
    },
)
