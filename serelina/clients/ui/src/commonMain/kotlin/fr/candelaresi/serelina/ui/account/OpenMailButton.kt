package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.Sheet
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.platform.MailApp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_open_mail
import org.jetbrains.compose.resources.stringResource

/** « Ouvrir la messagerie » : l'ouvre s'il n'y en a qu'une, sinon demande laquelle. Absent s'il n'y en a pas. */
@Composable
internal fun OpenMailButton(device: Device) {
    val apps = remember(device) { device.mailApps() }
    var choosing by remember { mutableStateOf(false) }
    if (apps.isEmpty()) return
    val label = stringResource(Res.string.confirm_open_mail)
    PrimaryButton(label, { if (apps.size == 1) apps.single().open() else choosing = true }, Modifier.fillMaxWidth())
    if (choosing) MailAppSheet(label, apps) { choosing = false }
}

@Composable
private fun MailAppSheet(title: String, apps: List<MailApp>, onDismiss: () -> Unit) = Sheet(title, onDismiss) { close ->
    ListCard(Modifier.fillMaxWidth()) {
        apps.forEachIndexed { index, app ->
            ListRow(app.name, divider = index < apps.lastIndex) {
                app.open()
                close()
            }
        }
    }
}
