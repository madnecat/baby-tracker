package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import fr.candelaresi.serelina.ui.child.NAME_MAX_LENGTH
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.household.roleText
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.account_email_note
import fr.candelaresi.serelina.ui.resources.account_name_note
import fr.candelaresi.serelina.ui.resources.account_role_of
import fr.candelaresi.serelina.ui.resources.account_saved
import fr.candelaresi.serelina.ui.resources.field_email
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.signup_name
import fr.candelaresi.serelina.ui.text.listText
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Compte » (planche H6.14) : le prénom se change, l'adresse non. */
@Composable
internal fun AccountScreen(place: SettingsPlace) {
    val account = place.settings.account
    val form = place.settings.name
    OwnsSending(form)
    // Gardé hors de l'écran : passer à côté de la liste le déplace.
    val name = rememberTextFieldState(account.name)
    val typed = name.text.toString().trim()
    val changed = typed != account.name
    val valid = changed && typed.length in 1..NAME_MAX_LENGTH
    var saved by remember { mutableStateOf(false) }
    OnDone(form) { saved = true }
    SettingScreen(place, SettingKind.Account) {
        AccountHeader(place)
        TextField(
            name,
            stringResource(Res.string.signup_name),
            content = ContentType.PersonFirstName,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            onKeyboardAction = { if (valid) form.rename(typed) },
        )
        CardLabel(stringResource(Res.string.account_name_note))
        ListCard { ListRow(stringResource(Res.string.field_email), detail = account.email, icon = Res.drawable.ic_mail) }
        CardLabel(stringResource(Res.string.account_email_note))
        DoneNote(stringResource(Res.string.account_saved).takeIf { saved && !changed })
        SaveButton(form, { form.rename(typed) }, enabled = valid)
    }
}

/** Son rond, son prénom, son rôle et son foyer. */
@Composable
private fun AccountHeader(place: SettingsPlace) = Column(Modifier.fillMaxWidth().padding(vertical = Space.s), Arrangement.spacedBy(Space.s), Alignment.CenterHorizontally) {
    val account = place.settings.account
    val role = roleText(if (place.isCaregiver) InviteRole.Caregiver.code else InviteRole.Parent.code)
    val names = place.people.children.mapNotNull { it.displayName }
    Avatar(account.name, size = AvatarSize.Large)
    Text(account.name, style = Serelina.type.sheetTitle)
    Text(
        if (names.isEmpty()) role else stringResource(Res.string.account_role_of, role, ofName(listText(names))),
        color = Serelina.colors.text2,
        textAlign = TextAlign.Center,
        style = Serelina.type.label,
    )
}
