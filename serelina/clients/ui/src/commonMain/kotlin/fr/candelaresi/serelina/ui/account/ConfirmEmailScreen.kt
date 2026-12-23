package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.platform.Device

internal class ConfirmEmailModel(private val api: SerelinaApi, private val email: String) : FormModel<Unit>()

@Composable
internal fun ConfirmEmailScreen(email: String, model: ConfirmEmailModel, device: Device, onBack: () -> Unit, onChangeEmail: () -> Unit): Unit = TODO()
