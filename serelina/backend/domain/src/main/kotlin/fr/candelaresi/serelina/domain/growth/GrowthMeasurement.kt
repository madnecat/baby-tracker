package fr.candelaresi.serelina.domain.growth

import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.PersonId
import java.time.LocalDate

/** Ce que l'app envoie pour une mesure (H4.6 « + mesure », et sa correction : le formulaire complet). */
data class GrowthForm(
    val measuredOn: LocalDate,
    val weightG: Int?,
    val lengthMm: Int?,
    val headCircumferenceMm: Int?,
    val notes: String?,
) {
    override fun toString(): String = "GrowthForm(measuredOn=$measuredOn)"
}

/** Pourquoi une mesure est refusée : le champ en faute et un message (jamais la valeur reçue). */
data class GrowthProblem(val field: String, val message: String)

/** Une mesure acceptée, ou refusée avec son [GrowthProblem]. */
sealed interface GrowthResult {
    data class Valid(val measurement: GrowthMeasurement) : GrowthResult

    data class Invalid(val problem: GrowthProblem) : GrowthResult
}

/**
 * Une mesure de croissance d'un enfant (B-109 ; api.md « Tendances et croissance », écrans H4.6 et H4.7) :
 * l'objet métier de la carte (DDD léger). Il garde les règles qui doivent toujours tenir :
 * - au moins une valeur : poids (grammes), taille (millimètres) ou tour de tête (millimètres), chacune dans
 *   une plage plausible pour un enfant ([WEIGHT_G], [LENGTH_MM], [HEAD_MM]) ;
 * - un jour de mesure choisi ni avant la naissance, ni après aujourd'hui (jour du fuseau du foyer) ; jamais pour
 *   un enfant à venir. Un jour déjà enregistré n'est pas rejugé quand on corrige les valeurs : la date de
 *   naissance a pu être corrigée après coup (B-106), la mesure doit rester corrigeable ;
 * - une note facultative : texte libre, donc donnée de santé (jamais dans les logs), [NOTES_MAX] caractères
 *   au plus, sans caractère de contrôle sauf le retour à la ligne (une tabulation devient une espace).
 *
 * Unités entières en base et dans l'API (g, mm) : l'app affiche kg et cm, ou les unités impériales. Ni base ni HTTP ici.
 */
data class GrowthMeasurement(
    val id: GrowthMeasurementId,
    val personId: PersonId,
    val measuredOn: LocalDate,
    val weightG: Int?,
    val lengthMm: Int?,
    val headCircumferenceMm: Int?,
    val notes: String?,
) {
    override fun toString(): String = "GrowthMeasurement(id=$id)"

    /** Corriger la mesure (H4.6) : le formulaire complet la remplace ; l'enfant ne change pas. */
    fun edit(form: GrowthForm, birthDate: LocalDate?, today: LocalDate): GrowthResult =
        validated(id, personId, form, birthDate, today, dateChosen = form.measuredOn != measuredOn)

    companion object {
        /** De 200 g (grand prématuré) à 60 kg : au-delà des courbes OMS (5 ans), la mesure reste notée. */
        val WEIGHT_G = 200..60_000

        /** De 15 cm à 1,80 m. */
        val LENGTH_MM = 150..1_800

        /** De 15 à 70 cm. */
        val HEAD_MM = 150..700

        /** La note la plus longue (contrainte de la base, en caractères). */
        const val NOTES_MAX = 500

        /** Une nouvelle mesure de l'enfant [personId], né le [birthDate] (`null` : à venir). */
        fun create(id: GrowthMeasurementId, personId: PersonId, form: GrowthForm, birthDate: LocalDate?, today: LocalDate): GrowthResult =
            validated(id, personId, form, birthDate, today, dateChosen = true)

        /** [dateChosen] : le jour vient d'être choisi (création, ou jour changé), il doit donc être plausible. */
        private fun validated(
            id: GrowthMeasurementId,
            personId: PersonId,
            form: GrowthForm,
            birthDate: LocalDate?,
            today: LocalDate,
            dateChosen: Boolean,
        ): GrowthResult {
            val notes = form.notes?.replace("\r\n", "\n")?.replace('\t', ' ')?.trim()?.takeIf { it.isNotEmpty() }
            val problem = when {
                birthDate == null -> GrowthProblem("measuredOn", "A child not born yet has no measurements")
                dateChosen && form.measuredOn.isBefore(birthDate) -> GrowthProblem("measuredOn", "Measurement date is before birth")
                dateChosen && form.measuredOn.isAfter(today) -> GrowthProblem("measuredOn", "Measurement date is in the future")
                form.weightG == null && form.lengthMm == null && form.headCircumferenceMm == null ->
                    GrowthProblem("weightG", "Give a weight, a length or a head circumference")
                form.weightG != null && form.weightG !in WEIGHT_G -> GrowthProblem("weightG", "Weight must be between 200 g and 60 kg")
                form.lengthMm != null && form.lengthMm !in LENGTH_MM -> GrowthProblem("lengthMm", "Length must be between 15 cm and 1.80 m")
                form.headCircumferenceMm != null && form.headCircumferenceMm !in HEAD_MM ->
                    GrowthProblem("headCircumferenceMm", "Head circumference must be between 15 and 70 cm")
                notes != null && notes.codePointCount(0, notes.length) > NOTES_MAX -> GrowthProblem("notes", "Notes are too long")
                notes != null && notes.any { it.isISOControl() && it != '\n' } -> GrowthProblem("notes", "Notes contain a control character")
                else -> null
            }
            if (problem != null) return GrowthResult.Invalid(problem)
            return GrowthResult.Valid(
                GrowthMeasurement(id, personId, form.measuredOn, form.weightG, form.lengthMm, form.headCircumferenceMm, notes),
            )
        }
    }
}
