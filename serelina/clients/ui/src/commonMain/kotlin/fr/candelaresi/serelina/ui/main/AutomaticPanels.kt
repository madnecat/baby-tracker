package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Les feuilles qui s'ouvrent toutes seules, et le retour à Aujourd'hui quand il a quelque chose à dire. */
@Composable
internal fun AutomaticPanels(navigator: Navigator, data: MainData, actions: MainActions) {
    // Un arrêt refusé depuis un autre onglet : Aujourd'hui dit pourquoi.
    LaunchedEffect(data.today.refused) { if (data.today.refused != null) navigator.showToday() }
    // Une tétée qu'on vient d'arrêter : dire comment elle s'est passée, sauf si une saisie est déjà en cours.
    val endedFeed = actions.today.endedFeed
    LaunchedEffect(endedFeed) {
        if (endedFeed == null) return@LaunchedEffect
        // Arrêtée pour une autre personne, puis retrouvée bien plus tard : la question ne se pose plus.
        val recent = endedFeed.end.let { it == null || data.clock.now() - it < ASK_FEED_FOR }
        if (recent && (navigator.panel == null || navigator.panel is Panel.Log)) navigator.openPanel(feedEndPanel(endedFeed))
        actions.today.endedFeedShown()
    }
    val idle = navigator.panel == null
    LaunchedEffect(data.unseen, idle) {
        if (data.unseen == null || !idle) return@LaunchedEffect
        navigator.openPanel(data.unseen)
        actions.onUnseenShown()
    }
}

/** Combien de temps après sa fin on demande comment une tétée s'est passée. */
private val ASK_FEED_FOR = 10.minutes

private fun feedEndPanel(feed: EventResponse): Panel {
    fun seconds(side: Side) = feed.timeOn(side, feed.end ?: feed.start).inWholeSeconds
    return Panel.FeedEnd(feed.id, feed.personId, seconds(Side.Left), seconds(Side.Right))
}
