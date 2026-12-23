package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.flow.FormModel

internal class FeaturesModel(private val session: AccountSession, private val api: SerelinaApi, private val household: MeHousehold, private val child: ChildDraft) : FormModel<Unit>()

@Composable
internal fun FeaturesScreen(model: FeaturesModel, firstSteps: Boolean, onBack: () -> Unit, onDone: () -> Unit): Unit = TODO()
