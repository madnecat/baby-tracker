package fr.candelaresi.serelina.legacy

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

// Les mots que les parents tapaient dans la 0.20 : noms et unités de médicament, en français ou en anglais.

/** Les noms suggérés de la v1.0 (`MedicationPresets`), tels que les écrivent les deux langues, sans accent. */
private val PRESET_NAMES = mapOf(
    "paracetamol" to "paracetamol",
    "ibuprofen" to "ibuprofen",
    "ibuprofene" to "ibuprofen",
    "vitamin d" to "vitamin_d",
    "vitamine d" to "vitamin_d",
    "iron" to "iron",
    "fer" to "iron",
)

/** Les unités de la v1.0 (api.md, « Médicaments ») ; une autre est gardée telle quelle. */
private val UNITS = mapOf(
    "ml" to "ml", "mg" to "mg", "g" to "g",
    "drop" to "drop", "drops" to "drop", "goutte" to "drop", "gouttes" to "drop",
    "tablet" to "tablet", "tablets" to "tablet", "comprime" to "tablet", "comprimes" to "tablet", "cp" to "tablet",
)

private val ACCENTS = Regex("\\p{Mn}+")

private fun plain(text: String): String = Normalizer.normalize(text.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(ACCENTS, "")

/** Le nom suggéré de la v1.0 que ce nom désigne, ou `null` (« Autre »). */
internal fun presetKeyOf(name: String): String? = PRESET_NAMES[plain(name)]

/**
 * Deux noms de même clé partagent une fiche : « Paracetamol » et « paracétamol » sont le même nom suggéré. Pour un
 * autre nom, seules les majuscules ne comptent pas, comme dans l'app.
 */
internal fun medicationKey(name: String): String = presetKeyOf(name) ?: name.lowercase(Locale.ROOT)

/** Une dose de la 0.20 : zéro voulait dire « pas de dose » ; trois décimales au plus en v1.0. */
internal fun LegacyDetails.dose(): BigDecimal? =
    number("doseAmount")?.setScale(3, RoundingMode.HALF_UP)?.takeIf { it.signum() != 0 }?.stripTrailingZeros()

/** L'unité de la dose. Sans dose, aucune : le formulaire de la 0.20 en gardait une par défaut. */
internal fun LegacyDetails.doseUnit(): String? {
    if (dose() == null) return null
    val unit = cleanLine(text("doseUnit")) ?: return null
    return UNITS[plain(unit)] ?: unit
}
