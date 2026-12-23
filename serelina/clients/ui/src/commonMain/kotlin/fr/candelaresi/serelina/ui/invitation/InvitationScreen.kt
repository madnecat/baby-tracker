package fr.candelaresi.serelina.ui.invitation

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

internal class InvitationModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) : FormModel<MeResponse>()

/** Où mène l'invitation. [onSignup] et [onLogin] : pour qui n'est pas connecté. */
internal class InvitationExits(val onBack: () -> Unit, val onSignup: () -> Unit, val onLogin: () -> Unit, val onJoined: () -> Unit)

@Composable
internal fun InvitationScreen(model: InvitationModel, signedIn: Boolean, exits: InvitationExits): Unit = TODO()
