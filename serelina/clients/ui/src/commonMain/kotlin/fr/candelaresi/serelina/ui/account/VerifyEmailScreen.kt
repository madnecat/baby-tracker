package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

internal class VerifyEmailModel(private val session: AccountSession, private val api: SerelinaApi, private val token: String) : FormModel<MeResponse>()

@Composable
internal fun VerifyEmailScreen(model: VerifyEmailModel, onVerified: (MeResponse) -> Unit, onResent: (String) -> Unit, onLogin: () -> Unit): Unit = TODO()
