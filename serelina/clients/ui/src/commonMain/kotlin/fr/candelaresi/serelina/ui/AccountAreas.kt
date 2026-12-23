package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.account.PasswordChangedScreen
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.onboarding.ChildScreen
import fr.candelaresi.serelina.ui.onboarding.FeaturesModel
import fr.candelaresi.serelina.ui.onboarding.FeaturesScreen
import fr.candelaresi.serelina.ui.onboarding.InviteModel
import fr.candelaresi.serelina.ui.onboarding.InviteScreen
import fr.candelaresi.serelina.ui.onboarding.NowWhatScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalHousehold
import fr.candelaresi.serelina.ui.provisional.ProvisionalMain
import fr.candelaresi.serelina.ui.time.householdToday
import kotlinx.coroutines.launch

/** Une fois connecté : les premiers pas, puis les onglets. */
@Composable
internal fun AccountAreas(area: Area.NeedsAccount, scope: AreaScope, me: MeResponse) {
    val app = scope.app
    val stack = scope.stack
    val back = { stack.back(area) }
    val household = me.household ?: return
    when (area) {
        Area.PasswordChanged -> PasswordChangedScreen(onContinue = { stack.restart(Area.Main) })
        Area.NowWhat -> NowWhatScreen(
            onAddChild = { stack.open(Area.Child(firstSteps = true)) },
            onJoin = { stack.open(Area.Join) },
            onLater = { stack.restart(Area.Main) },
        )
        is Area.Child -> ChildScreen(
            householdToday(household.timezone),
            known = household.persons.map { it.id },
            area.firstSteps,
            back,
            onSkip = { stack.open(Area.Invite(firstSteps = true)) },
            onContinue = { stack.open(Area.Features(it, area.firstSteps)) },
        )
        is Area.Features -> FeaturesScreen(
            viewModel { FeaturesModel(app.session, app.api, household, area.child) },
            area.firstSteps,
            back,
            // L'enfant est créé : on ne revient pas à son formulaire.
            onDone = { if (area.firstSteps) stack.restart(Area.Main, Area.Invite(firstSteps = true)) else stack.returnTo(Area.Main) },
        )
        is Area.Invite -> InviteScreen(
            viewModel { InviteModel(app.api, household.id) },
            scope.platform.device,
            me.displayName,
            area.firstSteps,
            back,
            onFinish = { stack.returnTo(Area.Main) },
        )
        Area.Main -> ConnectedMain(scope, me, household)
    }
}

/** Les onglets, encore provisoires : ils viennent avec C-205 à C-211. Un foyer sans enfant a déjà ses vrais écrans. */
@Composable
private fun ConnectedMain(scope: AreaScope, me: MeResponse, household: MeHousehold) {
    val coroutines = rememberCoroutineScope()
    ProvisionalMain(
        scope.mode,
        scope.onMode,
        ProvisionalHousehold.of(me, household),
        NoChildActions(
            canManage = household.role == "parent",
            onAddChild = { scope.stack.open(Area.Child(firstSteps = false)) },
            onJoin = { scope.stack.open(Area.Join) },
            onInvite = { scope.stack.open(Area.Invite(firstSteps = false)) },
        ),
        onQuit = { coroutines.launch { scope.app.session.logout() } },
    )
}
