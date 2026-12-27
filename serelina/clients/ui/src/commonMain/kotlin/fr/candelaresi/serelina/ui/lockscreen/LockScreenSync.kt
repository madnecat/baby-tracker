package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import kotlin.time.Instant

/** Une carte voulue. [opens] : elle peut s'ouvrir ; sinon elle ne fait que tenir à jour celle qui l'est déjà. */
internal data class WantedCard(val card: LockScreenCard, val opens: Boolean)

internal fun cardId(personId: String, entry: String) = "$personId/$entry"

/**
 * Met l'écran verrouillé d'accord avec ce que l'app vient de lire. Une carte que la personne a fermée ne revient pas : on garde la
 * liste de celles déjà montrées. Tout est dans les réglages : un appui peut venir dans une app relancée pour lui.
 */
internal class LockScreenSync(private val screen: LockScreen, private val settings: LocalSettings) {
    /**
     * Les cartes d'une personne : [wanted], et pas d'autre. [readAt] : l'heure du serveur dans la réponse. L'app et un appui lisent
     * chacun de leur côté : la réponse la plus ancienne ne doit pas rouvrir une carte que l'autre vient de fermer.
     */
    fun show(personId: String, readAt: Instant, wanted: List<WantedCard>) {
        val reads = list(SettingKeys.LOCK_SCREEN_READS)
        val last = reads.find { it.isOf(personId) }?.substringAfterLast('/')?.toLongOrNull()
        if (last != null && readAt.toEpochMilliseconds() < last) return
        store(SettingKeys.LOCK_SCREEN_READS, reads.filterNot { it.isOf(personId) } + cardId(personId, "${readAt.toEpochMilliseconds()}"))

        val open = screen.shown()
        val before = list(SettingKeys.LOCK_SCREEN)
        val now = wanted.filter { (card, opens) ->
            when (card.id) {
                in open -> screen.show(card)
                in before -> true
                else -> opens && screen.show(card)
            }
        }.map { it.card.id }
        open.filter { it.isOf(personId) && it !in now }.forEach(screen::remove)
        store(SettingKeys.LOCK_SCREEN, before.filterNot { it.isOf(personId) } + now)
    }

    /** Une personne a quitté le foyer, ou le compte a changé de foyer. */
    fun keepOnly(personIds: List<String>) {
        val gone = { id: String -> personIds.none { id.isOf(it) } }
        screen.shown().filter(gone).forEach(screen::remove)
        for (key in listOf(SettingKeys.LOCK_SCREEN, SettingKeys.LOCK_SCREEN_READS)) store(key, list(key).filterNot(gone))
    }

    fun warn(id: String, text: String) = screen.warn(id, text)

    fun clear() = keepOnly(emptyList())

    private fun list(key: String) = settings.read(key).orEmpty().split(' ').filter { it.isNotEmpty() }

    private fun store(key: String, ids: List<String>) = settings.write(key, ids.joinToString(" "))

    private fun String.isOf(personId: String) = startsWith(cardId(personId, ""))
}
