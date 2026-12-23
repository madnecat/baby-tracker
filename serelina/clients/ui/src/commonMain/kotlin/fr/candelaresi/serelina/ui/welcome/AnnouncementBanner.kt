package fr.candelaresi.serelina.ui.welcome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.PublicAnnouncement
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import io.ktor.client.call.body
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** L'annonce en cours, sauf si on l'a fermée sur cet appareil. Une annonce modifiée change d'`id` : elle revient. */
internal class AnnouncementModel(private val api: SerelinaApi, private val settings: LocalSettings, language: AppLanguage) : ViewModel() {
    var announcement by mutableStateOf<PublicAnnouncement?>(null)
        private set

    init {
        viewModelScope.launch {
            // Sans réponse, rien : l'écran de bienvenue marche sans elle.
            val current = (api.announcement(language.code) as? ApiResult.Success)?.value?.announcement
            announcement = current?.takeIf { it.id != settings.read(SettingKeys.CLOSED_ANNOUNCEMENT) }
        }
    }

    fun close() {
        announcement?.let { settings.write(SettingKeys.CLOSED_ANNOUNCEMENT, it.id) }
        announcement = null
    }
}

/** La bannière (planche H1.19), de la couleur du texte autour d'elle : Crème sur le dégradé. */
@Composable
internal fun AnnouncementBanner(model: AnnouncementModel) {
    // Garde le texte pendant que la bannière se referme.
    var last by remember { mutableStateOf<PublicAnnouncement?>(null) }
    model.announcement?.let { last = it }
    AnimatedVisibility(model.announcement != null) {
        val color = LocalContentColor.current
        Row(
            Modifier.fillMaxWidth().border(Sizes.hairline, color.copy(alpha = 0.65f), Shapes.field).padding(start = Space.m),
            Arrangement.spacedBy(Space.s),
        ) {
            Icon(Res.drawable.ic_info, label = null, Modifier.padding(top = 14.dp), size = Sizes.iconSmall)
            Text(last?.text.orEmpty(), Modifier.weight(1f).padding(vertical = 11.dp), style = Serelina.type.body)
            IconAction(Res.drawable.ic_x, stringResource(Res.string.action_close), model::close, color = color)
        }
    }
}
