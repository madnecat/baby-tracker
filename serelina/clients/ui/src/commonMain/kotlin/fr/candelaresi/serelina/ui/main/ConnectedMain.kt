package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.Area
import fr.candelaresi.serelina.ui.AreaScope
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.lockscreen.TimersOnLockScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.opening.collectWithFade
import fr.candelaresi.serelina.ui.opening.rememberAnswerFade
import fr.candelaresi.serelina.ui.time.timeZones
import fr.candelaresi.serelina.ui.today.BirthModel
import fr.candelaresi.serelina.ui.today.BirthSending
import fr.candelaresi.serelina.ui.today.TodayModel
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.welcome.AnnouncementBanner
import fr.candelaresi.serelina.ui.welcome.AnnouncementModel

/** Les onglets du compte connecté : les modèles, et ce qu'ils donnent à [MainScreen]. */
@Composable
internal fun ConnectedMain(scope: AreaScope, me: MeResponse, household: MeHousehold) {
    val app = scope.app
    val navigator = rememberNavigator()
    // Changer de compte ou de foyer repart de zéro.
    val account = "${me.id}/${household.id}"
    val people = remember(me, household) { People.of(me, household) }
    val display = viewModel(key = "display/$account") { DisplayModel(app.api, scope.platform.settings, me.id, household.id) }
    val person = people.shown(display.personId)
    val key = PersonKey(household.id, person.id)
    RestartOnNewHousehold(navigator, household.id)
    val today = todayModel(app, account, key, household.timezone)
    val noted = people.all.find { it.id == navigator.notedPersonId } ?: person
    // Retirée du foyer pendant qu'on notait pour elle : ne surtout pas noter pour une autre.
    val gone = navigator.notedPersonId.let { it != null && it != noted.id }
    LaunchedEffect(gone) { if (gone) navigator.closePanel() }
    val unseen = viewModel(key = "unseen/$account") { UnseenModel() }
    val birth = viewModel(key = "birth/$account/${person.id}") { BirthModel(app.api, app.session, key) }
    val announcement = viewModel(key = "announcement/${scope.language.current.code}") {
        AnnouncementModel(app.api, scope.platform.settings, scope.language.current)
    }
    var nightTrial by rememberSaveable { mutableStateOf(false) }
    if (household.role == "parent") viewModel(key = "night/$account") { NightRangeModel(app.api, app.live, app.night, household.id) }
    val replaced = app.household.wasReplaced(me.id, household)
    LaunchedEffect(account, replaced) { if (!replaced) app.household.seen(me.id, household.id) }
    val opening = scope.opening
    val fade = rememberAnswerFade()
    val answer = fade.collectWithFade(today.today, covered = { opening.covered })
    val family = connectedHousehold(app, account, me, household) { unseen.panel = it }
    val settings = connectedSettings(
        app,
        account,
        me,
        household,
        today,
        tests = if (scope.platform.testBuild) listOf(nightTrialChoice(nightTrial) { nightTrial = it }) else emptyList(),
    ) { unseen.panel = it }

    RefreshWhileVisible(today)
    TimersOnLockScreen(app.lockScreen, today, people, person, household.id, scope.language.current)
    OpeningWhileLoading(opening, today)
    OpeningOnReturn(opening, today, fade, app.night, scope.mode, writing = { navigator.writing })
    val contractions = connectedContractions(app, account, household, person, today)
    Box(fade.modifier) {
        MainScreen(
            MainData(
                people = people,
                person = person,
                // Pendant une nouvelle tentative, l'échec d'avant ne compte plus : « Mise à jour… » le remplace.
                today = TodayState(answer.value, answer.problem.takeUnless { opening.updating }, today.refused),
                log = connectedLog(app, account, household, noted) { unseen.panel = it },
                journal = connectedJournal(app, account, household, person, contractions),
                contractions = contractions,
                trends = connectedTrends(app, account, household, person, today, Side.of(answer.value?.quickEntry?.suggestedSide)) { unseen.panel = it },
                growth = connectedGrowth(app, account, household, noted) { unseen.panel = it },
                household = family,
                freezer = connectedFreezer(app, account, household, onChanged = today::retry) { unseen.panel = it },
                settings = settings,
                clock = today.clock,
                units = app.preferences.units,
                cards = display.cards,
                cardsProblem = display.problem,
                birth = BirthSending(birth.sending, birth.problem),
                unseen = unseen.panel,
                nightAtHome = app.night.isNight(today.clock),
                nightTrial = nightTrial,
            ),
            MainActions(
                today = today,
                onPerson = display::show,
                onCards = { display.change(it, onSaved = today::retry) },
                onRetryCards = display::load,
                onBirth = birth::save,
                noChild = NoChildActions(
                    canManage = household.role == "parent",
                    onAddChild = { scope.stack.open(Area.Child(firstSteps = false)) },
                    onJoin = { scope.stack.open(Area.Join) },
                    onInvite = { scope.stack.open(Area.Invite(firstSteps = false)) },
                    onLostSeen = { app.household.seen(me.id, household.id) }.takeIf { replaced },
                ),
                device = scope.platform.device,
                onUnseenShown = { unseen.panel = null },
            ),
            scope.mode,
            scope.onNight,
            navigator,
            opening,
        ) { AnnouncementBanner(announcement.announcement, announcement::close) }
    }
}

/** Un seul modèle par personne, qu'on l'affiche ou qu'on note pour elle. */
@Composable
internal fun todayModel(app: AppModel, account: String, key: PersonKey, timeZone: String): TodayModel =
    viewModel(key = "today/$account/${key.personId}/$timeZone") { TodayModel(app.api, app.live, key, timeZones.get(timeZone)) }

/** Retiré du foyer, ou parti de lui-même : les écrans ouverts parlaient de l'ancien. */
@Composable
private fun RestartOnNewHousehold(navigator: Navigator, householdId: String) {
    var shown by rememberSaveable { mutableStateOf(householdId) }
    LaunchedEffect(householdId) {
        if (shown != householdId) navigator.restart()
        shown = householdId
    }
}

@Composable
private fun RefreshWhileVisible(today: TodayModel) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, today) { lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { today.refreshWhileVisible() } }
}
