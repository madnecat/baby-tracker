package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.main.MainActions
import fr.candelaresi.serelina.ui.main.MainData
import fr.candelaresi.serelina.ui.main.MainScreen
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.main.nightTrialChoice
import fr.candelaresi.serelina.ui.main.followsContractions
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.settings.TestChoice
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.theme.mode
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.time.timeZones
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import kotlin.time.Clock
import kotlin.time.Instant

/** Ce compte : Thomas, dans un foyer d'exemple. */
private const val ME = "thomas"
private const val CAREGIVER = "Nounou"

private val ChildFeatures = listOf("breastfeeding", "bottle", "diapers", "sleep", "outings", "tummy_time", "medication_temperature", "growth")

private val Lea = MePerson("lea", "child", "Léa", "female", birthDate = "2025-09-14", features = ChildFeatures)
private val Tom = MePerson("tom", "child", "Tom", "male", birthDate = "2023-03-02", features = ChildFeatures + "night_and_naps")
private val Charlie = MePerson("charlie", "child", "Charlie", "unspecified", birthDate = "2025-10-20", features = ChildFeatures)
private val Expected = MePerson("expected", "child", dueDate = "2026-01-14", features = emptyList())
private val Thomas = MePerson(ME, "adult", "Thomas", accountId = ME, features = listOf("medication_temperature"))
private val Mom = MePerson("mom", "adult", "Maman", accountId = "mom", features = listOf("medication_temperature", "contractions"))

/** Qui a noté, par compte. */
private val Authors = mapOf(ME to "Thomas", "mom" to "Maman")

/**
 * Les onglets avec des données d'exemple, depuis la page de démonstration : chaque cas des planches se choisit dans les
 * Réglages. Rien ne part au serveur, mais les minuteurs répondent.
 */
@Composable
internal fun SampleMain(
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    onNight: (Boolean) -> Unit = {},
    language: LanguageChoice = LanguageChoice(AppLanguage.of(currentLanguage())) {},
    onQuit: () -> Unit,
) {
    val navigator = rememberNavigator()
    var case by remember { mutableStateOf(SampleCase()) }
    var momentIndex by rememberSaveable { mutableIntStateOf(0) }
    var personId by rememberSaveable { mutableStateOf(Lea.id) }
    val moment = SampleMoment.entries[momentIndex]
    val clock = remember(moment) { clockAt(moment) }
    val persons = remember { SamplePersons(listOf(Lea, Tom, Charlie, Expected, Thomas, Mom)) }
    val (children, parents) = persons.all.partition { it.isChild }
    val people = People(children, if (case.caregiver) emptyList() else parents, ME, CAREGIVER.takeIf { case.caregiver })
    val person = people.shown(personId)
    val noted = people.all.find { it.id == navigator.notedPersonId } ?: person
    val contractions = remember(clock) { SampleContractions(clock) }
    // Pas de `remember` : le grand bouton des contractions change aussi la réponse.
    val today = sampleToday(person, case.copy(moment = moment), remember(case, person, clock) { clock.now() }, contractions)
    val notedToday = remember(case, noted, person, clock) {
        if (noted == person) today else sampleToday(noted, case.copy(moment = moment, timers = emptyList()), clock.now(), contractions)
    }
    val household = remember(clock) { SampleHousehold(persons, ME, clock) }
    val freezer = remember(clock, case.emptyFreezer) { SampleFreezer(clock, case.emptyFreezer) }
    val log = rememberSampleLog(noted, TodayState(notedToday), clock, freezer, contractions::start) { case = case.copy(timers = case.timers + it) }

    val journal = remember(person.id, clock) { SampleJournal(person, clock, Authors, contractions.takeIf { person.followsContractions }) }
    val trends = remember(person.id, clock) { SampleTrends(person, clock) }
    val growth = remember(noted.id, trends) { if (noted.id == person.id) trends.session.growth else SampleGrowth(noted, clock).session }
    val currentCase by rememberUpdatedState(case)
    val timers = remember(person.id, clock) { SampleTimers({ currentCase.timers }, { case = currentCase.copy(timers = it) }, person.id, clock, contractions) }

    // La page des composants montre aussi la nuit comme un thème : ici, c'est un essai à part.
    var nightTrial by rememberSaveable { mutableStateOf(mode == ThemeMode.Night) }
    val settings = remember(household) {
        SampleSettings(language, household, if (mode == ThemeMode.Dark) ThemeChoice.Dark else ThemeChoice.Light, clock::today, onQuit)
    }
    val shownMode = settings.preferences.theme.mode()
    LaunchedEffect(shownMode) { onMode(shownMode) }

    fun setTimers(count: Int) {
        case = case.copy(timers = sampleTimers(person.id, clock.now()).take(count))
    }
    val tests = listOf(
        nightTrialChoice(nightTrial) { nightTrial = it },
        TestChoice("Rôle", listOf("Parent", "Aidant"), if (case.caregiver) 1 else 0, resetsTabs = true) { case = case.copy(caregiver = it == 1) },
        TestChoice("Moment", SampleMoment.entries.map { it.label }, momentIndex) {
            momentIndex = it
            case = case.copy(timers = emptyList())
        },
        TestChoice("Minuteurs en cours", listOf("Aucun", "Un", "Deux"), case.timers.size, onSelect = ::setTimers),
        TestChoice("Congélateur", listOf("7 poches", "Vide"), if (case.emptyFreezer) 1 else 0) { case = case.copy(emptyFreezer = it == 1) },
        TestChoice("Température récente", listOf("Non", "Oui"), if (case.fever) 1 else 0) { case = case.copy(fever = it == 1) },
    )
    MainScreen(
        MainData(
            people,
            person,
            TodayState(today),
            log,
            journal.session,
            contractions,
            trends.session,
            growth,
            household.session,
            freezer.session,
            settings.session(people.caregiver, tests),
            clock,
            settings.preferences.units,
            case.cards,
            nightAtHome = moment == SampleMoment.Night,
            nightTrial = nightTrial,
        ),
        MainActions(
            timers,
            onPerson = { personId = it.id },
            onCards = { case = case.copy(cards = it) },
            onRetryCards = {},
            onBirth = { _, _ -> },
            NoChildActions(canManage = !case.caregiver, onAddChild = {}, onJoin = {}, onInvite = {}),
            SampleDevice,
        ),
        shownMode,
        onNight,
        navigator,
    )
}

private fun clockAt(moment: SampleMoment): HouseholdClock {
    val zone = timeZones.get("Europe/Paris")
    return HouseholdClock(zone, Instant.parse(moment.time) - Clock.System.now())
}
