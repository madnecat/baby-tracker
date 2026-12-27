package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys

/** Une carte voulue. [opens] : elle peut s'ouvrir ; sinon elle ne fait que tenir à jour celle qui l'est déjà. */
internal class WantedCard(val card: LockScreenCard, val opens: Boolean)

internal fun cardId(personId: String, entry: String) = "$personId/$entry"

/**
 * Met l'écran verrouillé d'accord avec ce que l'app vient de lire. Une carte que la personne a fermée ne revient pas : on garde la
 * liste de celles déjà montrées.
 */
internal class LockScreenSync(private val screen: LockScreen, private val settings: LocalSettings) {
    /** Les cartes d'une personne : [wanted], et pas d'autre. */
    fun show(personId: String, wanted: List<WantedCard>) {
        val open = screen.shown()
        val before = opened()
        val now = wanted.filter { (card, opens) ->
            when (card.id) {
                in open -> screen.show(card)
                in before -> true
                else -> opens && screen.show(card)
            }
        }.map { it.card.id }
        open.filter { it.isOf(personId) && it !in now }.forEach(screen::remove)
        remember(before.filterNot { it.isOf(personId) } + now)
    }

    /** Une personne a quitté le foyer, ou le compte a changé de foyer. */
    fun keepOnly(personIds: List<String>) {
        val gone = { id: String -> personIds.none { id.isOf(it) } }
        screen.shown().filter(gone).forEach(screen::remove)
        remember(opened().filterNot(gone))
    }

    fun warn(id: String, text: String) = screen.warn(id, text)

    fun clear() = keepOnly(emptyList())

    private fun opened() = settings.read(SettingKeys.LOCK_SCREEN).orEmpty().split(' ').filter { it.isNotEmpty() }

    private fun remember(ids: List<String>) = settings.write(SettingKeys.LOCK_SCREEN, ids.joinToString(" "))

    private fun String.isOf(personId: String) = startsWith(cardId(personId, ""))
}

private operator fun WantedCard.component1() = card
private operator fun WantedCard.component2() = opens
