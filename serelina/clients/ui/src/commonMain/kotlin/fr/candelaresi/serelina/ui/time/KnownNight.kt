package fr.candelaresi.serelina.ui.time

import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import kotlin.time.Clock
import kotlinx.datetime.toLocalDateTime

/**
 * Fait-il nuit, avant la réponse du serveur ? D'après la dernière plage de nuit reçue du foyer, gardée sur cet appareil :
 * l'ouverture prend tout de suite les bonnes couleurs. Dès sa réponse, c'est le serveur qui le dit.
 */
internal class KnownNight(private val settings: LocalSettings) {
    /** La dernière reçue ; `null` : aucune, ou un aidant, qui n'y a pas accès. */
    var range = settings.read(SettingKeys.NIGHT_RANGE)?.let(NightRange::restore)
        private set

    fun isNight(clock: Clock = Clock.System): Boolean = range?.contains(clock.now()) ?: guess(clock)

    fun received(range: NightRange) {
        this.range = range
        settings.write(SettingKeys.NIGHT_RANGE, range.save())
    }

    /** Plus personne n'est connecté : le prochain compte peut avoir un autre foyer. */
    fun forget() {
        range = null
        settings.write(SettingKeys.NIGHT_RANGE, "")
    }

    /** Rien n'a jamais été reçu, ou c'est un aidant, qui n'a pas accès à la plage : celle d'un nouveau foyer, à l'heure de l'appareil. */
    private fun guess(clock: Clock) = clock.now().toLocalDateTime(timeZones.get(deviceTimeZone())).hour.let { it >= 19 || it < 7 }
}
