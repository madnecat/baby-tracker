package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.display.DisplayPreferences
import fr.candelaresi.serelina.domain.display.RawDisplayPreferences
import fr.candelaresi.serelina.persistence.lockUntilCommit
import fr.candelaresi.serelina.persistence.schema.DisplayPreferencesTable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert
import java.time.Instant

// Les préférences d'affichage d'un compte dans son foyer (B-112 ; table `display_preferences`, V002), en DSL
// Exposed. Les colonnes JSON gardent des codes (cartes, graphiques, suggestions) : un code qu'une version plus
// récente aurait écrit et que celle-ci ne connaît pas est simplement ignoré à la lecture.

/** Les préférences de [accountId] dans le foyer déclaré ; celles par défaut s'il n'en a jamais enregistré. */
fun JdbcTransaction.displayPreferences(householdId: HouseholdId, accountId: AccountId): DisplayPreferences =
    DisplayPreferencesTable.selectAll()
        .where { (DisplayPreferencesTable.householdId eq householdId) and (DisplayPreferencesTable.accountId eq accountId) }
        .singleOrNull()
        ?.let { row ->
            val today = row[DisplayPreferencesTable.todayCards]
            val trends = row[DisplayPreferencesTable.trendsCards]
            DisplayPreferences.trusted(
                RawDisplayPreferences(
                    todayMode = today["mode"]?.jsonPrimitive?.contentOrNull ?: "auto",
                    todayOrder = today.codes("order").orEmpty(),
                    todayHidden = today.codes("hidden").orEmpty(),
                    trendCharts = trends.codes("charts"),
                    dismissedSuggestions = row[DisplayPreferencesTable.dismissedSuggestions].mapNotNull { it.jsonPrimitive.contentOrNull },
                ),
                row[DisplayPreferencesTable.displayedPersonId],
            )
        }
        ?: DisplayPreferences.DEFAULT

/** Un changement à la fois pour ce compte, jusqu'à la fin de la transaction. Un verrou de ligne ne suffirait pas : la ligne n'existe pas la première fois. */
fun JdbcTransaction.lockDisplayPreferences(householdId: HouseholdId, accountId: AccountId) =
    lockUntilCommit("display-preferences:$householdId:$accountId")

/** Enregistre (remplace) les préférences de [accountId] dans le foyer déclaré. */
fun JdbcTransaction.saveDisplayPreferences(householdId: HouseholdId, accountId: AccountId, prefs: DisplayPreferences, now: Instant) {
    DisplayPreferencesTable.upsert {
        it[DisplayPreferencesTable.householdId] = householdId
        it[DisplayPreferencesTable.accountId] = accountId
        it[displayedPersonId] = prefs.displayedPersonId
        it[todayCards] = buildJsonObject {
            put("mode", if (prefs.todayCards.fixed) "fixed" else "auto")
            put("order", JsonArray(prefs.todayCards.order.map { c -> JsonPrimitive(c.code) }))
            put("hidden", JsonArray(prefs.todayCards.hidden.map { c -> JsonPrimitive(c.code) }))
        }
        it[trendsCards] = prefs.trendCharts?.let { charts -> buildJsonObject { put("charts", JsonArray(charts.map { c -> JsonPrimitive(c.code) })) } }
            ?: JsonObject(emptyMap())
        it[dismissedSuggestions] = JsonArray(prefs.dismissedSuggestions.map { s -> JsonPrimitive(s.code) })
        it[updatedAt] = now
    }
}

private fun JsonObject.codes(key: String): List<String>? = (this[key] as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }
