package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.medication.MedicationForm
import fr.candelaresi.serelina.domain.medication.MedicationResult
import java.math.BigDecimal
import java.time.Duration
import java.time.Instant

/** La fiche créée pour un médicament de la 0.20. [archivedAt] rempli : plus pris depuis longtemps, retirée de la liste. */
class ConvertedMedication(val medication: Medication, val createdAt: Instant, val archivedAt: Instant?)

/** La dose d'une prise, et la fiche qu'elle vise. */
internal class MedicationDose(val id: MedicationId, val amount: BigDecimal?, val unit: String?)

/** Ce qui fait une fiche : une personne et un nom ([medicationKey]). */
private data class SheetKey(val person: PersonId, val name: String)

/**
 * Les fiches de médicaments (migration-0.20.md, « Médicaments ») : la 0.20 n'en a pas, chaque prise porte le nom, la
 * dose et l'intervalle. Une fiche par personne et par nom, avec les valeurs de la prise la plus récente.
 */
internal class MedicationConversion(private val now: Instant, private val problems: Problems, private val tolerances: Tolerances) {
    private val sheets = LinkedHashMap<SheetKey, ConvertedMedication>()

    val medications: List<ConvertedMedication> get() = sheets.values.toList()

    /** Crée les fiches de [doses], chacune avec la personne qui l'a prise. */
    fun createSheets(doses: List<Pair<ReadEvent, PersonId>>) {
        val dosesBySheet = LinkedHashMap<SheetKey, MutableList<ReadEvent>>()
        for ((dose, person) in doses) {
            val name = problems.collect(LegacyTable.EVENTS, dose.row.id) { dose.name() } ?: continue
            dosesBySheet.getOrPut(SheetKey(person, medicationKey(name))) { mutableListOf() } += dose
        }
        dosesBySheet.forEach { (key, taken) ->
            val latest = taken.maxWith(compareBy({ it.startedAt }, { it.row.id }))
            problems.collect(LegacyTable.EVENTS, latest.row.id) { sheet(key.person, latest, taken) }?.let { sheets[key] = it }
        }
    }

    /** La fiche et la dose de cette prise ; `null` si la fiche a été refusée (déjà signalé). */
    fun doseOf(event: ReadEvent, person: PersonId): MedicationDose? {
        val sheet = sheets[SheetKey(person, medicationKey(event.name()))] ?: return null
        return MedicationDose(sheet.medication.id, event.details.dose(), event.details.doseUnit())
    }

    private fun sheet(person: PersonId, latest: ReadEvent, taken: List<ReadEvent>): ConvertedMedication {
        val name = latest.name()
        val interval = intervalOf(latest)
        val form = MedicationForm(
            name = name,
            doseAmount = latest.details.dose(),
            doseUnit = latest.details.doseUnit(),
            intervalMinutes = interval,
            daily = false,
            maxDosesPer24h = null,
        )
        val medication = when (val result = Medication.create(MedicationId.random(), person, presetKeyOf(name), form)) {
            is MedicationResult.Valid -> result.medication
            is MedicationResult.Invalid -> reject("médicament refusé par la v1.0 : ${result.problem.field} (${result.problem.message})")
        }
        // Une fiche dont le délai court encore reste active, même après 30 jours (ampoule de vitamine D trimestrielle).
        val inUseUntil = latest.startedAt + maxOf(ARCHIVED_AFTER, Duration.ofMinutes((interval ?: 0).toLong()))
        return ConvertedMedication(
            medication = medication,
            createdAt = taken.minOf { legacyInstant(it.row.createdAt, "created_at") },
            archivedAt = now.takeIf { inUseUntil < now },
        )
    }

    /** `intervalHours` en minutes ; absent ou 0 : « à la demande ». */
    private fun intervalOf(dose: ReadEvent): Int? {
        val minutes = dose.details.number("intervalHours")?.multiply(BigDecimal(60))?.rounded()?.takeIf { it != 0 } ?: return null
        if (minutes in Medication.INTERVAL_MIN_MINUTES..Medication.INTERVAL_MAX_MINUTES) return minutes
        tolerances.count(Tolerance.INTERVAL_DROPPED)
        return null
    }

    private fun ReadEvent.name(): String = cleanLine(details.text("name")) ?: reject("médicament sans nom")

    private companion object {
        val ARCHIVED_AFTER: Duration = Duration.ofDays(30)
    }
}
