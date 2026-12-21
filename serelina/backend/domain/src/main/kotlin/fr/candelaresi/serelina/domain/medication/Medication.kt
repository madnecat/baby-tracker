package fr.candelaresi.serelina.domain.medication

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.PersonKind
import java.math.BigDecimal

/** Ce que l'app envoie pour une fiche (H2.15 « Ajouter », H2.16 « Modifier » : le formulaire complet). */
data class MedicationForm(
    /** Le nom d'un médicament « Autre… » ; ignoré avec un préréglage. */
    val name: String?,
    val doseAmount: BigDecimal?,
    val doseUnit: String?,
    val intervalMinutes: Int?,
    val daily: Boolean,
    val maxDosesPer24h: Int?,
)

/** Pourquoi une fiche est refusée : le champ en faute et un message (jamais la valeur reçue). */
data class MedicationProblem(val field: String, val message: String)

/** Une fiche acceptée, ou refusée avec son [MedicationProblem]. */
sealed interface MedicationResult {
    data class Valid(val medication: Medication) : MedicationResult

    data class Invalid(val problem: MedicationProblem) : MedicationResult
}

/**
 * La fiche d'un médicament (B-108 ; api.md « Médicaments », écrans H2.13 à H2.17, planche 25 bis) : l'objet
 * métier de la carte (DDD léger). Il garde les règles qui doivent toujours tenir :
 * - un nom (celui du préréglage, ou celui tapé pour « Autre… ») : 1 à [NAME_MAX] caractères, sans caractère de contrôle ;
 * - une dose habituelle facultative (des fiches reprises de la 0.20 n'en ont pas), positive, 3 décimales au plus ;
 * - une règle : un intervalle **ou** une prise par jour ([daily]) **ou** « à la demande » (ni l'un ni l'autre) ;
 *   un maximum sur 24 h facultatif, sans objet pour une prise par jour.
 *
 * Le préréglage ne sert qu'à choisir le nom : l'app pré-remplit le reste, que la famille peut changer.
 * Quand redonner : [stateAt] (`MedicationState.kt`). Ni base ni HTTP ici.
 */
data class Medication(
    val id: MedicationId,
    val personId: PersonId,
    val name: String,
    val presetKey: String?,
    val doseAmount: BigDecimal?,
    val doseUnit: String?,
    val intervalMinutes: Int?,
    val daily: Boolean,
    val maxDosesPer24h: Int?,
) {
    override fun toString(): String = "Medication(id=$id)"

    /** `PUT …/medications/{id}` (H2.16) : le formulaire complet remplace la fiche ; le préréglage ne change pas. */
    fun edit(form: MedicationForm): MedicationResult = validated(id, personId, presetKey, presetKey?.let { name }, form)

    companion object {
        const val NAME_MAX = 100
        const val UNIT_MAX = 20
        const val INTERVAL_MIN_MINUTES = 15
        /** Jusqu'à un trimestre : une ampoule de vitamine D tous les 3 mois reste une règle, pas « à la demande ». */
        const val INTERVAL_MAX_MINUTES = 92 * 24 * 60
        const val MAX_DOSES_PER_24H = 24
        private val MAX_DOSE = BigDecimal("9999999.999")

        /**
         * `POST …/persons/{p}/medications` (H2.15). [presetKey] : un préréglage de la sorte de cette personne
         * (jamais un préréglage d'adulte pour un enfant), ou rien pour « Autre… ».
         */
        fun create(id: MedicationId, personId: PersonId, kind: PersonKind, presetKey: String?, form: MedicationForm): MedicationResult {
            val preset = presetKey?.let { MedicationPresets.find(it, kind) ?: return invalid("presetKey", "No such preset for this person") }
            return validated(id, personId, preset?.key, preset?.name, form)
        }

        private fun validated(id: MedicationId, personId: PersonId, presetKey: String?, presetName: String?, form: MedicationForm): MedicationResult {
            val name = presetName ?: cleanText(form.name)
            when {
                name == null -> return invalid("name", "A medication needs a name")
                name.length > NAME_MAX -> return invalid("name", "Name is too long")
                name.any(Char::isISOControl) -> return invalid("name", "Name contains a control character")
            }
            val amount = form.doseAmount
            if (amount != null && (amount.signum() <= 0 || amount > MAX_DOSE || amount.stripTrailingZeros().scale() > 3)) {
                return invalid("doseAmount", "Dose must be positive, with at most 3 decimals")
            }
            val unit = cleanText(form.doseUnit)
            if (unit != null && (unit.length > UNIT_MAX || unit.any(Char::isISOControl))) return invalid("doseUnit", "Unit is too long or invalid")
            val interval = form.intervalMinutes
            if (interval != null) {
                if (form.daily) return invalid("intervalMinutes", "Give an interval or once a day, not both")
                if (interval !in INTERVAL_MIN_MINUTES..INTERVAL_MAX_MINUTES) return invalid("intervalMinutes", "Interval must be between 15 minutes and 92 days")
            }
            val max = form.maxDosesPer24h
            if (max != null) {
                if (form.daily) return invalid("maxDosesPer24h", "Once a day has no maximum")
                if (max !in 1..MAX_DOSES_PER_24H) return invalid("maxDosesPer24h", "Maximum must be between 1 and 24")
            }
            return MedicationResult.Valid(
                Medication(id, personId, checkNotNull(name), presetKey, amount?.stripTrailingZeros(), unit, interval, form.daily, max),
            )
        }

        private fun cleanText(raw: String?): String? = raw?.trim()?.takeIf { it.isNotEmpty() }

        private fun invalid(field: String, message: String) = MedicationResult.Invalid(MedicationProblem(field, message))
    }
}
