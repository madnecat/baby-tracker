package fr.candelaresi.serelina.legacy

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

/** Ce que Thomas colle pour chaque foyer (migration-0.20.md, « Comment chaque parent obtient son e-mail »). */
class ParentMappingTest {
    @Test
    fun `une ligne par parent, avec les deux lignes facultatives`() {
        val mapping = ParentMapping.parse("alice alice@example.test\r\n\nle papa\tbob@example.test\ncarol -\nmaman=alice\nfuseau=Europe/Paris\n")
        assertEquals(listOf("alice", "le papa", "carol"), mapping.emails.keys.toList())
        assertEquals("bob@example.test", mapping.emails["le papa"]?.value)
        assertNull(mapping.emails["carol"])
        assertEquals("alice", mapping.mom)
        assertEquals("Europe/Paris", mapping.timezone.value)
        assertEquals("Europe/London", ParentMapping.parse("alice alice@example.test").timezone.value)
    }

    @Test
    fun `une erreur cite la ligne, jamais son contenu`() {
        listOf(
            "alice alice@example.test\nbob bob.example.test" to "ligne 2",
            "alice alice@example.test\nbob" to "ligne 2",
            "alice alice@example.test\nbob ALICE@example.test" to "ligne 2",
            "alice alice@example.test\n\nalice autre@example.test" to "ligne 3",
            "fuseau=Europe/Alice" to "ligne 1",
            "" to "aucun parent",
        ).forEach { (text, expected) ->
            val message = assertFailsWith<InvalidMapping> { ParentMapping.parse(text) }.message.orEmpty()
            assertEquals(expected, message.take(expected.length))
            assertFalse(message.contains("alice", ignoreCase = true) || message.contains("bob"))
        }
    }
}
