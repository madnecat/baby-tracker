package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.platform.Device

internal class InviteModel(private val api: SerelinaApi, private val householdId: String) : ViewModel()

@Composable
internal fun InviteScreen(model: InviteModel, device: Device, firstSteps: Boolean, onBack: () -> Unit, onFinish: () -> Unit): Unit = TODO()
