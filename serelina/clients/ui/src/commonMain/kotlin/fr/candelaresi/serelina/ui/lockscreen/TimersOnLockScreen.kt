package fr.candelaresi.serelina.ui.lockscreen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.today.TodayModel
import kotlin.time.Instant

/** À chaque lecture d'Aujourd'hui, l'écran verrouillé suit. Changer de personne ne ferme pas les cartes de la précédente. */
@Composable
internal fun TimersOnLockScreen(sync: LockScreenSync, model: TodayModel, people: People, person: MePerson, householdId: String, language: AppLanguage) {
    val known = people.all.map { it.id }
    LaunchedEffect(sync, known) { sync.keepOnly(known) }
    val today by model.today.collectAsStateWithLifecycle()
    val owner = LockScreenOwner(people.accountId, householdId, person.id, nameOf(person))
    // Au retour aussi : l'autorisation vient peut-être d'être donnée, ou iOS a arrêté une carte trop vieille.
    var returns by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        returns++
        onPauseOrDispose {}
    }
    // La langue aussi : la carte porte ses textes.
    LaunchedEffect(sync, today.value, owner, language, returns) {
        val answer = today.value?.takeIf { it.personId == owner.personId } ?: return@LaunchedEffect
        sync.show(owner.personId, Instant.parse(answer.serverNow), LockScreenCards(owner, model.exactClock.offset).of(answer))
    }
}
