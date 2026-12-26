package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.AnnouncementResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.CreateInvitationRequest
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerBagsResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.InvitationTokenRequest
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.PasswordResetInspectRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectResponse
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SetFeatureRequest
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.TimerActionRequest
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.contract.TrendsResponse
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.contract.VersionResponse

/**
 * Les appels à l'API, un par route du contrat (docs/v1/api.md). Chaque carte d'écran ajoute les siens : une ligne chacun.
 *
 * Ceux qui ouvrent ou ferment la session sont dans [AccountSession].
 */
internal class SerelinaApi(private val client: ApiClient) {
    /** Sans connexion. `suspend` se lit comme `async` en C#. */
    suspend fun version(): ApiResult<VersionResponse> = client.get(ApiPaths.VERSION)

    /** L'annonce en cours, ou `null`. Sans connexion. */
    suspend fun announcement(language: String): ApiResult<AnnouncementResponse> =
        client.get("${ApiPaths.ANNOUNCEMENT}?language=$language")

    // Le compte, sans connexion. Le serveur répond pareil que l'adresse soit inscrite ou non.
    suspend fun signup(request: SignupRequest): ApiResult<Unit> = client.post(ApiPaths.AUTH_SIGNUP, request)

    suspend fun resendVerification(email: String): ApiResult<Unit> =
        client.post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND, ResendVerificationRequest(email))

    suspend fun requestPasswordReset(email: String): ApiResult<Unit> =
        client.post(ApiPaths.AUTH_PASSWORD_RESET, PasswordResetRequest(email))

    /** L'adresse à qui appartient le lien, sans l'utiliser. */
    suspend fun inspectPasswordReset(token: String): ApiResult<PasswordResetInspectResponse> =
        client.post(ApiPaths.AUTH_PASSWORD_RESET_INSPECT, PasswordResetInspectRequest(token))

    // Le compte connecté. Le changer, le supprimer : [AccountSession].
    /** Ferme les autres sessions du compte ; celle-ci reste ouverte. */
    suspend fun changePassword(current: String, new: String): ApiResult<Unit> =
        client.post(ApiPaths.ME_PASSWORD, ChangePasswordRequest(current, new))

    suspend fun logoutOthers(): ApiResult<Unit> = client.post(ApiPaths.AUTH_LOGOUT_OTHERS)

    suspend fun inspectInvitation(token: String): ApiResult<InvitationInspectResponse> =
        client.post(ApiPaths.INVITATIONS_INSPECT, InvitationTokenRequest(token))

    // Le foyer. Parents seulement.
    suspend fun household(householdId: String): ApiResult<HouseholdResponse> = client.get(ApiPaths.HOUSEHOLD.with(householdId))

    /** La plage de nuit, ou le fuseau. */
    suspend fun changeHousehold(householdId: String, changes: UpdateHouseholdRequest): ApiResult<HouseholdResponse> =
        client.patch(ApiPaths.HOUSEHOLD.with(householdId), changes)

    /** Tout le foyer dans un fichier. [format] : `csv` ou `json`. */
    suspend fun export(householdId: String, format: String): ApiResult<ByteArray> =
        client.download(ApiPaths.HOUSEHOLD_EXPORT.with(householdId) + "?format=$format")

    suspend fun createChild(householdId: String, child: CreateChildRequest): ApiResult<MePerson> =
        client.post(ApiPaths.HOUSEHOLD_PERSONS.with(householdId), child)

    suspend fun setFeature(householdId: String, personId: String, feature: String, enabled: Boolean): ApiResult<MePerson> =
        client.put(ApiPaths.HOUSEHOLD_PERSON_FEATURE.with(householdId, personId, feature), SetFeatureRequest(enabled))

    /** Le jour J : l'enfant à venir est né. */
    suspend fun recordBirth(householdId: String, personId: String, birth: BirthRequest): ApiResult<MePerson> =
        client.post(ApiPaths.HOUSEHOLD_PERSON_BIRTH.with(householdId, personId), birth)

    suspend fun createInvitation(householdId: String, role: String): ApiResult<CreateInvitationResponse> =
        client.post(ApiPaths.HOUSEHOLD_INVITATIONS.with(householdId), CreateInvitationRequest(role))

    suspend fun cancelInvitation(householdId: String, invitationId: String): ApiResult<Unit> =
        client.delete(ApiPaths.HOUSEHOLD_INVITATION.with(householdId, invitationId))

    /** Retirer un membre, ou quitter le foyer. Sans effet sur le dernier parent. */
    suspend fun removeMember(householdId: String, accountId: String): ApiResult<Unit> =
        client.delete(ApiPaths.HOUSEHOLD_MEMBER.with(householdId, accountId))

    /** Supprime le profil d'un enfant et toutes ses données. */
    suspend fun removeChild(householdId: String, personId: String): ApiResult<Unit> =
        client.delete(ApiPaths.HOUSEHOLD_PERSON.with(householdId, personId))

    // Aujourd'hui, et ce que ce compte choisit d'y voir.
    suspend fun today(householdId: String, personId: String): ApiResult<TodayResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_TODAY.with(householdId, personId))

    suspend fun displayPreferences(householdId: String): ApiResult<DisplayPreferencesBody> =
        client.get(ApiPaths.HOUSEHOLD_DISPLAY_PREFERENCES.with(householdId))

    suspend fun changeDisplayPreferences(householdId: String, changes: PatchDisplayPreferencesRequest): ApiResult<DisplayPreferencesBody> =
        client.patch(ApiPaths.HOUSEHOLD_DISPLAY_PREFERENCES.with(householdId), changes)

    // Les saisies. L'identifiant vient de l'app : renvoyer la même ne crée pas de doublon.
    suspend fun putEvent(householdId: String, eventId: String, event: PutEventRequest): ApiResult<EventResponse> =
        client.put(ApiPaths.HOUSEHOLD_EVENT.with(householdId, eventId), event)

    suspend fun patchEvent(householdId: String, eventId: String, changes: PatchEventRequest): ApiResult<EventResponse> =
        client.patch(ApiPaths.HOUSEHOLD_EVENT.with(householdId, eventId), changes)

    suspend fun deleteEvent(householdId: String, eventId: String): ApiResult<Unit> = client.delete(ApiPaths.HOUSEHOLD_EVENT.with(householdId, eventId))

    suspend fun timer(householdId: String, eventId: String, action: TimerActionRequest): ApiResult<EventResponse> =
        client.post(ApiPaths.HOUSEHOLD_EVENT_TIMER.with(householdId, eventId), action)

    // Le Journal. Parents seulement.
    suspend fun journalDay(householdId: String, personId: String, date: String, type: String?): ApiResult<JournalDayResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_DAY.with(householdId, personId) + "?date=$date" + type?.let { "&type=$it" }.orEmpty())

    /** [types] : séparés par des virgules. */
    suspend fun journalWeek(householdId: String, personId: String, start: String, types: String): ApiResult<JournalPeriodResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_PERIOD.with(householdId, personId) + "?view=week&start=$start&types=$types")

    suspend fun journalMonth(householdId: String, personId: String, start: String, measure: String): ApiResult<JournalPeriodResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_PERIOD.with(householdId, personId) + "?view=month&start=$start&measure=$measure")

    /** Les séries, et celle de [seriesId] en détail ; `null`, la plus récente. */
    suspend fun contractions(householdId: String, personId: String, seriesId: String?): ApiResult<ContractionsResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_CONTRACTIONS.with(householdId, personId) + seriesId?.let { "?series=$it" }.orEmpty())

    // Les Tendances et la croissance. Parents seulement.
    /** [chart] : ce graphique seul ; `null`, ceux que ce compte a choisis. */
    suspend fun trends(householdId: String, personId: String, period: String, chart: String? = null): ApiResult<TrendsResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_TRENDS.with(householdId, personId) + "?period=$period" + chart?.let { "&chart=$it" }.orEmpty())

    suspend fun growth(householdId: String, personId: String): ApiResult<GrowthResponse> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_GROWTH.with(householdId, personId))

    suspend fun addMeasurement(householdId: String, personId: String, measurement: GrowthMeasurementRequest): ApiResult<GrowthMeasurementResponse> =
        client.post(ApiPaths.HOUSEHOLD_PERSON_GROWTH.with(householdId, personId), measurement)

    suspend fun changeMeasurement(householdId: String, personId: String, measurementId: String, measurement: GrowthMeasurementRequest): ApiResult<GrowthMeasurementResponse> =
        client.put(ApiPaths.HOUSEHOLD_PERSON_GROWTH_MEASUREMENT.with(householdId, personId, measurementId), measurement)

    suspend fun removeMeasurement(householdId: String, personId: String, measurementId: String): ApiResult<Unit> =
        client.delete(ApiPaths.HOUSEHOLD_PERSON_GROWTH_MEASUREMENT.with(householdId, personId, measurementId))

    suspend fun changeChild(householdId: String, personId: String, changes: UpdateChildRequest): ApiResult<MePerson> =
        client.patch(ApiPaths.HOUSEHOLD_PERSON.with(householdId, personId), changes)

    // Les médicaments d'une personne. Les changer : parents seulement.
    suspend fun medications(householdId: String, personId: String): ApiResult<List<MedicationResponse>> =
        client.get(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS.with(householdId, personId))

    suspend fun addMedication(householdId: String, personId: String, card: MedicationRequest): ApiResult<MedicationResponse> =
        client.post(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS.with(householdId, personId), card)

    suspend fun changeMedication(householdId: String, medicationId: String, card: MedicationRequest): ApiResult<MedicationResponse> =
        client.put(ApiPaths.HOUSEHOLD_MEDICATION.with(householdId, medicationId), card)

    suspend fun removeMedication(householdId: String, medicationId: String): ApiResult<Unit> =
        client.delete(ApiPaths.HOUSEHOLD_MEDICATION.with(householdId, medicationId))

    // Le congélateur du foyer.
    suspend fun freezer(householdId: String): ApiResult<FreezerResponse> = client.get(ApiPaths.HOUSEHOLD_FREEZER.with(householdId))

    suspend fun freezeBag(householdId: String, bag: CreateFreezerBagRequest): ApiResult<FreezerBagResponse> =
        client.post(ApiPaths.HOUSEHOLD_FREEZER_BAGS.with(householdId), bag)

    suspend fun changeBag(householdId: String, bagId: String, changes: UpdateFreezerBagRequest): ApiResult<FreezerBagResponse> =
        client.patch(ApiPaths.HOUSEHOLD_FREEZER_BAG.with(householdId, bagId), changes)

    suspend fun discardBag(householdId: String, bagId: String): ApiResult<FreezerBagResponse> =
        client.post(ApiPaths.HOUSEHOLD_FREEZER_BAG_DISCARD.with(householdId, bagId))

    /** Quelles poches sortir pour un biberon de [targetMl]. */
    suspend fun thawPlan(householdId: String, targetMl: Int): ApiResult<ThawPlanResponse> =
        client.get(ApiPaths.HOUSEHOLD_FREEZER_THAW_PLAN.with(householdId) + "?targetMl=$targetMl")

    suspend fun thawBags(householdId: String, bagIds: List<String>): ApiResult<FreezerBagsResponse> =
        client.post(ApiPaths.HOUSEHOLD_FREEZER_THAW.with(householdId), FreezerBagIdsRequest(bagIds))

    suspend fun unthawBags(householdId: String, bagIds: List<String>): ApiResult<FreezerBagsResponse> =
        client.post(ApiPaths.HOUSEHOLD_FREEZER_UNTHAW.with(householdId), FreezerBagIdsRequest(bagIds))
}
