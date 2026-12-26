package fr.candelaresi.serelina.ui.freezer.stock

import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** Le congélateur du foyer : ce qu'il lit, et ce qu'il change. Vient du serveur, ou de la page de démonstration. */
internal class FreezerSession(
    val reader: FreezerReader,
    val changes: BagChanges,
    val discard: BagDiscard,
    val thawing: Thawing,
    /** Depuis la feuille « Décongelées ». */
    val undo: ThawUndo,
    /** Depuis l'historique : à part, une feuille peut s'ouvrir par-dessus. */
    val historyUndo: ThawUndo,
)

internal interface FreezerReader {
    val freezer: StateFlow<Resource<FreezerResponse>>

    /** Quelles poches sortir pour un biberon de [targetMl]. */
    fun plan(targetMl: Int): StateFlow<Resource<ThawPlanResponse>>

    fun retry()
}

/** Corrige une poche encore au congélateur. */
internal interface BagChanges : Sending<Unit> {
    fun save(bagId: String, bag: UpdateFreezerBagRequest)
}

internal interface BagDiscard : Sending<Unit> {
    fun discard(bagId: String)
}

/** Sort des poches du congélateur, toutes ou aucune. La réponse : les poches sorties. */
internal interface Thawing : Sending<List<FreezerBagResponse>> {
    /** Les poches de l'option choisie dans la feuille, mises en évidence dans la liste quand elle est à côté. */
    var chosen: Set<String>

    fun thaw(bagIds: List<String>)
}

/** Remet au congélateur des poches qu'on vient de décongeler : possible pendant une heure. */
internal interface ThawUndo : Sending<Unit> {
    fun undo(bagIds: List<String>)
}
