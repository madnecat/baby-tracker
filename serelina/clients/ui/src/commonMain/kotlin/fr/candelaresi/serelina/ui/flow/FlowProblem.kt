package fr.candelaresi.serelina.ui.flow

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.account_blocked
import org.jetbrains.compose.resources.stringResource

/** Le texte d'un échec sur un parcours : le compte bloqué, puis les échecs communs. */
@Composable
internal fun flowProblemText(problem: ApiProblem): String =
    if (problem.refusal == ErrorCode.ACCOUNT_BLOCKED) stringResource(Res.string.account_blocked) else problemText(problem)
