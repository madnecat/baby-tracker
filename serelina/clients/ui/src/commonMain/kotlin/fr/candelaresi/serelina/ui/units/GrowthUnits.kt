package fr.candelaresi.serelina.ui.units

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.decimal_separator
import fr.candelaresi.serelina.ui.resources.length_cm
import fr.candelaresi.serelina.ui.resources.length_in
import fr.candelaresi.serelina.ui.resources.weight_kg
import fr.candelaresi.serelina.ui.resources.weight_lb_oz
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

// Poids et tailles : en grammes et en millimètres au serveur, en kg et cm ou en livres et pouces à l'écran.

private const val G_PER_OUNCE = 28.3495
internal const val MM_PER_INCH = 25.4
internal const val G_PER_POUND = 16 * G_PER_OUNCE

/** Une livre, en dixièmes d'once. */
internal const val POUND_OUNCE_TENTHS = 160

internal fun ounceTenthsOfGrams(g: Int): Int = (g / G_PER_OUNCE * 10).roundToInt()

internal fun gramsOfOunceTenths(tenths: Int): Int = (tenths / 10.0 * G_PER_OUNCE).roundToInt()

internal fun inchTenths(mm: Int): Int = (mm / MM_PER_INCH * 10).roundToInt()

internal fun mmOfInchTenths(tenths: Int): Int = (tenths / 10.0 * MM_PER_INCH).roundToInt()

/** 5200 → « 5,20 », et 5205 → « 5,205 » : deux décimales au moins. */
internal fun kilogramsText(g: Int, separator: String): String {
    val decimals = (g % 1000).toString().padStart(3, '0')
    return "${g / 1000}$separator" + if (decimals.endsWith('0')) decimals.dropLast(1) else decimals
}

/** « 5,9 kg », « 11 lb 7 oz ». */
@Composable
internal fun weightText(g: Int): String = when (LocalUnits.current) {
    Units.Metric -> stringResource(Res.string.weight_kg, kilogramsText(g, stringResource(Res.string.decimal_separator)).trimEnd('0').trimEnd(',', '.'))
    Units.Imperial -> {
        // Arrondi à l'once : « 11 lb 15,9 oz » ne se lit pas.
        val ounces = (ounceTenthsOfGrams(g) + 5) / 10
        stringResource(Res.string.weight_lb_oz, "${ounces / 16}", "${ounces % 16}")
    }
}

/** « 57 cm », « 22,4 in ». */
@Composable
internal fun lengthText(mm: Int): String {
    val metric = LocalUnits.current == Units.Metric
    val text = tenthsText(if (metric) mm else inchTenths(mm), stringResource(Res.string.decimal_separator), trimZero = true)
    return stringResource(if (metric) Res.string.length_cm else Res.string.length_in, text)
}
