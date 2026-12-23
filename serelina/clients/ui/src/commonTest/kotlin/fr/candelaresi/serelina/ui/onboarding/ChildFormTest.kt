package fr.candelaresi.serelina.ui.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.datetime.LocalDate

private val today = LocalDate(2026, 9, 2)

class ChildFormTest {
    @Test
    fun aucune_date_au_depart_donc_rien_a_creer() = assertNull(ChildForm().draft("Léa"))

    @Test
    fun un_enfant_ne_doit_avoir_un_prenom() {
        val form = ChildForm().choose(BirthChoice.Yesterday, today)
        assertNull(form.draft("   "))
        assertEquals(ChildDraft("Léa", ChildSex.Unspecified, birthDate = LocalDate(2026, 9, 1)), form.draft(" Léa "))
    }

    @Test
    fun un_enfant_a_venir_se_passe_de_prenom() {
        val form = ChildForm().choose(BirthChoice.Expected, today)
        assertEquals(ChildDraft("", ChildSex.Unspecified, dueDate = LocalDate(2026, 11, 1)), form.draft(""))
    }

    @Test
    fun la_date_choisie_sur_la_roue_reste_quand_on_retouche_la_pastille() {
        val picked = LocalDate(2025, 1, 15)
        val form = ChildForm().choose(BirthChoice.Other, today).pick(picked)
        assertEquals(picked, form.choose(BirthChoice.Other, today).draft("Léa")?.birthDate)
        assertEquals(today, form.choose(BirthChoice.Today, today).draft("Léa")?.birthDate)
    }

    @Test
    fun la_roue_d_une_naissance_remonte_cinq_ans_et_s_arrete_aujourd_hui() =
        assertEquals(LocalDate(2021, 9, 2)..today, ChildForm.wheelRange(BirthChoice.Other, today))

    @Test
    fun la_roue_d_une_date_prevue_va_de_6_semaines_avant_a_300_jours_apres() = assertEquals(
        LocalDate(2026, 7, 22)..LocalDate(2027, 6, 29),
        ChildForm.wheelRange(BirthChoice.Expected, today),
    )
}
