package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.Waiting
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.navigation.isBeside
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_key_round
import fr.candelaresi.serelina.ui.resources.ic_log_out
import fr.candelaresi.serelina.ui.resources.ic_monitor_smartphone
import fr.candelaresi.serelina.ui.resources.ic_trash_2
import fr.candelaresi.serelina.ui.resources.settings_account
import fr.candelaresi.serelina.ui.resources.settings_logout
import fr.candelaresi.serelina.ui.resources.settings_logout_others
import fr.candelaresi.serelina.ui.resources.settings_logout_others_done
import fr.candelaresi.serelina.ui.resources.settings_logout_unreachable
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** « Compte » : qui l'on est, le mot de passe, et les autres appareils. */
@Composable
internal fun AccountGroup(place: SettingsPlace) {
    val settings = place.settings
    val others = settings.logoutOthers
    OwnsSending(others)
    SettingsGroup(stringResource(Res.string.settings_account)) {
        val account = Screen.Setting(SettingKind.Account)
        ListRow(
            settings.account.name,
            detail = settings.account.email,
            mark = { Avatar(settings.account.name, size = AvatarSize.Row) },
            divider = true,
            selected = place.navigator.isBeside(account),
        ) { place.navigator.choose(account) }
        SettingRow(place, SettingKind.Password, Res.drawable.ic_key_round)
        InstantRow(others, stringResource(Res.string.settings_logout_others), Res.drawable.ic_monitor_smartphone)
    }
    DoneNote(others.done?.let { stringResource(Res.string.settings_logout_others_done) })
    RefusedNote(others.problem)
}

/** Sortir : se déconnecter, ou supprimer le compte. */
@Composable
internal fun LeavingGroup(place: SettingsPlace) {
    val logout = place.settings.logout
    OwnsSending(logout)
    Spacer(Modifier.height(Space.xs))
    ListCard {
        InstantRow(logout, stringResource(Res.string.settings_logout), Res.drawable.ic_log_out, divider = true)
        SettingRow(place, SettingKind.DeleteAccount, Res.drawable.ic_trash_2, divider = false, destructive = true)
    }
    if (logout.problem == ApiProblem.Unreachable) ProblemNote(stringResource(Res.string.settings_logout_unreachable)) else RefusedNote(logout.problem)
}

/** Une ligne qui agit tout de suite, sans mener ailleurs : pas de chevron. */
@Composable
private fun InstantRow(action: AccountAction, text: String, icon: DrawableResource, divider: Boolean = false) = ListRow(
    text,
    icon = icon,
    divider = divider,
    end = if (action.sending) ({ Waiting(busy = true) { Spacer(Modifier.size(20.dp)) } }) else null,
    chevron = false,
) { action.run() }
