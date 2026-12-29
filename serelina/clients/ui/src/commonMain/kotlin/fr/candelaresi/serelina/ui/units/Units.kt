package fr.candelaresi.serelina.ui.units

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.temperature_c
import fr.candelaresi.serelina.ui.resources.temperature_f
import fr.candelaresi.serelina.ui.resources.volume_ml
import fr.candelaresi.serelina.ui.resources.volume_oz
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Les unités choisies par le compte. Le serveur ne connaît que le métrique : la conversion se fait à l'affichage. */
internal enum class Units(val code: String) {
    Metric("metric"),
    Imperial("imperial"),
    ;

    companion object {
        /** [code] : `MeResponse.units`. */
        fun of(code: String) = entries.find { it.code == code } ?: Metric

        /** Les unités d'un nouveau compte. [region] : le pays de l'appareil. Au Royaume-Uni, un biberon se compte en ml. */
        fun ofRegion(region: String?) = if (region in ImperialRegions) Imperial else Metric
    }
}

/** Les États-Unis, le Liberia et la Birmanie. */
private val ImperialRegions = setOf("US", "LR", "MM")

internal val LocalUnits = staticCompositionLocalOf { Units.Metric }

private const val ML_PER_OUNCE = 29.5735

internal fun ounceTenths(ml: Int): Int = (ml / ML_PER_OUNCE * 10).roundToInt()

internal fun mlOfOunceTenths(tenths: Int): Int = (tenths / 10.0 * ML_PER_OUNCE).roundToInt()

internal fun fahrenheitTenths(tenthsC: Int): Int = (tenthsC * 9 / 5.0 + 320).roundToInt()

/** « 120 ml », « 4,1 oz ». */
@Composable
internal fun volumeText(ml: Int): String = when (LocalUnits.current) {
    Units.Metric -> stringResource(Res.string.volume_ml, ml)
    Units.Imperial -> stringResource(Res.string.volume_oz, tenthsText(ounceTenths(ml), trimZero = true))
}

/** « 38,1 °C », « 100,6 °F ». */
@Composable
internal fun temperatureText(tenthsC: Int): String = when (LocalUnits.current) {
    Units.Metric -> stringResource(Res.string.temperature_c, tenthsText(tenthsC))
    Units.Imperial -> stringResource(Res.string.temperature_f, tenthsText(fahrenheitTenths(tenthsC)))
}

/** Une dose, sans décimale inutile : « 1 goutte », « 2,5 ml ». Une unité proposée par l'app se traduit ; une autre est celle qu'a écrite la famille. */
@Composable
internal fun doseText(amount: Double?, unit: String?): String? {
    if (amount == null) return null
    val dose = Dose.of(amount)
    return listOfNotNull(dose?.text(stringResource(Res.string.decimal_separator)), unit?.let { unitText(it, dose) }).joinToString("\u00A0")
}

@Composable
private fun tenthsText(tenths: Int, trimZero: Boolean = false): String = tenthsText(tenths, stringResource(Res.string.decimal_separator), trimZero)

/** 381 → « 38,1 ». [trimZero] : « 4 » et pas « 4,0 ». */
internal fun tenthsText(tenths: Int, separator: String, trimZero: Boolean = false): String =
    if (trimZero && tenths % 10 == 0) "${tenths / 10}" else "${tenths / 10}$separator${tenths % 10}"

/** « 5,2 » ou « 5.2 », comme on le tape. `null` : pas encore un nombre. */
internal fun decimalOf(typed: String): Double? = typed.replace(',', '.').toDoubleOrNull()
