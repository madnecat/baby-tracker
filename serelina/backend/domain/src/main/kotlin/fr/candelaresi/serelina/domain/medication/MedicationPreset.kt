package fr.candelaresi.serelina.domain.medication

import fr.candelaresi.serelina.domain.person.PersonKind
import java.math.BigDecimal

/**
 * Un préréglage de médicament (H2.15 « Préréglage (selon le pays) ») : il pré-remplit la fiche dans l'app,
 * qui l'envoie ensuite complète (dose, intervalle, maximum : tout reste modifiable, la prescription prime).
 *
 * [name] est un identifiant **stocké** (anglais, comme la 0.20) : l'app affiche le nom traduit d'après [key].
 * Un enfant n'a jamais de préréglage d'adulte (`migration-0.20.md`) : sa dose dépend de son poids, elle reste
 * vide et la famille la recopie de l'ordonnance ou de la notice. Repère indicatif, pas un avis médical.
 */
data class MedicationPreset(
    val key: String,
    val name: String,
    val personKind: PersonKind,
    val doseAmount: BigDecimal?,
    val doseUnit: String?,
    val intervalMinutes: Int?,
    val daily: Boolean,
    val maxDosesPer24h: Int?,
)

/**
 * Les préréglages (api.md « Médicaments »). Une seule liste en v1.0, aux valeurs **prudentes** quand la France
 * et le Royaume-Uni diffèrent : paracétamol adulte 1 g toutes les 6 h, 3 prises au plus par 24 h (ANSM : 3 g
 * par jour sans avis médical ; le NHS en permet 4) ; ibuprofène adulte 400 mg toutes les 8 h, 3 au plus.
 * Ce ne sont que des valeurs de départ : la famille suit sa prescription. Le pays est déjà demandé par l'API,
 * pour une liste qui en dépendrait plus tard.
 */
object MedicationPresets {
    private const val HOUR = 60

    val all: List<MedicationPreset> = listOf(
        MedicationPreset("paracetamol", "Paracetamol", PersonKind.CHILD, null, "ml", 6 * HOUR, daily = false, maxDosesPer24h = 4),
        MedicationPreset("ibuprofen", "Ibuprofen", PersonKind.CHILD, null, "ml", 8 * HOUR, daily = false, maxDosesPer24h = 3),
        MedicationPreset("vitamin_d", "Vitamin D", PersonKind.CHILD, null, "drop", null, daily = true, maxDosesPer24h = null),
        MedicationPreset("iron", "Iron", PersonKind.CHILD, null, "ml", null, daily = true, maxDosesPer24h = null),
        MedicationPreset("paracetamol", "Paracetamol", PersonKind.ADULT, BigDecimal.ONE, "g", 6 * HOUR, daily = false, maxDosesPer24h = 3),
        MedicationPreset("ibuprofen", "Ibuprofen", PersonKind.ADULT, BigDecimal(400), "mg", 8 * HOUR, daily = false, maxDosesPer24h = 3),
        MedicationPreset("vitamin_d", "Vitamin D", PersonKind.ADULT, null, null, null, daily = true, maxDosesPer24h = null),
        MedicationPreset("iron", "Iron", PersonKind.ADULT, null, null, null, daily = true, maxDosesPer24h = null),
    )

    /** Le préréglage [key] pour une personne de cette sorte, ou `null`. */
    fun find(key: String, kind: PersonKind): MedicationPreset? = all.firstOrNull { it.key == key && it.personKind == kind }
}
