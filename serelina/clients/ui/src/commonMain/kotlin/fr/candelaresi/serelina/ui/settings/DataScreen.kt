package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import fr.candelaresi.serelina.ui.account.PRIVACY_URL
import fr.candelaresi.serelina.ui.account.TERMS_URL
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.consent_text
import fr.candelaresi.serelina.ui.resources.consent_withdraw
import fr.candelaresi.serelina.ui.resources.consent_withdraw_text
import fr.candelaresi.serelina.ui.resources.data_consent
import fr.candelaresi.serelina.ui.resources.data_consent_detail
import fr.candelaresi.serelina.ui.resources.data_consent_given
import fr.candelaresi.serelina.ui.resources.data_delete_note
import fr.candelaresi.serelina.ui.resources.data_export
import fr.candelaresi.serelina.ui.resources.data_export_detail
import fr.candelaresi.serelina.ui.resources.data_privacy
import fr.candelaresi.serelina.ui.resources.data_terms
import fr.candelaresi.serelina.ui.resources.data_where
import fr.candelaresi.serelina.ui.resources.data_where_text
import fr.candelaresi.serelina.ui.resources.ic_download
import fr.candelaresi.serelina.ui.resources.ic_file_check
import fr.candelaresi.serelina.ui.resources.ic_file_text
import fr.candelaresi.serelina.ui.resources.ic_shield_check
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.shortDate
import kotlin.time.Instant
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/** « Données et confidentialité » (planche H6.8). Exporter : aux parents. */
@Composable
internal fun DataScreen(place: SettingsPlace) = SettingScreen(place, SettingKind.Data) {
    val navigator = place.navigator
    val given = place.settings.account.healthConsentAt?.let { shortDate(LocalHouseholdClock.current.local(Instant.parse(it)).date) }
    Card(Modifier.fillMaxWidth()) {
        CardTitle(stringResource(Res.string.data_where))
        Text(stringResource(Res.string.data_where_text), style = Serelina.type.body)
    }
    ListCard {
        if (!place.isCaregiver) ListRow(
            stringResource(Res.string.data_export),
            detail = stringResource(Res.string.data_export_detail),
            icon = Res.drawable.ic_download,
            divider = true,
        ) { navigator.openPanel(Panel.Export()) }
        ListRow(
            stringResource(Res.string.data_consent),
            detail = given?.let { stringResource(Res.string.data_consent_given, it) } ?: stringResource(Res.string.data_consent_detail),
            icon = Res.drawable.ic_file_check,
            divider = true,
        ) { navigator.openPanel(Panel.HealthConsent) }
        LinkRow(stringResource(Res.string.data_privacy), Res.drawable.ic_shield_check, PRIVACY_URL, divider = true)
        LinkRow(stringResource(Res.string.data_terms), Res.drawable.ic_file_text, TERMS_URL)
    }
    CardLabel(stringResource(Res.string.data_delete_note))
}

/** Une ligne qui ouvre [address] : une page du navigateur, ou un e-mail. */
@Composable
internal fun LinkRow(text: String, icon: DrawableResource, address: String, detail: String? = null, divider: Boolean = false) {
    val links = LocalUriHandler.current
    ListRow(text, detail = detail, icon = icon, divider = divider) {
        try {
            links.openUri(address)
        } catch (_: IllegalArgumentException) {
            // Un appareil sans navigateur ou sans messagerie : rien à ouvrir, et pas de quoi arrêter l'app.
        }
    }
}

/** « Consentement santé » : le retirer revient à supprimer le compte. L'écran suivant dit ce qui part, et propose d'exporter. */
@Composable
internal fun ColumnScope.HealthConsentSheet(navigator: Navigator, close: () -> Unit) {
    Text(stringResource(Res.string.consent_text), style = Serelina.type.body)
    Text(stringResource(Res.string.consent_withdraw_text), style = Serelina.type.body)
    SecondaryButton(
        stringResource(Res.string.consent_withdraw),
        {
            navigator.choose(Screen.Setting(SettingKind.DeleteAccount))
            close()
        },
        Modifier.fillMaxWidth(),
    )
}
