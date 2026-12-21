package fr.candelaresi.serelina.domain.household

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Le fuseau horaire d'un foyer, toujours valide : on ne peut en obtenir un que par [parse] (DDD léger).
 * Un fuseau IANA de région (`Europe/Paris`) : ni un décalage fixe (`+02:00`, `Etc/GMT+2`), ni une
 * abréviation (`CEST`), ni un ancien nom (`SystemV/…`). Un fuseau de région suit les heures d'été.
 */
@JvmInline
value class HouseholdTimezone private constructor(val value: String) {
    override fun toString(): String = value

    /**
     * Le jour en cours dans ce fuseau : les jours se coupent dans le fuseau du foyer (une naissance
     * « aujourd'hui » à Montréal n'est pas « demain » à Paris). [now] vient de l'horloge de l'app.
     */
    fun today(now: Instant): LocalDate = LocalDate.ofInstant(now, ZoneId.of(value))

    /** Le jour de [at] dans ce fuseau. */
    fun dateOf(at: Instant): LocalDate = LocalDate.ofInstant(at, ZoneId.of(value))

    /** Minuit du lendemain de [now], dans ce fuseau (une prise quotidienne redevient possible). */
    fun startOfNextDay(now: Instant): Instant = startOfDayAfter(today(now))

    /** Minuit du lendemain du jour [date], dans ce fuseau (une poche périme à la fin de sa date limite, B-110). */
    fun startOfDayAfter(date: LocalDate): Instant = date.plusDays(1).atStartOfDay(ZoneId.of(value)).toInstant()

    companion object {
        /** Le fuseau, ou `null` si ce texte n'est pas une région IANA. */
        fun parse(raw: String): HouseholdTimezone? {
            val region = '/' in raw && !raw.startsWith("Etc/") && !raw.startsWith("SystemV/")
            return if (region && raw in ZoneId.getAvailableZoneIds()) HouseholdTimezone(raw) else null
        }

        /** Un fuseau déjà en base, donc déjà vérifié. */
        fun trusted(stored: String): HouseholdTimezone = HouseholdTimezone(stored)
    }
}
