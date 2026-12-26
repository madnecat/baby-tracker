package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import kotlinx.coroutines.launch

/** La version du serveur, demandée une fois. Sans réponse, « À propos » ne montre que celle de l'app. */
internal class ServerVersionModel(api: SerelinaApi) : ViewModel() {
    var version by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch { version = (api.version() as? ApiResult.Success)?.value?.version }
    }
}
