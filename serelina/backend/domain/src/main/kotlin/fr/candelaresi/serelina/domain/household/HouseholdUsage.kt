package fr.candelaresi.serelina.domain.household

/**
 * Ce que contient un foyer, compté pour une seule question : peut-on le supprimer sans rien perdre ?
 *
 * Un compte n'a qu'un foyer en v1.0 (api.md, `POST /invitations/accept`). Celui qui accepte une invitation
 * quitte son foyer actuel s'il est **vide** : créé à l'inscription, avec seulement sa fiche adulte, sans
 * enfant, sans autre membre, sans saisie, médicament, mesure ni poche. Sinon : `ALREADY_IN_HOUSEHOLD`.
 */
data class HouseholdUsage(
    val otherMembers: Int,
    /** Les personnes autres que la fiche adulte du compte (enfants, fiches d'anciens membres). */
    val otherPersons: Int,
    /** Saisies, médicaments, mesures de croissance et poches du congélateur, toutes personnes confondues. */
    val records: Int,
    // Les invitations en attente ne comptent pas (décision de Thomas du 2026-12-20) : l'écran « Inviter »
    // en crée une dès qu'il s'ouvre, et deux parents inscrits chacun de leur côté ne pourraient plus se
    // rejoindre. Elles disparaissent avec le foyer supprimé (`ON DELETE CASCADE`), leur lien ne marche plus.
) {
    val isEmpty: Boolean get() = otherMembers == 0 && otherPersons == 0 && records == 0
}
