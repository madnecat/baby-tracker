package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.medication.MedicationForm
import fr.candelaresi.serelina.domain.medication.MedicationPresets
import fr.candelaresi.serelina.domain.medication.MedicationResult
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant
import java.util.Locale

/** La fiche créée pour un médicament de la 0.20. [archivedAt] rempli : plus pris depuis longtemps, retirée de la liste. */
class ConvertedMedication(val medication: Medication, val createdAt: Instant, val archivedAt: Instant?)

/** La dose d'une prise, et la fiche qu'elle vise. */
internal class MedicationDose(val id: MedicationId, val amount: BigDecimal?, val unit: String?)

/**
 * Les fiches de médicaments (migration-0.20.md, « Médicaments ») : la 0.20 n'en a pas, chaque prise porte le nom, la
 * dose et l'intervalle. Une fiche par personne et par nom, sans tenir compte des majuscules (en v1.0, une seule fiche
 * active par nom), avec les valeurs de la prise la plus récente.
 */
internal class MedicationConversion(private val now: Instant, private val problems: Problems) {
    private val sheets = LinkedHashMap<Pair<PersonId, String>, ConvertedMedication>()

    val medications: List<ConvertedMedication> get() = sheets.values.toList()

    /** Les intervalles hors des bornes de la v1.0 : la fiche devient « à la demande », et le compte rendu le dit. */
    var intervalsDropped = 0
        private set

    /** Crée les fiches de [doses], chacune avec la personne qui l'a prise. */
    fun createSheets(doses: List<Pair<ReadEvent, PersonId>>) {
        doses
            .mapNotNull { (dose, person) -> problems.collect(LegacyTable.EVENTS, dose.row.id) { (person to nameKey(dose.name())) to dose } }
            .groupBy({ it.first }, { it.second })
            .forEach { (key, taken) ->
                val latest = taken.maxWith(compareBy({ it.startedAt }, { it.row.id }))
                problems.collect(LegacyTable.EVENTS, latest.row.id) { sheet(key.first, latest, taken) }?.let { sheets[key] = it }
            }
    }

    /** La fiche et la dose de cette prise ; `null` si la fiche a été refusée (déjà signalé). */
    fun doseOf(event: ReadEvent, person: PersonId): MedicationDose? {
        val sheet = sheets[person to nameKey(event.name())] ?: return null
        return MedicationDose(sheet.medication.id, event.details.dose(), cleanLine(event.details.text("doseUnit")))
    }

    private fun sheet(person: PersonId, latest: ReadEvent, taken: List<ReadEvent>): ConvertedMedication {
        val name = latest.name()
        val form = MedicationForm(
            name = name,
            doseAmount = latest.details.dose(),
            doseUnit = latest.details.text("doseUnit"),
            intervalMinutes = intervalOf(latest),
            daily = false,
            maxDosesPer24h = null,
        )
        val preset = MedicationPresets.all.firstOrNull { it.name.equals(name, ignoreCase = true) }
        val medication = when (val result = Medication.create(MedicationId.random(), person, preset?.key, form)) {
            is MedicationResult.Valid -> result.medication
            is MedicationResult.Invalid -> reject("médicament refusé par la v1.0 : ${result.problem.field} (${result.problem.message})")
        }
        return ConvertedMedication(
            medication = medication,
            createdAt = taken.minOf { legacyInstant(it.row.createdAt, "created_at") },
            archivedAt = now.takeIf { latest.startedAt < now.minus(ARCHIVED_AFTER) },
        )
    }

    /** `intervalHours` en minutes ; absent ou 0 : « à la demande ». */
    private fun intervalOf(dose: ReadEvent): Int? {
        val minutes = dose.details.number("intervalHours")?.multiply(BigDecimal(60))?.rounded()?.takeIf { it != 0 } ?: return null
        if (minutes in Medication.INTERVAL_MIN_MINUTES..Medication.INTERVAL_MAX_MINUTES) return minutes
        intervalsDropped++
        return null
    }

    private fun ReadEvent.name(): String = cleanLine(details.text("name")) ?: reject("médicament sans nom")

    private fun nameKey(name: String): String = name.lowercase(Locale.ROOT)

    private companion object {
        val ARCHIVED_AFTER: Duration = Duration.ofDays(30)
    }
}
