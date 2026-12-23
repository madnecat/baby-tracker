package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

internal class ForgotPasswordModel(private val api: SerelinaApi) : FormModel<Unit>()

@Composable
internal fun ForgotPasswordScreen(initialEmail: String, model: ForgotPasswordModel, onBack: () -> Unit, onSent: (String) -> Unit): Unit = TODO()

@Composable
internal fun ResetLinkSentScreen(email: String, model: ForgotPasswordModel, onBack: () -> Unit, onLogin: () -> Unit): Unit = TODO()
