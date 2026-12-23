package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.units.Dose
import fr.candelaresi.serelina.ui.units.DoseUnit
import kotlin.time.Duration.Companion.minutes
import kotlinx.serialization.Serializable

/** Les noms suggérés, dans l'ordre des pastilles. Le nom seulement : dose, écart et maximum viennent toujours de la famille. */
internal val Presets = listOf("paracetamol", "ibuprofen", "vitamin_d", "iron")

/** Le serveur n'accepte pas plus long. */
private const val NAME_MAX_LENGTH = 100

/** À quel rythme donner un médicament. */
@Serializable
internal sealed interface Rhythm {
    @Serializable
    data class Every(val minutes: Int) : Rhythm

    @Serializable
    data object Daily : Rhythm

    @Serializable
    data object OnDemand : Rhythm
}

/** « Sans » maximum : un choix, et non un oubli. */
internal const val NO_LIMIT = 0

/**
 * La saisie d'une fiche (planches H2.15 et H2.16), à part de son affichage et du nom tapé (qui est dans son champ).
 *
 * [preset] : le nom suggéré choisi ; [typed] : « Autre… », le nom se tape. [limit] : les prises par 24 h, [NO_LIMIT] pour
 * « Sans ». [rhythm] et [limit] vides au départ : l'app ne propose jamais une règle de prise. [otherRhythm],
 * [otherLimit] : la valeur vient de la roue de « Autre… ».
 */
@Serializable
internal data class MedicationCard(
    val preset: String? = null,
    val typed: Boolean = false,
    val dose: Dose? = null,
    val unit: String = DoseUnit.Millilitre.code,
    val rhythm: Rhythm? = null,
    val otherRhythm: Boolean = false,
    val limit: Int? = null,
    val otherLimit: Boolean = false,
) {
    /** Une prise par jour n'a pas de maximum à dire. */
    val asksLimit get() = !daily

    val intervalMinutes get() = (rhythm as? Rhythm.Every)?.minutes
    val daily get() = rhythm == Rhythm.Daily
    val maxDosesPer24h get() = limit?.takeIf { asksLimit && it != NO_LIMIT }

    /** « Paracétamol » tapé sous « Autre… » est le nom suggéré. [presetNames] : les noms suggérés, traduits. */
    fun recognized(name: String, presetNames: Map<String, String>): MedicationCard {
        val known = presetNames.entries.find { typed && sameName(it.value, name) } ?: return this
        return copy(preset = known.key, typed = false)
    }

    /** La fiche à envoyer, ou `null` tant qu'il manque quelque chose. [name] : le nom tapé. */
    fun toRequest(name: String): MedicationRequest? {
        val cleaned = name.trim().take(NAME_MAX_LENGTH)
        if (preset == null && (!typed || cleaned.isEmpty()) || rhythm == null || asksLimit && limit == null) return null
        return MedicationRequest(
            presetKey = preset,
            name = cleaned.takeIf { preset == null },
            doseAmount = dose?.amount,
            doseUnit = unit,
            intervalMinutes = intervalMinutes,
            daily = daily,
            maxDosesPer24h = maxDosesPer24h,
        )
    }

    /** Une seule fiche par médicament : celle qui existe déjà pour ce nom. [presetName] : celui de [preset], traduit. */
    fun existingIn(medications: List<MedicationResponse>, name: String, presetName: String? = null): MedicationResponse? = medications.find {
        if (preset != null) it.presetKey == preset || it.presetKey == null && presetName != null && sameName(it.name, presetName)
        else typed && sameName(it.name, name)
    }

    companion object {
        /** La fiche enregistrée, à changer. */
        fun of(medication: MedicationResponse) = MedicationCard(
            preset = medication.presetKey,
            typed = medication.presetKey == null,
            dose = Dose.of(medication.doseAmount),
            unit = medication.doseUnit ?: DoseUnit.Millilitre.code,
            rhythm = medication.intervalMinutes?.let(Rhythm::Every) ?: if (medication.daily) Rhythm.Daily else Rhythm.OnDemand,
            limit = medication.maxDosesPer24h ?: NO_LIMIT,
        )

        /** Les écarts de la roue : fins au début, puis par heures et par jours, jusqu'à 92 jours. */
        val WheelMinutes: List<Int> = (15..6 * 60 step 15) + (6 * 60 + 30..12 * 60 step 30) + (13 * 60..24 * 60 step 60) + listOf(36 * 60) + (2..92).map { it * MINUTES_PER_DAY }

        val WheelLimits = (1..24).toList()
    }
}

/** Sans majuscules, accents ni espaces en trop : « paracetamol » et « Paracétamol » ne font qu'une fiche. */
private fun sameName(one: String, other: String) = plain(one) == plain(other)

private fun plain(name: String) = name.lowercase().map { Unaccented[it] ?: if (it.isWhitespace() || it == '\u00A0') ' ' else it }.joinToString("").split(' ').filter { it.isNotEmpty() }.joinToString(" ")

private val Unaccented = "àâäáãçéèêëîïíìñôöóòõùûüúÿ".zip("aaaaaceeeeiiiinooooouuuuy").toMap()
