package fr.candelaresi.serelina.ui.welcome

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.PublicAnnouncement
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import kotlinx.coroutines.launch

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
