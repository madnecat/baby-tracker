package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import fr.candelaresi.serelina.ui.onboarding.ChildSex
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.asleep_at
import fr.candelaresi.serelina.ui.resources.asleep_at_f
import fr.candelaresi.serelina.ui.resources.asleep_at_m
import fr.candelaresi.serelina.ui.resources.awake_for
import fr.candelaresi.serelina.ui.resources.awake_for_f
import fr.candelaresi.serelina.ui.resources.awake_for_m
import fr.candelaresi.serelina.ui.resources.woke_at
import fr.candelaresi.serelina.ui.resources.woke_at_f
import fr.candelaresi.serelina.ui.resources.woke_at_m
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration
import kotlin.time.Instant
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Le sexe de l'enfant affiché, pour accorder les textes. Non précisé : une tournure qui n'accorde rien. */
internal val LocalChildSex = staticCompositionLocalOf { ChildSex.Unspecified }

@Composable
private fun agreed(female: StringResource, male: StringResource, neutral: StringResource, value: String) = stringResource(
    when (LocalChildSex.current) {
        ChildSex.Female -> female
        ChildSex.Male -> male
        ChildSex.Unspecified -> neutral
    },
    value,
)

/** « éveillée depuis 1 h 35 ». */
@Composable
internal fun awakeFor(since: Instant, now: Instant): String =
    agreed(Res.string.awake_for_f, Res.string.awake_for_m, Res.string.awake_for, durationText((now - since).coerceAtLeast(Duration.ZERO)))

/** « endormie à 15:20 ». */
@Composable
internal fun asleepAt(time: Instant): String =
    agreed(Res.string.asleep_at_f, Res.string.asleep_at_m, Res.string.asleep_at, listTime(time))

/** « réveillée à 13:50 ». */
@Composable
internal fun wokeAt(time: Instant): String =
    agreed(Res.string.woke_at_f, Res.string.woke_at_m, Res.string.woke_at, listTime(time))
