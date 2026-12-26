package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PendingInvitation
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.household.ChildRemoval
import fr.candelaresi.serelina.ui.household.FeatureSwitches
import fr.candelaresi.serelina.ui.household.HouseholdReader
import fr.candelaresi.serelina.ui.household.HouseholdSession
import fr.candelaresi.serelina.ui.household.InvitationCancel
import fr.candelaresi.serelina.ui.household.MemberRemoval
import fr.candelaresi.serelina.ui.household.ProfileForm
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.onboarding.CONTRACTIONS
import fr.candelaresi.serelina.ui.onboarding.InviteRole
import fr.candelaresi.serelina.ui.onboarding.Inviting
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.platform.MailApp
import fr.candelaresi.serelina.ui.platform.ScanResult
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Les enfants et les parents de la page de démonstration, qu'on peut changer. */
internal class SamplePersons(initial: List<MePerson>) {
    var all by mutableStateOf(initial)
        private set

    fun update(id: String, change: (MePerson) -> MePerson) {
        all = all.map { if (it.id == id) change(it) else it }
    }

    fun remove(id: String) {
        all = all.filter { it.id != id }
    }
}

/** Le Foyer de la page de démonstration : tout y marche, sauf ajouter un enfant et scanner. [me] : le compte connecté. */
internal class SampleHousehold(private val persons: SamplePersons, private val me: String, clock: HouseholdClock) : HouseholdReader {
    private val now = clock.now()
    private val flow = MutableStateFlow(
        Resource(
            HouseholdResponse(
                "foyer",
                clock.timeZone.id,
                "19:00",
                "07:00",
                emptyList(),
                listOf(
                    HouseholdMember(me, "Thomas", "parent", "2025-09-02T08:00:00Z", 214),
                    HouseholdMember("mom", "Maman", "parent", "2025-09-02T09:00:00Z", 301),
                    HouseholdMember("nanny", "Nounou", "caregiver", "2025-10-14T08:00:00Z", 126),
                ),
                listOf(PendingInvitation("invitation", "caregiver", (now - 2.days).toString(), (now + 5.days).toString())),
            ),
        ),
    )
    override val household: StateFlow<Resource<HouseholdResponse>> = flow

    override fun retry() = Unit

    private fun update(change: (HouseholdResponse) -> HouseholdResponse) {
        flow.value = Resource(change(flow.value.value!!))
    }

    val session = HouseholdSession(this, Cancel(), Profile(), Profile(), ChildLeaves(), MemberLeaves(), Features(), inviting = { remember { SampleInviting() } })

    private inner class Cancel : SampleSending<String>(), InvitationCancel {
        override fun cancel(invitationId: String) {
            update { it.copy(invitations = it.invitations.filter { invitation -> invitation.id != invitationId }) }
            done = invitationId
        }
    }

    private inner class Profile : SampleSending<Unit>(), ProfileForm {
        override val sentFor: String? = null
        override val sent: UpdateChildRequest? = null

        override fun change(personId: String, changes: UpdateChildRequest) {
            persons.update(personId) {
                it.copy(
                    displayName = (changes.displayName ?: it.displayName)?.ifEmpty { null },
                    birthDate = changes.birthDate ?: it.birthDate,
                    dueDate = changes.dueDate ?: it.dueDate,
                    sex = changes.sex ?: it.sex,
                )
            }
            done = Unit
        }
    }

    private inner class ChildLeaves : SampleSending<Unit>(), ChildRemoval {
        override fun remove(personId: String, hideContractionsOf: List<String>) {
            persons.remove(personId)
            hideContractionsOf.forEach { id -> persons.update(id) { it.copy(features = it.features - CONTRACTIONS) } }
            done = Unit
        }
    }

    private inner class MemberLeaves : SampleSending<Unit>(), MemberRemoval {
        override fun remove(accountId: String) {
            // Quitter le foyer viderait la démonstration.
            if (accountId != me) {
                update { it.copy(members = it.members.filter { member -> member.accountId != accountId }) }
                persons.all.find { it.accountId == accountId }?.let { persons.remove(it.id) }
            }
            done = Unit
        }
    }

    private inner class Features : FeatureSwitches {
        override val problem: ApiProblem? = null

        override fun isOn(person: MePerson, feature: String) = feature in person.features

        override fun set(person: MePerson, feature: String, on: Boolean) =
            persons.update(person.id) { it.copy(features = if (on) it.features + feature else it.features - feature) }

        override fun opened() = Unit
    }
}

private class SampleInviting : Inviting {
    override var role by mutableStateOf(InviteRole.Parent)
        private set
    override val problem: ApiProblem? = null
    override val invitation get() = CreateInvitationResponse(role.code, "https://example.test/invitation#token=${role.code}", role.code, "2025-12-09T08:00:00Z")

    override fun choose(role: InviteRole) {
        this.role = role
    }

    override fun keepShared() = Unit

    override fun renew() = Unit
}

/** Rien ne sort de la page de démonstration. */
internal object SampleDevice : Device {
    override fun mailApps(): List<MailApp> = emptyList()
    override val canScan = false
    override suspend fun scanQrCode(): ScanResult = ScanResult.Cancelled
    override val canShare = false
    override fun share(text: String) = Unit
    override fun copy(text: String) = Unit
    override val reducedMotion = false
}
