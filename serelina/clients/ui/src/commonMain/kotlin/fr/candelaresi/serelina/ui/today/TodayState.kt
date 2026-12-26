package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.journal.JournalGroup

/**
 * Ce que montre Aujourd'hui. Ni [today] ni [problem] : le premier chargement. Les deux : la dernière réponse, qui n'a
 * pas pu être rafraîchie.
 *
 * [refused] : un bouton (« Arrêter », « Activer »…) n'a pas pu faire son travail.
 */
@Immutable
internal data class TodayState(
    val today: TodayResponse? = null,
    val problem: ApiProblem? = null,
    val refused: ApiProblem? = null,
) {
    /** La plage de nuit, pour un enfant né : l'écran passe en Nuit. Un parent n'a pas ce bloc : il garde son écran de jour, aux couleurs de nuit. */
    val night: Boolean get() = today?.night != null
}

/** Un bouton d'Aujourd'hui, pour savoir lequel attend sa réponse. */
internal sealed interface TodayButton {
    data class Timer(val eventId: String, val action: TimerAction) : TodayButton
    data class SwitchSide(val eventId: String, val side: Side) : TodayButton
    data class StartFeed(val side: Side) : TodayButton
    data object StartContraction : TodayButton
    data class Cancel(val eventId: String) : TodayButton
    data class Suggestion(val accept: Boolean) : TodayButton
}

/** Ce que les boutons d'Aujourd'hui changent dans le foyer. */
internal interface TodayActions {
    /** Le bouton touché, jusqu'à ce que l'écran soit à jour. Un seul à la fois : les autres attendent. */
    val busy: TodayButton? get() = null

    /** La tétée qu'on vient d'arrêter ici : « Tétée enregistrée » s'ouvre alors (H2.6). */
    val endedFeed: EventResponse? get() = null

    /** « Tétée enregistrée » s'est ouverte. */
    fun endedFeedShown() = Unit

    fun timer(event: EventResponse, action: TimerAction)

    /** Passe la tétée à [side]. Se raviser avant la réponse compte : le dernier côté touché l'emporte. */
    fun switchSide(event: EventResponse, side: Side)

    /** La nuit, « Gauche » ou « Droite » démarre le minuteur en un appui. */
    fun startFeed(side: Side)

    /** Le grand bouton des contractions : un appui au début. La fin est un [timer] qu'on arrête. */
    fun startContraction()

    /** Un minuteur démarré par erreur : rien n'en reste. */
    fun cancel(event: EventResponse)

    /** La suggestion « Nuit et siestes ». Refusée ou acceptée, elle ne revient pas. */
    fun answerSuggestion(accept: Boolean)
    fun retry()
}

internal fun TodayActions.isBusy(event: EventResponse, action: TimerAction) = busy == TodayButton.Timer(event.id, action)

/**
 * Où mènent les cartes. `null` : nulle part (un aidant n'a ni Journal ni Tendances ni Foyer), et la carte ne réagit
 * alors pas à l'appui.
 */
@Immutable
internal class TodayDoors(
    val onLog: () -> Unit,
    val onBottle: () -> Unit,
    val onMedications: () -> Unit,
    val onBirth: (() -> Unit)? = null,
    /** Le Journal d'aujourd'hui, entier ou filtré. */
    val onJournal: ((JournalGroup?) -> Unit)? = null,
    /** La courbe des températures. */
    val onCurve: (() -> Unit)? = null,
    val onFreezer: (() -> Unit)? = null,
    /** La vue contractions. */
    val onContractions: (() -> Unit)? = null,
    val onEditCards: (() -> Unit)? = null,
)
