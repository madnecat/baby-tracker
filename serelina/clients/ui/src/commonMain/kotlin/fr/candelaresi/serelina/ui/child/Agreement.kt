package fr.candelaresi.serelina.ui.child

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Le sexe de l'enfant dont on parle, pour accorder les textes. Non précisé : une tournure qui n'accorde rien. */
internal val LocalChildSex = staticCompositionLocalOf { ChildSex.Unspecified }

/** Le texte accordé à l'enfant : « endormie », « endormi », ou une tournure neutre. */
@Composable
internal fun agreed(female: StringResource, male: StringResource, neutral: StringResource, vararg values: Any): String = stringResource(
    when (LocalChildSex.current) {
        ChildSex.Female -> female
        ChildSex.Male -> male
        ChildSex.Unspecified -> neutral
    },
    *values,
)
