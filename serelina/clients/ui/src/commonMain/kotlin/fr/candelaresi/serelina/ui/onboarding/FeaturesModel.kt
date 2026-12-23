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
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel

// Les codes des fonctions à la carte (api.md).
internal val EssentialFeatures = listOf("breastfeeding", "bottle", "diapers", "sleep", "medication_temperature")
internal val OptionalFeatures = listOf("outings", "growth")
internal const val CONTRACTIONS = "contractions"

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
    private var unanswered = false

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
        val result = createdUnseen()?.let { ApiResult.Success(it) } ?: api.createChild(household.id, child.toRequest())
        unanswered = result.problem is ApiProblem.Unreachable
        if (result is ApiResult.Success) created = result.value
        return result
    }

    /** L'enfant d'un envoi resté sans réponse : le serveur l'a peut-être créé quand même. */
    private suspend fun createdUnseen(): MePerson? {
        if (!unanswered || !session.refresh()) return null
        val known = household.persons.map { it.id }
        val persons = (session.state.value as? SessionState.SignedIn)?.me?.household?.persons.orEmpty()
        return persons.find { it.id !in known && child.describes(it) }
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
