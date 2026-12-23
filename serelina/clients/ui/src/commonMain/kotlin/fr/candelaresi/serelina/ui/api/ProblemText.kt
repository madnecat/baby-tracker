package fr.candelaresi.serelina.ui.api

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.problem_feature_disabled
import fr.candelaresi.serelina.ui.resources.problem_forbidden
import fr.candelaresi.serelina.ui.resources.problem_not_found
import fr.candelaresi.serelina.ui.resources.problem_other
import fr.candelaresi.serelina.ui.resources.problem_times
import fr.candelaresi.serelina.ui.resources.problem_too_many
import fr.candelaresi.serelina.ui.resources.problem_unavailable
import fr.candelaresi.serelina.ui.resources.problem_unreachable
import org.jetbrains.compose.resources.stringResource

/**
 * Le texte des échecs qui peuvent arriver partout. Un écran traite d'abord les codes de son propre appel
 * (`INVALID_CREDENTIALS`, `FREEZER_REFERENCE_TAKEN`…), puis laisse le reste ici.
 */
@Composable
internal fun problemText(problem: ApiProblem): String = stringResource(
    when (problem) {
        ApiProblem.Unreachable -> Res.string.problem_unreachable
        ApiProblem.Unreadable -> Res.string.problem_other
        is ApiProblem.Refused -> when (problem.code) {
            ErrorCode.TOO_MANY_ATTEMPTS -> Res.string.problem_too_many
            ErrorCode.FORBIDDEN_ROLE -> Res.string.problem_forbidden
            ErrorCode.NOT_FOUND -> Res.string.problem_not_found
            ErrorCode.FEATURE_DISABLED -> Res.string.problem_feature_disabled
            ErrorCode.EVENT_TIMES_INVALID -> Res.string.problem_times
            ErrorCode.SERVICE_UNAVAILABLE -> Res.string.problem_unavailable
            else -> Res.string.problem_other
        }
    },
)
