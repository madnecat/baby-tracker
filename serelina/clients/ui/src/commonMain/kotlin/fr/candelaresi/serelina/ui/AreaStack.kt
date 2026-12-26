package fr.candelaresi.serelina.ui

import androidx.compose.foundation.layout.add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import fr.candelaresi.serelina.ui.api.SessionState

/**
 * Les étapes ouvertes, la dernière étant affichée. Jamais vide : une pile vide, même un instant, ferait échouer
 * l'affichage.
 */
@Stable
internal class AreaStack(val areas: SnapshotStateList<Area>) {
    val current get() = areas.last()

    /** Le bas de la pile : Bienvenue sans compte, les onglets avec. */
    private var home: Area = Area.Welcome

    fun open(area: Area) {
        // Deux appuis rapides ouvriraient deux fois le même écran.
        if (area != current) areas.add(area)
    }

    /** Ouvre l'écran d'un lien. À la place du même écran d'un lien d'avant : il a souvent expiré, y revenir ne sert à rien. */
    fun openLink(area: Area) {
        if (current::class == area::class) areas[areas.lastIndex] = area else open(area)
    }

    /** Ferme [from]. Sans effet s'il n'est plus affiché : l'appui venait d'un écran déjà en train de partir. */
    fun back(from: Area = current) {
        if (from == current && areas.size > 1) areas.removeAt(areas.lastIndex)
    }

    /** Remplace tout : un retour ne doit pas ramener avant [newAreas]. Une fois connecté, Bienvenue devient les onglets. */
    fun restart(vararg newAreas: Area) {
        areas.addAll(newAreas.map { if (it == Area.Welcome) home else it })
        repeat(areas.size - newAreas.size) { areas.removeAt(0) }
    }

    /** Repart de la connexion ; des onglets si on est déjà connecté (un vieux lien ouvert dans le navigateur). */
    fun login(login: Area.Login = Area.Login()) = if (home == Area.Main) restart(Area.Main) else restart(Area.Welcome, login)

    /** Ferme les écrans ouverts par-dessus [area] ; repart de lui s'il n'est pas dans la pile. */
    fun returnTo(area: Area) {
        if (area !in areas) return restart(area)
        while (current != area) areas.removeAt(areas.lastIndex)
    }

    /**
     * Suit la session. Se connecter ou créer un compte n'en a pas besoin : l'écran qui ouvre la session dit lui-même
     * où aller ensuite. Restent l'ouverture de l'app et une session perdue.
     */
    fun follow(session: SessionState) {
        when (session) {
            is SessionState.SignedIn -> {
                home = Area.Main
                // Même sous un autre écran : revenir d'une invitation ne doit pas proposer de se connecter.
                if (areas.first() == Area.Welcome) areas[0] = Area.Main
            }
            SessionState.SignedOut -> {
                home = Area.Welcome
                if (areas.any { it is Area.NeedsAccount }) {
                    val link = current as? Area.FromLink
                    if (link == null) restart(Area.Welcome) else restart(Area.Welcome, link)
                }
            }
            SessionState.Starting, is SessionState.Unavailable -> Unit
        }
    }
}

@Composable
internal fun rememberAreaStack(): AreaStack {
    val areas = rememberSerializable(serializer = SnapshotStateListSerializer(Area.serializer())) {
        listOf<Area>(Area.Welcome).toMutableStateList()
    }
    return remember(areas) { AreaStack(areas) }
}
