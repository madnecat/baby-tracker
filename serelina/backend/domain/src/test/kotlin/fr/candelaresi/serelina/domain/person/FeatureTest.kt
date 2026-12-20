package fr.candelaresi.serelina.domain.person

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Les fonctions à la carte (B-106) : lesquelles pour un enfant, lesquelles pour un parent. */
class FeatureTest {
    @Test
    fun `un parent n'a que medicaments et temperature, et grossesse et contractions`() {
        assertEquals(listOf(Feature.MEDICATION_TEMPERATURE, Feature.CONTRACTIONS), Feature.entries.filter { it.appliesTo(PersonKind.ADULT) })
        assertEquals(Feature.entries - Feature.CONTRACTIONS, Feature.entries.filter { it.appliesTo(PersonKind.CHILD) })
    }

    @Test
    fun `les essentiels sont des fonctions d'enfant`() {
        assertEquals(listOf("breastfeeding", "bottle", "diapers", "sleep", "medication_temperature"), Feature.ESSENTIALS.map { it.code })
        Feature.ESSENTIALS.forEach { assertEquals(true, it.appliesTo(PersonKind.CHILD)) }
    }

    @Test
    fun `un parent nait avec medicaments et temperature, pas les contractions`() {
        assertEquals(listOf(Feature.MEDICATION_TEMPERATURE), Feature.ADULT_DEFAULTS)
        Feature.ADULT_DEFAULTS.forEach { assertEquals(true, it.appliesTo(PersonKind.ADULT)) }
    }

    @Test
    fun `les codes sont ceux de la base`() {
        assertEquals(Feature.NIGHT_AND_NAPS, Feature.parse("night_and_naps"))
        assertNull(Feature.parse("pumping_freezer"))
    }
}
