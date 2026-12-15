package fr.candelaresi.serelina.domain.household

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Le fuseau d'un foyer : une région IANA seulement. */
class HouseholdTimezoneTest {
    @Test
    fun `une region IANA est acceptee`() {
        assertEquals("Europe/Paris", HouseholdTimezone.parse("Europe/Paris")?.value)
        assertEquals("America/Argentina/Buenos_Aires", HouseholdTimezone.parse("America/Argentina/Buenos_Aires")?.value)
    }

    @Test
    fun `un decalage fixe, une abreviation ou un ancien nom sont refuses`() {
        listOf("+02:00", "UTC", "CEST", "Etc/GMT+2", "Etc/UTC", "SystemV/EST5", "Europe/Atlantis", "").forEach {
            assertNull(HouseholdTimezone.parse(it), it)
        }
    }
}
