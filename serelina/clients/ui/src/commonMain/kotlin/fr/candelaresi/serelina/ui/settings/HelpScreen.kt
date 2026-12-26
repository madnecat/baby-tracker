package fr.candelaresi.serelina.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.Appear
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Disappear
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.help_contact
import fr.candelaresi.serelina.ui.resources.help_edit
import fr.candelaresi.serelina.ui.resources.help_edit_answer
import fr.candelaresi.serelina.ui.resources.help_edit_answer_caregiver
import fr.candelaresi.serelina.ui.resources.help_mail_body
import fr.candelaresi.serelina.ui.resources.help_mail_problem
import fr.candelaresi.serelina.ui.resources.help_mail_question
import fr.candelaresi.serelina.ui.resources.help_note
import fr.candelaresi.serelina.ui.resources.help_questions
import fr.candelaresi.serelina.ui.resources.help_report
import fr.candelaresi.serelina.ui.resources.help_report_detail
import fr.candelaresi.serelina.ui.resources.help_share
import fr.candelaresi.serelina.ui.resources.help_share_answer
import fr.candelaresi.serelina.ui.resources.help_switch
import fr.candelaresi.serelina.ui.resources.help_switch_answer
import fr.candelaresi.serelina.ui.resources.help_switch_answer_caregiver
import fr.candelaresi.serelina.ui.resources.help_write
import fr.candelaresi.serelina.ui.resources.ic_bug
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.ic_pencil
import fr.candelaresi.serelina.ui.resources.ic_repeat
import fr.candelaresi.serelina.ui.resources.ic_users
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.http.encodeURLParameter
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** L'adresse de l'équipe, déjà publique. */
internal const val CONTACT_EMAIL = "serelina@candelaresi.fr"

/** « Aide et contact » (planche H6.9). Les réponses se déplient sur place. */
@Composable
internal fun HelpScreen(place: SettingsPlace) = SettingScreen(place, SettingKind.Help) {
    val caregiver = place.isCaregiver
    SettingsGroup(stringResource(Res.string.help_questions)) {
        Question(
            Res.string.help_edit,
            if (caregiver) Res.string.help_edit_answer_caregiver else Res.string.help_edit_answer,
            Res.drawable.ic_pencil,
            divider = true,
        )
        if (!caregiver) Question(Res.string.help_share, Res.string.help_share_answer, Res.drawable.ic_users, divider = true)
        Question(Res.string.help_switch, if (caregiver) Res.string.help_switch_answer_caregiver else Res.string.help_switch_answer, Res.drawable.ic_repeat)
    }
    SettingsGroup(stringResource(Res.string.help_contact)) {
        // La plateforme d'abord : c'est la première chose qu'on demanderait.
        val body = stringResource(Res.string.help_mail_body, APP_VERSION, place.device.model)
        LinkRow(
            stringResource(Res.string.help_report),
            Res.drawable.ic_bug,
            mailTo(stringResource(Res.string.help_mail_problem), body),
            detail = stringResource(Res.string.help_report_detail),
            divider = true,
        )
        LinkRow(stringResource(Res.string.help_write), Res.drawable.ic_mail, mailTo(stringResource(Res.string.help_mail_question)), detail = CONTACT_EMAIL)
    }
    CardLabel(stringResource(Res.string.help_note))
}

/** Une question, et sa réponse en dessous quand on la touche. */
@Composable
private fun Question(question: StringResource, answer: StringResource, icon: DrawableResource, divider: Boolean = false) {
    Unfolding(stringResource(question), icon = icon, divider = divider) { Text(stringResource(answer), style = Serelina.type.body, color = Serelina.colors.text2) }
}

/** Une ligne d'une [ListCard] qui se déplie sur [content]. */
@Composable
internal fun Unfolding(text: String, detail: String? = null, icon: DrawableResource? = null, divider: Boolean = false, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ListRow(text, detail = detail, icon = icon, divider = divider && !open, expanded = open) { open = !open }
    AnimatedVisibility(open, enter = Appear, exit = Disappear) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.padding(bottom = Space.m)) { content() }
            if (divider) ListDivider()
        }
    }
}

/** Un e-mail à l'équipe, déjà commencé. */
internal fun mailTo(subject: String, body: String? = null): String =
    "mailto:$CONTACT_EMAIL?subject=${subject.encodeURLParameter()}" + body?.let { "&body=${it.encodeURLParameter()}" }.orEmpty()
