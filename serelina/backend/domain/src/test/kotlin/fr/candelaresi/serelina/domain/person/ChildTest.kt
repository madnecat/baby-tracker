package fr.candelaresi.serelina.domain.person

import fr.candelaresi.serelina.domain.PersonId
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les règles d'un enfant (B-106) : né ou à venir, prénom, dates plausibles, jour J, référence OMS. */
class ChildTest {
    private val today = LocalDate.parse("2026-12-20")
    private val id = PersonId.random()

    private fun ChildResult.child(): Child = (this as ChildResult.Valid).child
    private fun ChildResult.problem(): ChildProblem = (this as ChildResult.Invalid).problem

    private fun born(name: String? = "Léa", sex: Sex = Sex.FEMALE, birth: String = "2026-10-12") =
        Child.create(id, name, sex, LocalDate.parse(birth), null, null, today)

    private fun expected(name: String? = null, due: String = "2027-03-01") =
        Child.create(id, name, Sex.UNSPECIFIED, null, LocalDate.parse(due), null, today)

    @Test
    fun `un enfant est ne ou a venir, jamais les deux ni aucun`() {
        assertTrue(born().child().let { !it.isExpected })
        assertTrue(expected().child().isExpected)
        assertEquals(ChildProblem.DATE_REQUIRED, Child.create(id, "Léa", Sex.FEMALE, null, null, null, today).problem())
        assertEquals(
            ChildProblem.TWO_DATES,
            Child.create(id, "Léa", Sex.FEMALE, LocalDate.parse("2026-10-12"), LocalDate.parse("2026-10-20"), null, today).problem(),
        )
    }

    @Test
    fun `le prenom est obligatoire seulement pour un enfant ne`() {
        assertEquals(ChildProblem.NAME_REQUIRED, born(name = "   ").problem())
        assertNull(expected(name = "  ").child().displayName)
        assertEquals("Léa", born(name = "  Léa ").child().displayName)
        assertEquals(ChildProblem.NAME_TOO_LONG, born(name = "é".repeat(101)).problem())
        assertEquals("é".repeat(100), born(name = "é".repeat(100)).child().displayName)
    }

    @Test
    fun `les dates restent plausibles`() {
        assertEquals(ChildProblem.BIRTH_IN_FUTURE, born(birth = "2026-12-21").problem())
        assertEquals(today, born(birth = "2026-12-20").child().birthDate)
        assertEquals(ChildProblem.DUE_DATE_OUT_OF_RANGE, expected(due = "2026-11-07").problem())
        assertTrue(expected(due = "2026-11-08").child().isExpected)
        assertEquals(ChildProblem.DUE_DATE_OUT_OF_RANGE, expected(due = "2027-10-17").problem())
        assertTrue(expected(due = "2027-10-16").child().isExpected)
    }

    @Test
    fun `le jour J enregistre la naissance et garde la date prevue`() {
        val unborn = expected().child()
        assertEquals(ChildProblem.NAME_REQUIRED, unborn.born(LocalDate.parse("2026-12-19"), null, null, today).problem())
        val baby = unborn.born(LocalDate.parse("2026-12-19"), "Jules", Sex.MALE, today).child()
        assertEquals(Triple("Jules", Sex.MALE, LocalDate.parse("2026-12-19")), Triple(baby.displayName, baby.sex, baby.birthDate))
        assertEquals(LocalDate.parse("2027-03-01"), baby.dueDate)
        assertEquals(ChildProblem.ALREADY_BORN, baby.born(today, "Jules", null, today).problem())
        assertEquals(ChildProblem.BIRTH_IN_FUTURE, unborn.born(today.plusDays(1), "Jules", null, today).problem())
    }

    @Test
    fun `modifier un enfant`() {
        val lea = born().child()
        assertEquals("Lou", lea.edit(ChildChanges(displayName = "Lou"), today).child().displayName)
        assertEquals(ChildProblem.NAME_REQUIRED, lea.edit(ChildChanges(displayName = ""), today).problem())
        assertEquals(ChildProblem.DUE_DATE_AFTER_BIRTH, lea.edit(ChildChanges(dueDate = today), today).problem())
        assertEquals(ChildProblem.USE_BIRTH, expected().child().edit(ChildChanges(birthDate = today), today).problem())
        assertEquals(LocalDate.parse("2027-02-01"), expected().child().edit(ChildChanges(dueDate = LocalDate.parse("2027-02-01")), today).child().dueDate)
        assertNull(expected(name = "Lou").child().edit(ChildChanges(displayName = ""), today).child().displayName)
    }

    @Test
    fun `la reference OMS est gardee meme si le sexe change (demandee une seule fois)`() {
        val neutral = born(sex = Sex.UNSPECIFIED).child().edit(ChildChanges(growthReference = GrowthReference.MALE), today).child()
        assertEquals(GrowthReference.MALE, neutral.growthReference)
        val girl = neutral.edit(ChildChanges(sex = Sex.FEMALE), today).child()
        assertEquals(GrowthReference.MALE, girl.edit(ChildChanges(sex = Sex.UNSPECIFIED), today).child().growthReference)
    }

    @Test
    fun `un prenom avec un caractere de controle est refuse`() {
        assertEquals(ChildProblem.NAME_INVALID, born(name = "L\u0000a").problem())
        assertEquals(ChildProblem.NAME_INVALID, expected(name = "Léa\nNoé").problem())
    }

    @Test
    fun `une date prevue depassee n'empeche pas de renommer un enfant en retard`() {
        val late = expected(due = "2026-11-10").child()
        val muchLater = today.plusDays(30)
        assertEquals("Lou", late.edit(ChildChanges(displayName = "Lou"), muchLater).child().displayName)
        assertEquals(ChildProblem.DUE_DATE_OUT_OF_RANGE, late.edit(ChildChanges(dueDate = LocalDate.parse("2026-11-10")), muchLater).problem())
    }

    @Test
    fun `les contractions se masquent apres la derniere naissance attendue`() {
        assertTrue(contractionsEndAfterBirth(expectedChildrenLeft = 0))
        assertTrue(!contractionsEndAfterBirth(expectedChildrenLeft = 1))
    }

    @Test
    fun `les courbes OMS - le sexe, ou la reference choisie si le sexe n'est pas precise`() {
        assertEquals(GrowthReference.FEMALE, GrowthReference.of(Sex.FEMALE, GrowthReference.MALE))
        assertEquals(GrowthReference.MALE, GrowthReference.of(Sex.MALE, null))
        assertEquals(GrowthReference.MALE, GrowthReference.of(Sex.UNSPECIFIED, GrowthReference.MALE))
        assertNull(GrowthReference.of(Sex.UNSPECIFIED, null))
    }
}
