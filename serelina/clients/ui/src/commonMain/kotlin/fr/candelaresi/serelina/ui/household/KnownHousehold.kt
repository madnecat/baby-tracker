package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys

/**
 * Le dernier foyer affiché sur cet appareil, pour chaque compte : retiré d'un foyer, on en reçoit un nouveau, vide, et il
 * faut l'expliquer (planche H5.16). Seulement des identifiants, donc jamais le nom d'un enfant.
 */
internal class KnownHousehold(private val settings: LocalSettings) {
    /** Relu à chaque changement. */
    private var version by mutableIntStateOf(0)

    /** Ce foyer, encore vide, a remplacé celui que ce compte avait. */
    fun wasReplaced(accountId: String, household: MeHousehold): Boolean {
        version
        val known = settings.read(key(accountId)).orEmpty()
        val untouched = household.role == InviteRole.Parent.code && household.persons.all { it.accountId == accountId }
        return known.isNotEmpty() && known != household.id && untouched
    }

    /** Affiché, ou expliqué. */
    fun seen(accountId: String, householdId: String) = write(accountId, householdId)

    /** Ce compte vient de quitter son foyer lui-même : rien à expliquer. */
    fun left(accountId: String) = write(accountId, "")

    private fun write(accountId: String, value: String) {
        settings.write(key(accountId), value)
        version++
    }

    private fun key(accountId: String) = "${SettingKeys.LAST_HOUSEHOLD}/$accountId"
}
