package fr.candelaresi.serelina.domain.medication

/**
 * Un nom suggéré de médicament (H2.15 « Préréglage ») : il ne donne **que le nom**. Dose, écart entre deux
 * prises, « une fois par jour » et maximum sont toujours saisis par la famille (décision de Thomas, 21 déc. :
 * l'app ne donne aucun conseil de prise ; tout rappel ou toute limite vient d'elle).
 *
 * [name] est un identifiant **stocké** (anglais, comme la 0.20) : l'app affiche le nom traduit d'après [key].
 */
data class MedicationPreset(val key: String, val name: String)

/** Les noms suggérés (api.md « Médicaments »), les mêmes pour un enfant et pour un adulte. */
object MedicationPresets {
    val all: List<MedicationPreset> = listOf(
        MedicationPreset("paracetamol", "Paracetamol"),
        MedicationPreset("ibuprofen", "Ibuprofen"),
        MedicationPreset("vitamin_d", "Vitamin D"),
        MedicationPreset("iron", "Iron"),
    )

    /** Le nom suggéré [key], ou `null`. */
    fun find(key: String): MedicationPreset? = all.firstOrNull { it.key == key }
}
