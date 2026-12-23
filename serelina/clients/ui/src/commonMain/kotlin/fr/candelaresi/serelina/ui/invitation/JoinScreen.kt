package fr.candelaresi.serelina.ui.invitation

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.links.AppLink
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.platform.ScanResult
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_continue
import fr.candelaresi.serelina.ui.resources.ic_qr_code
import fr.candelaresi.serelina.ui.resources.join_camera_unavailable
import fr.candelaresi.serelina.ui.resources.join_intro
import fr.candelaresi.serelina.ui.resources.join_link
import fr.candelaresi.serelina.ui.resources.join_not_serelina
import fr.candelaresi.serelina.ui.resources.join_scan
import fr.candelaresi.serelina.ui.resources.join_title
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** Ce qu'a donné le dernier essai du scanner, quand il n'a mené nulle part. */
private enum class ScanNote { CameraUnavailable, NotSerelina }

/** « Rejoindre un foyer » : scanner le QR code d'une invitation, ou coller son lien. Pas de planche. */
@Composable
internal fun JoinScreen(device: Device, onBack: () -> Unit, onLink: (AppLink) -> Unit) {
    val link = rememberTextFieldState()
    // Le texte refusé : l'erreur s'en va dès qu'on le corrige.
    var refused by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf<ScanNote?>(null) }
    val scope = rememberCoroutineScope()
    val filled = link.text.isNotBlank()

    /** Faux si [text] n'a pas de lien de Serelina. */
    fun follow(text: String): Boolean {
        val found = AppLink.parse(text) ?: return false
        onLink(found)
        return true
    }
    val submit = {
        note = null
        if (filled) refused = link.text.toString().takeUnless(::follow)
    }
    // Un second appui présenterait un second appareil photo par-dessus le premier.
    var scanning by remember { mutableStateOf(false) }
    val scan: () -> Unit = {
        note = null
        if (!scanning) scope.launch {
            scanning = true
            when (val result = device.scanQrCode()) {
                is ScanResult.Found -> if (!follow(result.text)) note = ScanNote.NotSerelina
                ScanResult.Unavailable -> note = ScanNote.CameraUnavailable
                ScanResult.Cancelled -> Unit
            }
            scanning = false
        }
    }

    FlowScreen(
        stringResource(Res.string.join_title),
        onBack,
        footer = {
            // Le bouton principal de l'écran est le scanner, quand il existe.
            val label = stringResource(Res.string.flow_continue)
            if (device.canScan) SecondaryButton(label, submit, Modifier.fillMaxWidth(), enabled = filled)
            else PrimaryButton(label, submit, Modifier.fillMaxWidth(), enabled = filled)
        },
    ) {
        FlowIntro(stringResource(Res.string.join_intro))
        if (device.canScan) {
            PrimaryButton(stringResource(Res.string.join_scan), scan, Modifier.fillMaxWidth(), icon = Res.drawable.ic_qr_code)
        }
        Column(Modifier.animateContentSize()) {
            note?.let {
                ProblemNote(
                    stringResource(
                        if (it == ScanNote.CameraUnavailable) Res.string.join_camera_unavailable else Res.string.join_not_serelina,
                    ),
                )
            }
        }
        TextField(
            link,
            stringResource(Res.string.join_link),
            error = stringResource(Res.string.join_not_serelina).takeIf { refused == link.text.toString() },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Uri, ImeAction.Go),
            onKeyboardAction = { submit() },
        )
    }
}
