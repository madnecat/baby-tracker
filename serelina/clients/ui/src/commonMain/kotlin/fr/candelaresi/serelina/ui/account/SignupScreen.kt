package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

internal class SignupModel(private val api: SerelinaApi, private val invitation: String?) : FormModel<Unit>()

@Composable
internal fun SignupScreen(initialEmail: String, model: SignupModel, onBack: () -> Unit, onSent: (String) -> Unit): Unit = TODO()
