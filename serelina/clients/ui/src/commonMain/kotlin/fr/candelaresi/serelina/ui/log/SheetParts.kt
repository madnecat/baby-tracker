package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.resources.Res

/** Ferme la feuille quand la saisie [id] est enregistrée. Une autre, envoyée par une feuille déjà fermée, ne compte pas. */
@Composable
internal fun ClosesOnSaved(entries: EntryForm, id: String, close: () -> Unit) = OnDone(entries) { if (it.id == id) close() }
