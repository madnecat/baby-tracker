package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** La croissance d'un enfant : ce qu'elle lit, et ce qu'elle change. Vient du serveur, ou de la page de démonstration. */
internal class GrowthSession(
    val person: MePerson,
    val reader: GrowthReader,
    /** Ajouter et corriger. */
    val changes: MeasureForm,
    /** Supprimer : à part, la question remplace la feuille qui corrige. */
    val removal: MeasureRemoval,
    val reference: ReferenceForm,
)

internal interface GrowthReader {
    val growth: StateFlow<Resource<GrowthResponse>>

    fun retry()
}

/** La réponse : l'identifiant de la mesure. */
internal interface MeasureForm : Sending<String> {
    /** [id] : `null` pour une nouvelle mesure. */
    fun save(id: String?, measurement: GrowthMeasurementRequest)
}

internal interface MeasureRemoval : Sending<String> {
    fun remove(id: String)
}

/** « Quelle référence ? », pour un enfant dont le sexe n'est pas précisé (planche H4.7). */
internal interface ReferenceForm : Sending<ChildSex> {
    fun choose(reference: ChildSex)
}
