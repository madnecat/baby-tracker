package fr.candelaresi.serelina.ui.units

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.unit_drop
import fr.candelaresi.serelina.ui.resources.unit_g
import fr.candelaresi.serelina.ui.resources.unit_mg
import fr.candelaresi.serelina.ui.resources.unit_ml
import fr.candelaresi.serelina.ui.resources.unit_tablet
import kotlin.jvm.JvmInline
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Une quantité, en millièmes : « 2,5 » s'ajoute et se retire sans erreur d'arrondi, et le serveur garde trois décimales.
 */
@Serializable
@JvmInline
internal value class Dose(val thousandths: Int) {
    val amount: Double get() = thousandths / 1000.0

    /** Pour le serveur : `3` et non `3.0`. */
    fun toJson() = if (thousandths % 1000 == 0) JsonPrimitive(thousandths / 1000) else JsonPrimitive(amount)

    /** « 2,5 », sans zéro inutile. */
    fun text(separator: String): String {
        val decimals = (thousandths % 1000).toString().padStart(3, '0').trimEnd('0')
        return "${thousandths / 1000}" + if (decimals.isEmpty()) "" else separator + decimals
    }

    companion object {
        private const val MAX_AMOUNT = 99_999.0

        fun of(amount: Double?): Dose? = amount?.let { Dose((it * 1000).roundToInt()) }?.takeIf { it.thousandths > 0 }

        /** Ce qui est tapé, avec une virgule ou un point. `null` : rien, zéro, ou pas un nombre. */
        fun parse(typed: String): Dose? = of(amountOf(typed)?.coerceAtMost(MAX_AMOUNT))

        /** Le serveur ne prend pas plus, ni plus de trois décimales. */
        fun fits(typed: String) = (amountOf(typed) ?: 0.0) <= MAX_AMOUNT && typed.substringAfterLast(',', typed.substringAfterLast('.', "")).length <= 3

        private fun amountOf(typed: String) = typed.replace(',', '.').toDoubleOrNull()
    }
}

/** Une unité proposée, et le pas de ses boutons. [code] : la valeur de l'API. */
internal enum class DoseUnit(val code: String, val step: Dose) {
    Millilitre("ml", Dose(500)),
    Milligram("mg", Dose(10_000)),
    Gram("g", Dose(500)),
    Drop("drop", Dose(1000)),
    Tablet("tablet", Dose(500)),
    ;

    companion object {
        /** `null` : une unité écrite par la famille dans la 0.20 (« sachet »), affichée telle quelle. */
        fun of(code: String?) = entries.find { it.code == code }

        fun stepOf(code: String?) = of(code)?.step ?: Dose(1000)
    }
}

/** « ml », « goutte », « sachet ». [dose] : « gouttes » à partir de deux. */
@Composable
internal fun unitText(code: String?, dose: Dose? = null): String {
    val count = if (dose != null && dose.thousandths >= 2000) 2 else 1
    return when (DoseUnit.of(code)) {
        DoseUnit.Millilitre -> stringResource(Res.string.unit_ml)
        DoseUnit.Milligram -> stringResource(Res.string.unit_mg)
        DoseUnit.Gram -> stringResource(Res.string.unit_g)
        DoseUnit.Drop -> pluralStringResource(Res.plurals.unit_drop, count)
        DoseUnit.Tablet -> pluralStringResource(Res.plurals.unit_tablet, count)
        null -> code.orEmpty()
    }
}
