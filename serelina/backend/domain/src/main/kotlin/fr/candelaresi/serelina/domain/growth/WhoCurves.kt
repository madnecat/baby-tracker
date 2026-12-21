package fr.candelaresi.serelina.domain.growth

import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.Sex
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Ce que montre une courbe OMS (H4.6 : onglets Poids, Taille, Tour de tête). [unitsPerTableUnit] passe des
 * unités des tables de l'OMS (kg, cm) à celles de l'API (g, mm). [file] : le nom des tables dans `resources/who/`.
 */
enum class GrowthIndicator(val file: String, val unitsPerTableUnit: Double) {
    WEIGHT("weight", 1_000.0),

    /** Taille couchée : les tables de l'OMS s'arrêtent à 24 mois (après, la taille debout a d'autres tables). */
    LENGTH("length", 10.0),
    HEAD_CIRCUMFERENCE("head-circumference", 10.0),
}

/** Un point des courbes OMS : à [ageMonths] mois révolus, la valeur de chaque centile de [WhoCurves.PERCENTILES] (g ou mm). */
data class WhoCurvePoint(val ageMonths: Int, val values: List<Int>)

/**
 * Les courbes de référence de l'OMS (B-109 ; reprises de la 0.20, `web/src/lib/whoPercentiles.js` et
 * `web/src/data/who/`). Les tables donnent, mois par mois, les paramètres L, M, S de la méthode LMS de
 * l'OMS ; la valeur d'un centile se calcule à partir du score z de ce centile.
 *
 * Seulement des courbes : jamais le centile d'une mesure ni un verdict (design/decisions.md : « pas de norme
 * ni de verdict, sauf les courbes OMS avec leur avertissement toujours visible »).
 */
object WhoCurves {
    /** Les centiles tracés (H4.6) : 3, 15, 50, 85, 97. */
    val PERCENTILES = listOf(3, 15, 50, 85, 97)

    /** Le score z de chaque centile de [PERCENTILES] (loi normale), comme la 0.20. */
    private val Z_SCORES = listOf(-1.8808, -1.0364, 0.0, 1.0364, 1.8808)

    private val tables: Map<Pair<GrowthIndicator, GrowthReference>, List<LmsRow>> =
        GrowthIndicator.entries.flatMap { indicator -> GrowthReference.entries.map { indicator to it } }
            .associateWith { (indicator, reference) -> loadTable(indicator, reference) }

    /**
     * La référence des courbes d'un enfant : son sexe, ou, s'il est « non précisé », la référence choisie
     * une fois (H4.7). `null` : pas encore choisie, l'app la demande avant d'afficher les courbes.
     */
    fun referenceFor(sex: Sex?, chosen: GrowthReference?): GrowthReference? = when (sex) {
        Sex.FEMALE -> GrowthReference.FEMALE
        Sex.MALE -> GrowthReference.MALE
        Sex.UNSPECIFIED, null -> chosen
    }

    /**
     * Jusqu'où tracer les courbes d'un enfant né le [birthDate] (H4.6 : de la naissance à un peu après son âge) :
     * ses mois révolus à [today], plus un. Borné aux tables par [curve].
     */
    fun untilMonthFor(birthDate: LocalDate, today: LocalDate): Int =
        ChronoUnit.MONTHS.between(birthDate, today).coerceIn(0, 1_000).toInt() + 1

    /** Les points des courbes de [indicator] pour [reference], de la naissance à [untilMonth] mois (borné aux tables). */
    fun curve(indicator: GrowthIndicator, reference: GrowthReference, untilMonth: Int): List<WhoCurvePoint> =
        table(indicator, reference)
            .filter { it.ageMonths <= untilMonth }
            .map { row -> WhoCurvePoint(row.ageMonths, Z_SCORES.map { z -> (row.valueAt(z) * indicator.unitsPerTableUnit).roundToInt() }) }

    private fun table(indicator: GrowthIndicator, reference: GrowthReference): List<LmsRow> = tables.getValue(indicator to reference)

    private fun loadTable(indicator: GrowthIndicator, reference: GrowthReference): List<LmsRow> {
        val path = "/who/${indicator.file}-${reference.code}.csv"
        val text = checkNotNull(WhoCurves::class.java.getResource(path)) { "missing WHO table $path" }.readText()
        return text.lineSequence()
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("ageMonths") }
            .map { line ->
                val (age, l, m, s) = line.split(',')
                LmsRow(age.trim().toInt(), l.trim().toDouble(), m.trim().toDouble(), s.trim().toDouble())
            }
            .toList()
            .also { rows -> check(rows.isNotEmpty() && rows.zipWithNext().all { (a, b) -> b.ageMonths == a.ageMonths + 1 }) { "WHO table $path" } }
    }

    /** Une ligne des tables de l'OMS : les paramètres L (asymétrie), M (médiane), S (dispersion) à un âge. */
    private data class LmsRow(val ageMonths: Int, val l: Double, val m: Double, val s: Double) {
        /** La valeur au score [z] (formule LMS de l'OMS), dans l'unité de la table. */
        fun valueAt(z: Double): Double = if (abs(l) < 1e-9) m * exp(s * z) else m * (1 + l * s * z).pow(1 / l)
    }
}
