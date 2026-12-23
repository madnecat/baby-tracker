package fr.candelaresi.serelina.ui.log

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.event.start
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

/** Au-delà, un nouvel appui parle d'une nouvelle saisie, ou au moins d'une nouvelle heure. */
private val RETRY_FOR = 5.minutes

/**
 * Envoie une saisie, et la renvoie sans doublon quand la réponse s'est perdue. [now] : l'heure du serveur, jamais en
 * avance sur lui.
 */
internal class EntrySender(private val api: SerelinaApi, private val key: PersonKey, private val now: () -> Instant) {
    private class Attempt(val draft: EntryDraft, val request: PutEventRequest, val sentAt: Instant)

    private var last: Attempt? = null

    /** Vrai si l'essai resté sans réponse vient d'avoir lieu : renvoyer la même saisie, à la même heure, est ce qu'on veut. */
    fun justTried(draftId: String): Boolean = last?.takeIf { it.draft.id == draftId }?.let { now() - it.sentAt < RETRY_FOR } == true

    /** L'heure du dernier essai de cette saisie, dont on n'a pas eu la réponse. */
    fun triedAt(draftId: String): Instant? = last?.takeIf { it.draft.id == draftId }?.let { Instant.parse(it.request.startedAt) }

    suspend fun send(draft: EntryDraft): ApiResult<EventResponse> {
        // Rien n'a changé depuis l'essai d'avant : la même heure, même pour « Maintenant ». Longtemps après, « Maintenant » est l'heure de l'appui.
        val request = last?.takeIf { it.draft == draft && justTried(draft.id) }?.request ?: draft.toRequest(key.personId, now())
        // L'heure du premier essai : réessayer sans fin ne prolonge pas le délai.
        last = Attempt(draft, request, last?.takeIf { it.request == request }?.sentAt ?: now())
        val result = api.putEvent(key.householdId, draft.id, request)
        // Un essai d'avant était arrivé, et la feuille a changé depuis : le serveur a rendu l'ancienne saisie.
        val outdated = (result as? ApiResult.Success)?.value?.takeUnless { it.matches(request) }
        val final = if (outdated == null) result else api.patchEvent(key.householdId, draft.id, correction(request, outdated))
        if (final.problem != ApiProblem.Unreachable) last = null
        return final
    }
}

/** Ce qu'une feuille laisse vide, et qu'un essai d'avant avait rempli. */
private val Optional = setOf("contents", "consistency")

private fun EventResponse.matches(request: PutEventRequest): Boolean =
    start == Instant.parse(request.startedAt) && request.details.all { (name, value) -> same(details[name], value) } && leftovers(request).isEmpty()

private fun EventResponse.leftovers(request: PutEventRequest) = (details.keys - request.details.keys) intersect Optional

private fun correction(request: PutEventRequest, event: EventResponse) = PatchEventRequest(
    startedAt = request.startedAt,
    details = JsonObject(request.details + event.leftovers(request).associateWith { JsonNull }),
)

/** `3` et `3.0` sont la même dose. */
private fun same(one: JsonElement?, other: JsonElement): Boolean =
    one == other || (one as? JsonPrimitive)?.doubleOrNull?.let { it == (other as? JsonPrimitive)?.doubleOrNull } == true
