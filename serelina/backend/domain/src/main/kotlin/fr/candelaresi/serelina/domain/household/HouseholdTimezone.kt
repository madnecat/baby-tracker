package fr.candelaresi.serelina.domain.household

import java.time.ZoneId

/**
 * Le fuseau horaire d'un foyer, toujours valide : on ne peut en obtenir un que par [parse] (DDD léger).
 * Un fuseau IANA de région (`Europe/Paris`) : ni un décalage fixe (`+02:00`, `Etc/GMT+2`), ni une
 * abréviation (`CEST`), ni un ancien nom (`SystemV/…`). Un fuseau de région suit les heures d'été.
 */
@JvmInline
value class HouseholdTimezone private constructor(val value: String) {
    override fun toString(): String = value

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
