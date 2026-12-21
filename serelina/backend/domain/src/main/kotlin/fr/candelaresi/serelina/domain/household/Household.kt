package fr.candelaresi.serelina.domain.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId

/**
 * Un foyer et ses membres : l'objet métier `Household` (B-105 ; docs/v1/audit-ddd.md, « DDD léger »).
 *
 * Il garde la règle qui doit toujours tenir : **un foyer a toujours au moins un parent**. Changer un
 * rôle ou retirer un membre passe par ici ; le service charge le foyer (verrouillé, pour que deux parents
 * qui se retirent l'un l'autre en même temps ne laissent pas un foyer sans parent), appelle ces
 * fonctions, puis enregistre. Ni base ni HTTP ici.
 */
data class Household(val id: HouseholdId, val members: List<Member>) {
    data class Member(val accountId: AccountId, val role: Role)

    fun roleOf(accountId: AccountId): Role? = members.firstOrNull { it.accountId == accountId }?.role

    fun isMember(accountId: AccountId): Boolean = roleOf(accountId) != null

    /** `PATCH …/members/{accountId}` : le nouveau rôle de [target], si le foyer garde un parent. */
    fun changeRole(target: AccountId, role: Role): MemberChange {
        val current = roleOf(target) ?: return MemberChange.NotMember
        if (current == role) return MemberChange.Unchanged
        val after = members.map { if (it.accountId == target) it.copy(role = role) else it }
        return if (after.none { it.role == Role.PARENT }) MemberChange.LastParent else MemberChange.Done(copy(members = after))
    }

    /** `DELETE …/members/{accountId}` : [target] quitte le foyer, s'il n'en est pas le dernier parent. */
    fun remove(target: AccountId): MemberChange {
        if (!isMember(target)) return MemberChange.NotMember
        val after = members.filterNot { it.accountId == target }
        return if (after.none { it.role == Role.PARENT }) MemberChange.LastParent else MemberChange.Done(copy(members = after))
    }

    /**
     * `POST /me/delete` (B-113) : ce que devient le foyer quand le compte [target] est supprimé. À la différence
     * de [remove], le dernier parent peut partir : le foyer est alors supprimé en entier (H6.11). `null` si
     * [target] n'est pas membre.
     */
    fun closeAccount(target: AccountId): AccountClosure? {
        if (!isMember(target)) return null
        val others = members.filterNot { it.accountId == target }
        return if (others.any { it.role == Role.PARENT }) {
            AccountClosure.HouseholdStays
        } else {
            AccountClosure.HouseholdEnds(others.map { it.accountId })
        }
    }

    /**
     * Seul un parent gère les membres et les invitations. Revérifié sous le verrou du foyer : un parent
     * passé aidant entre-temps ne peut plus rien changer.
     */
    fun canManage(accountId: AccountId): Boolean = roleOf(accountId)?.managesHousehold == true
}

/** Le résultat d'un changement de membre. */
sealed interface MemberChange {
    data class Done(val household: Household) : MemberChange
    /** Le rôle demandé est déjà le sien : rien à faire. */
    data object Unchanged : MemberChange
    data object NotMember : MemberChange
    /** Le foyer n'aurait plus de parent (`LAST_PARENT`). */
    data object LastParent : MemberChange
}

/** Ce que devient le foyer d'un compte supprimé ([Household.closeAccount]). */
sealed interface AccountClosure {
    /** Il reste un parent : le foyer et les saisies des enfants restent. */
    data object HouseholdStays : AccountClosure

    /** Plus de parent : le foyer part en entier. [caregivers] perdent ce foyer et en retrouvent un, vide, à eux. */
    data class HouseholdEnds(val caregivers: List<AccountId>) : AccountClosure
}
