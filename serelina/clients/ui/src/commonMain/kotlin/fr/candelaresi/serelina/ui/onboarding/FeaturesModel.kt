package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.child.CONTRACTIONS
import fr.candelaresi.serelina.ui.child.ChildDraft
import fr.candelaresi.serelina.ui.child.PersonFeature
import fr.candelaresi.serelina.ui.flow.FormModel

// Ce que propose la création d'un enfant : des codes de fonctions.
internal val EssentialFeatures = listOf(PersonFeature.Breastfeeding, PersonFeature.Bottle, PersonFeature.Diapers, PersonFeature.Sleep, PersonFeature.Medication).map { it.code }
internal val OptionalFeatures = listOf(PersonFeature.Outings, PersonFeature.Growth).map { it.code }

/**
 * Crée l'enfant, puis règle ce qui sera suivi.
 *
 * Une fois créé, l'enfant est gardé ici et n'est **jamais** recréé : réessayer n'envoie que les réglages qui diffèrent
 * encore de ceux du serveur.
 */
internal class FeaturesModel(
    private val session: AccountSession,
    private val api: SerelinaApi,
    private val household: MeHousehold,
    private val child: ChildDraft,
) : FormModel<Unit>() {
    val expected = child.expected

    /** Les parents à qui proposer « Grossesse et contractions » : ceux qui ont un compte, tant que l'enfant est à venir. */
    val parents = if (expected) household.persons.filter { it.kind == "adult" && it.accountId != null } else emptyList()

    /** Ceux qui les suivent déjà, d'après le serveur. */
    private val tracking = parents.filter { CONTRACTIONS in it.features }.map { it.id }.toMutableSet()

    /** Les interrupteurs allumés à l'ouverture : des codes de fonctions pour l'enfant, des identifiants pour les parents. */
    val initialChoices: List<String> = EssentialFeatures + tracking

    private var created by mutableStateOf<MePerson?>(null)

    /** L'enfant existe mais un réglage a échoué : revenir en arrière en créerait un second. */
    var noWayBack by mutableStateOf(false)
        private set

    /** Revenir en arrière est interdit, y compris par le geste du téléphone. */
    val locked get() = sending || created != null

    fun confirm(chosen: Collection<String>) = send {
        val result = createThenSet(chosen)
        if (result is ApiResult.Failure && created != null) noWayBack = true
        result
    }

    /** « Passer » : l'enfant garde les réglages par défaut. S'il existe déjà, il n'y a plus rien à envoyer. */
    fun skip() = send {
        if (created == null) {
            val result = create()
            if (result is ApiResult.Failure) return@send result
        }
        finish()
    }

    private suspend fun create(): ApiResult<MePerson> {
        // Un envoi resté sans réponse, ou coupé par la fermeture de l'app, a pu créer l'enfant quand même.
        if (!session.refresh()) return ApiResult.Failure(ApiProblem.Unreachable)
        val persons = (session.state.value as? SessionState.SignedIn)?.me?.household?.persons.orEmpty()
        val result = persons.find(child::describes)?.let { ApiResult.Success(it) }
            ?: api.createChild(household.id, child.toRequest())
        if (result is ApiResult.Success) created = result.value
        return result
    }

    private suspend fun createThenSet(chosen: Collection<String>): ApiResult<Unit> {
        val child = created ?: when (val result = create()) {
            is ApiResult.Failure -> return result
            is ApiResult.Success -> result.value
        }
        for (feature in EssentialFeatures + OptionalFeatures) {
            val wanted = feature in chosen
            if (wanted == feature in (created ?: child).features) continue
            when (val result = api.setFeature(household.id, child.id, feature, wanted)) {
                is ApiResult.Failure -> return result
                is ApiResult.Success -> created = result.value
            }
        }
        for (parent in parents) {
            val wanted = parent.id in chosen
            if (wanted == parent.id in tracking) continue
            val result = api.setFeature(household.id, parent.id, CONTRACTIONS, wanted)
            if (result is ApiResult.Failure) return result
            if (wanted) tracking += parent.id else tracking -= parent.id
        }
        return finish()
    }

    /** Les onglets doivent connaître l'enfant. S'ils ne l'apprennent pas ici, le temps réel le leur dira. */
    private suspend fun finish(): ApiResult<Unit> {
        session.refresh()
        return ApiResult.Success(Unit)
    }
}
