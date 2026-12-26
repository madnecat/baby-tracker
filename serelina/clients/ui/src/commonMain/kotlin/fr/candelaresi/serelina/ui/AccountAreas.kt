package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.account.PasswordChangedScreen
import fr.candelaresi.serelina.ui.main.ConnectedMain
import fr.candelaresi.serelina.ui.onboarding.ChildScreen
import fr.candelaresi.serelina.ui.onboarding.FeaturesModel
import fr.candelaresi.serelina.ui.onboarding.FeaturesScreen
import fr.candelaresi.serelina.ui.onboarding.InviteModel
import fr.candelaresi.serelina.ui.onboarding.InviteScreen
import fr.candelaresi.serelina.ui.onboarding.NowWhatScreen
import fr.candelaresi.serelina.ui.time.householdToday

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
        Area.Main -> scope.navigator?.let { ConnectedMain(scope, it, me, household) }
    }
}
