package fr.candelaresi.serelina.domain.sleep

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.floor

/**
 * L'heure locale de l'estimation de sommeil (B-112). La 0.20 calculait dans le fuseau du navigateur ; ici, dans
 * celui du foyer (api.md : « le serveur découpe les jours avec le fuseau du foyer »). Les instants sont des
 * millisecondes depuis 1970 en `Double`, comme les nombres de la 0.20 : une estimation tombe entre deux
 * millisecondes (« dernière fois + 97,5 min »), et la garder telle quelle laisse les réponses identiques.
 */
internal class SleepClock(private val zone: ZoneId) {
    private fun local(t: Double): ZonedDateTime = Instant.ofEpochMilli(floor(t).toLong()).atZone(zone)

    fun startOfDay(t: Double): Double = local(t).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli().toDouble()

    /** Ajoute des jours entiers en heure locale : un jour de changement d'heure reste un jour (23 ou 25 h). */
    fun addDays(t: Double, days: Int): Double {
        val shifted = local(t).plusDays(days.toLong()).toInstant().toEpochMilli().toDouble()
        return shifted + (t - floor(t))
    }

    /** L'heure locale en heures décimales (14 h 30 → 14,5). */
    fun hour(t: Double): Double = local(t).let { it.hour + it.minute / 60.0 }

    fun hourOfDay(t: Double): Int = local(t).hour

    fun date(t: Double): LocalDate = local(t).toLocalDate()

    companion object {
        /** Âge en semaines entières ; la date de naissance compte depuis minuit UTC, comme `new Date("AAAA-MM-JJ")`. */
        fun ageInWeeks(dateOfBirth: LocalDate?, at: Double): Int? {
            dateOfBirth ?: return null
            val weeks = (at - utcMidnight(dateOfBirth)) / (7 * DAY_MS)
            return if (weeks < 0) 0 else floor(weeks).toInt()
        }

        fun ageInMonths(dateOfBirth: LocalDate?, at: Double): Double? {
            dateOfBirth ?: return null
            val months = (at - utcMidnight(dateOfBirth)) / ((365.2425 / 12) * DAY_MS)
            return if (months < 0) 0.0 else months
        }

        private fun utcMidnight(date: LocalDate): Double = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli().toDouble()
    }
}

internal fun Instant.ms(): Double = toEpochMilli().toDouble()

internal fun Double.instant(): Instant = Instant.ofEpochMilli(Math.round(this))
