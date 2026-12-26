package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.freezer.stock.BagChangesModel
import fr.candelaresi.serelina.ui.freezer.stock.BagDiscardModel
import fr.candelaresi.serelina.ui.freezer.stock.FreezerModel
import fr.candelaresi.serelina.ui.freezer.stock.FreezerSession
import fr.candelaresi.serelina.ui.freezer.stock.ThawUndoModel
import fr.candelaresi.serelina.ui.freezer.stock.ThawingModel
import fr.candelaresi.serelina.ui.household.ChildRemovalModel
import fr.candelaresi.serelina.ui.household.FeatureSwitchesModel
import fr.candelaresi.serelina.ui.household.HouseholdModel
import fr.candelaresi.serelina.ui.household.HouseholdSession
import fr.candelaresi.serelina.ui.household.InvitationCancelModel
import fr.candelaresi.serelina.ui.household.MemberRemovalModel
import fr.candelaresi.serelina.ui.household.ProfileModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.onboarding.InviteModel

/** Les modèles du Foyer. Un changement relit le compte, d'où viennent les prénoms, les âges et les fonctions de tout l'app. */
@Composable
internal fun connectedHousehold(app: AppModel, account: String, me: MeResponse, household: MeHousehold, onUnseen: (Panel) -> Unit): HouseholdSession {
    val members = householdModel(app, account, household)
    return HouseholdSession(
        members,
        invitations = viewModel(key = "household-invitations/$account") { InvitationCancelModel(app.api, household.id, members::refresh) },
        profile = viewModel(key = "household-profile/$account") {
            ProfileModel(app.api, household.id, { app.session.refresh() }, { id, sent -> if (sent.displayName == null) Panel.ChildDate(id) else Panel.ChildName(id) }, onUnseen)
        },
        sex = viewModel(key = "household-sex/$account") { ProfileModel(app.api, household.id, { app.session.refresh() }) },
        childRemoval = viewModel(key = "household-child-removal/$account") { ChildRemovalModel(app.api, household.id, { app.session.refresh() }, onUnseen) },
        memberRemoval = viewModel(key = "household-member-removal/$account") {
            MemberRemovalModel(
                app.api,
                household.id,
                me.id,
                onQuit = {
                    app.household.left(me.id)
                    app.session.refresh()
                },
                onSaved = {
                    members.refresh()
                    app.session.refresh()
                },
                onUnseen,
            )
        },
        features = viewModel(key = "household-features/$account") { FeatureSwitchesModel(app.api, household.id, app.session::refresh) },
        // Sans clé du foyer : gardé par l'écran qui l'affiche, et refait à chaque visite.
        inviting = { viewModel { InviteModel(app.api, household.id) } },
    )
}

/** Les membres et la plage de nuit : le même modèle pour le Foyer et pour les Réglages. */
@Composable
internal fun householdModel(app: AppModel, account: String, household: MeHousehold): HouseholdModel =
    viewModel(key = "household/$account") { HouseholdModel(app.api, app.live, household.id) }

/** Les modèles du congélateur. [onChanged] : Aujourd'hui en montre les poches qui périment. */
@Composable
internal fun connectedFreezer(app: AppModel, account: String, household: MeHousehold, onChanged: () -> Unit, onUnseen: (Panel) -> Unit): FreezerSession {
    val freezer = viewModel(key = "freezer/$account") { FreezerModel(app.api, app.live, household.id) }
    // Les modèles restent quand on change de personne : ils préviennent celle affichée alors.
    val currentOnChanged by rememberUpdatedState(onChanged)
    val changed = suspend {
        currentOnChanged()
        freezer.refresh()
    }
    return FreezerSession(
        freezer,
        remember { mutableStateOf(emptySet()) },
        changes = viewModel(key = "freezer-changes/$account") { BagChangesModel(app.api, household.id, changed, onUnseen) },
        discard = viewModel(key = "freezer-discard/$account") { BagDiscardModel(app.api, household.id, changed, onUnseen) },
        thawing = viewModel(key = "freezer-thaw/$account") { ThawingModel(app.api, household.id, changed, onUnseen) },
        undo = viewModel(key = "freezer-undo/$account") { ThawUndoModel(app.api, household.id, changed) },
        historyUndo = viewModel(key = "freezer-history-undo/$account") { ThawUndoModel(app.api, household.id, changed) },
    )
}
