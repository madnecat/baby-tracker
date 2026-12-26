package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.settings_unreachable
import fr.candelaresi.serelina.ui.resources.timezone_differs
import fr.candelaresi.serelina.ui.resources.timezone_effect
import fr.candelaresi.serelina.ui.resources.timezone_keep
import fr.candelaresi.serelina.ui.resources.timezone_same
import fr.candelaresi.serelina.ui.resources.timezone_same_hint
import fr.candelaresi.serelina.ui.resources.timezone_switch
import fr.candelaresi.serelina.ui.resources.timezone_unknown
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.cityName
import fr.candelaresi.serelina.ui.time.deviceTimeZone
import fr.candelaresi.serelina.ui.time.isRegion
import org.jetbrains.compose.resources.stringResource

/** « Fuseau du foyer » (planche H6.15) : pas de liste de villes, l'app propose le fuseau de l'appareil. */
@Composable
internal fun ColumnScope.TimeZoneSheet(form: HouseholdForm, close: () -> Unit) {
    OwnsSending(form)
    OnDone(form) { close() }
    val household = LocalHouseholdClock.current.timeZone.id
    // Celui de l'ouverture : enregistré, le foyer a déjà le nouveau pendant que la feuille se ferme.
    val before = remember { household }
    val device = remember { deviceTimeZone() }
    val here = ofName(cityName(before))
    when {
        device == before -> {
            Text(stringResource(Res.string.timezone_same, here), style = Serelina.type.body)
            InfoNote(stringResource(Res.string.timezone_same_hint), icon = Res.drawable.ic_info)
        }
        !isRegion(device) -> Text(stringResource(Res.string.timezone_unknown, here), style = Serelina.type.body)
        else -> {
            val there = ofName(cityName(device))
            Text(stringResource(Res.string.timezone_differs, here, there), style = Serelina.type.body)
            InfoNote(stringResource(Res.string.timezone_effect), icon = Res.drawable.ic_info)
            SaveButton(
                form,
                { form.change(UpdateHouseholdRequest(timezone = device)) },
                text = stringResource(Res.string.timezone_switch, there),
                unreachable = Res.string.settings_unreachable,
            )
            SecondaryButton(stringResource(Res.string.timezone_keep, here), close, Modifier.fillMaxWidth())
        }
    }
}
