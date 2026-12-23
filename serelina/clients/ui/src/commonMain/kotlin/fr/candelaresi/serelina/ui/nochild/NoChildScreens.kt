package fr.candelaresi.serelina.ui.nochild

import androidx.compose.runtime.Composable
import kotlinx.datetime.LocalDate

/** Ce que proposent les onglets d'un foyer sans enfant. */
internal class NoChildActions(val onAddChild: () -> Unit, val onJoin: () -> Unit, val onInvite: () -> Unit)

@Composable
internal fun NoChildToday(date: LocalDate, actions: NoChildActions): Unit = TODO()

@Composable
internal fun NoChildJournal(actions: NoChildActions): Unit = TODO()

@Composable
internal fun NoChildTrends(actions: NoChildActions): Unit = TODO()
