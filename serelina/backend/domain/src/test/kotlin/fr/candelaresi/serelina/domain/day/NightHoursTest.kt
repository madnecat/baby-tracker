package fr.candelaresi.serelina.domain.day

import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** La plage de nuit réglée par le foyer (H6.4, B-113). */
class NightHoursTest {
    private val usual = NightHours(LocalTime.of(19, 0), LocalTime.of(7, 0))

    @Test
    fun `une heure se lit au format HH MM, au pas de 30 minutes`() {
        assertEquals(LocalTime.of(19, 30), NightHours.parse("19:30"))
        assertEquals(LocalTime.MIDNIGHT, NightHours.parse("00:00"))
        for (bad in listOf("19:15", "24:00", "7:00", "19:00:00", "", "soir")) assertNull(NightHours.parse(bad), bad)
    }

    @Test
    fun `une seule heure peut changer, et le debut differe de la fin`() {
        assertEquals(NightHours(LocalTime.of(20, 0), LocalTime.of(7, 0)), usual.with(LocalTime.of(20, 0), null))
        assertTrue(usual.with(LocalTime.of(8, 0), LocalTime.of(16, 0)).isValid, "plage de jour")
        assertFalse(usual.with(LocalTime.of(7, 0), null).isValid)
    }
}
