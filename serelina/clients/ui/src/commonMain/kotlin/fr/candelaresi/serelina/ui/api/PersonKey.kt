package fr.candelaresi.serelina.ui.api

/** Une fiche, dans un foyer : ce que demandent les appels qui portent sur une personne. */
internal data class PersonKey(val householdId: String, val personId: String)
