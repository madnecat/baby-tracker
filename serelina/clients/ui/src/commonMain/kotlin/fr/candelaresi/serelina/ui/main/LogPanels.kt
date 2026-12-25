package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.child.LocalChildSex
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Owner
import fr.candelaresi.serelina.ui.flow.NotSavedSheet
import fr.candelaresi.serelina.ui.freezer.BagFrozenSheet
import fr.candelaresi.serelina.ui.freezer.FreezeBagSheet
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.log.FeedEndSheet
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.bag_saved
import fr.candelaresi.serelina.ui.resources.feed_end
import fr.candelaresi.serelina.ui.resources.log_freeze
import fr.candelaresi.serelina.ui.resources.medications
import fr.candelaresi.serelina.ui.resources.not_saved
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/**
 * Les feuilles de « Noter » : leur titre, pour qui, et leur contenu. [session] : la personne pour qui l'on note, choisie en
 * tête de « Noter ».
 */
internal class LogPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions) {
    private val session get() = data.log
    private val person get() = session.person
    private val entry = EntryPanels(data, actions, ::showTimers)
    private val medication = MedicationPanels(navigator, data)

    @Composable
    fun title(panel: Panel): String = when (panel) {
        is Panel.Entry -> stringResource(panel.kind.label)
        is Panel.FeedEnd -> stringResource(Res.string.feed_end)
        is Panel.Medications -> stringResource(Res.string.medications)
        is Panel.Medication -> medication.title(panel)
        Panel.FreezeBag -> stringResource(Res.string.log_freeze)
        is Panel.BagFrozen -> stringResource(Res.string.bag_saved, panel.reference)
        is Panel.NotSaved -> stringResource(Res.string.not_saved)
        else -> stringResource(Res.string.action_log)
    }

    @Composable
    fun owner(panel: Panel): Owner? = when (panel) {
        // Le choix de la personne est en tête de la feuille. Seul dans le foyer, il n'y a rien à choisir.
        is Panel.Log -> if (data.people.all.size > 1) null else Owner.Person(shownPerson(person))
        Panel.FreezeBag, is Panel.BagFrozen -> Owner.Household
        is Panel.NotSaved -> owner(panel.form)
        else -> Owner.Person(shownPerson(person))
    }

    @Composable
    fun Content(panel: Panel, close: () -> Unit) = CompositionLocalProvider(LocalChildSex provides person.childSex) {
        when (panel) {
            is Panel.Log -> LogSheet(data.people.all, session, doors(close))
            is Panel.Entry -> entry.Content(panel.kind, close)
            is Panel.FeedEnd -> FeedEndSheet(panel.eventId, panel.leftSeconds.seconds, panel.rightSeconds.seconds, session.entries, close)
            is Panel.Medications -> medication.Listing()
            is Panel.Medication -> medication.Content(panel, close)
            Panel.FreezeBag -> FreezeBag()
            is Panel.BagFrozen -> BagFrozenSheet(
                panel.reference,
                panel.quantityMl,
                LocalDate.parse(panel.expiresOn),
                onAnother = { navigator.openPanel(Panel.FreezeBag) },
                close,
            )
            is Panel.NotSaved -> NotSavedSheet(title(panel.form), panel.unsure, onAgain = { navigator.openPanel(panel.form) }, close)
            else -> Unit
        }
    }

    private fun doors(close: () -> Unit) = LogDoors(
        onPerson = { navigator.openPanel(Panel.Log(it.id)) },
        onEntry = { navigator.openPanel(Panel.Entry(it, person.id)) },
        onMedications = { navigator.openPanel(Panel.Medications(person.id)) },
        onTimers = { showTimers(close) },
        onFreeze = if (data.hasTabs) ({ navigator.openPanel(Panel.FreezeBag) }) else null,
        onBirth = if (data.hasTabs) {
            {
                // « La naissance » porte sur la personne affichée.
                actions.onPerson(person)
                navigator.openPanel(Panel.Birth)
            }
        } else null,
        onAddChild = if (data.hasTabs) {
            {
                close()
                actions.noChild.onAddChild()
            }
        } else null,
    )

    /** Le minuteur qui tourne est sur Aujourd'hui de cette personne : y aller. */
    private fun showTimers(close: () -> Unit) {
        actions.onPerson(person)
        navigator.showToday()
        close()
    }

    @Composable
    private fun FreezeBag() {
        val quick = session.today.today?.quickEntry ?: return NothingYet(session.today.problem, session.onRetryToday)
        FreezeBagSheet(quick.freezerNextReference ?: 1, quick.freezerLastQuantityMl, session.bags) {
            navigator.openPanel(Panel.BagFrozen(it.reference, it.quantityMl, it.expiresOn))
        }
    }
}
