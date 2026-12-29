package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AccountRules
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.person.Child
import fr.candelaresi.serelina.domain.person.ChildResult
import fr.candelaresi.serelina.domain.person.Sex
import java.time.Instant

/** Un parent repris : son compte complet, et l'identifiant de sa fiche adulte, tiré d'avance pour lui rattacher des saisies. */
class ConvertedParent(val legacyId: Long, val account: Account, val person: PersonId, val createdAt: Instant)

/** Les parents, « Maman » et l'enfant (migration-0.20.md, « Niveau central », « Personnes et fonctions »). */
internal class PeopleConversion(private val household: LegacyHousehold, private val request: ImportRequest, private val problems: Problems) {
    private val mapping = request.mapping

    /** Les parents repris, dans l'ordre de la 0.20. Chaque parent a une adresse ou `-` : aucun oubli possible. */
    fun parents(): List<ConvertedParent> {
        val known = household.users.map { it.username }.toSet()
        if (mapping.emails.keys.any { it !in known }) {
            problems.add(LegacyTable.USERS, null, "un identifiant donné n'existe pas dans ce foyer (bon foyer ? faute de frappe ?)")
        }
        household.users.filter { it.username !in mapping.emails }.forEach {
            problems.add(LegacyTable.USERS, it.id, "ce parent n'a ni adresse ni « - »")
        }
        val parents = household.users.mapNotNull { user ->
            val email = mapping.emails[user.username] ?: return@mapNotNull null
            problems.collect(LegacyTable.USERS, user.id) {
                ConvertedParent(user.id, user.account(email), PersonId.random(), legacyInstant(user.createdAt, "created_at"))
            }
        }
        if (household.users.none { mapping.emails[it.username] != null }) problems.add(LegacyTable.USERS, null, "il faut au moins un parent repris")
        return parents
    }

    /** Un compte complet dès l'import : adresse confirmée et consentement santé (décisions de Thomas du 2026-12-14). */
    private fun LegacyUser.account(email: EmailAddress): Account {
        val name = AccountRules.normalizeDisplayName(displayName)
        if (!AccountRules.isValidDisplayName(name)) reject("display_name : prénom vide, trop long ou pas valable")
        if (!BCRYPT.matches(passwordHash)) reject("password_hash : format inconnu")
        return Account(
            id = AccountId.random(),
            email = email,
            emailVerifiedAt = request.now,
            passwordHash = passwordHash,
            displayName = name,
            language = language ?: "en",
            units = "metric",
            theme = theme,
            healthConsentAt = request.now,
            consentVersion = null, // accord donné par écrit, hors de l'app (migration-0.20.md)
            blockedAt = null,
        )
    }

    /**
     * Le parent à qui va l'onglet « Maman » : celui de `maman=`, sinon celui des réglages de la 0.20. `null` si
     * personne n'est désigné ou repris ; c'est un refus seulement si le foyer a des données « Maman » ([needed]).
     */
    fun mom(parents: List<ConvertedParent>, needed: Boolean): ConvertedParent? {
        val chosen = mapping.mom?.let { name -> household.users.firstOrNull { it.username == name } }
        if (mapping.mom != null && chosen == null) {
            problems.add(LegacyTable.USERS, null, "maman= : cet identifiant n'existe pas dans ce foyer")
            return null
        }
        val designated = chosen
            ?: household.users.firstOrNull { it.id == household.momUserId }
            ?: household.users.firstOrNull().takeIf { mapping.isRehearsal }
        if (designated == null) {
            if (needed) problems.add(LegacyTable.USERS, null, "données « Maman » sans parent désigné : ajouter la ligne maman=<identifiant>")
            return null
        }
        // Repris, mais refusé pour une autre raison (déjà signalée) : pas de second message.
        val hasEmail = mapping.emails[designated.username] != null
        if (needed && !hasEmail) problems.add(LegacyTable.USERS, designated.id, "ce parent a les données « Maman » : il lui faut une adresse, ou maman=<autre parent>")
        return parents.firstOrNull { it.legacyId == designated.id }
    }

    /** L'enfant ; `null` si le foyer n'en a pas. Une date dans le futur est une date prévue : l'enfant est « à venir ». */
    fun child(hasRecords: Boolean): Child? {
        val legacy = household.child
        if (legacy == null) {
            if (hasRecords) problems.add(LegacyTable.CHILD, null, "pas d'enfant, mais des saisies d'enfant")
            return null
        }
        return problems.collect(LegacyTable.CHILD, null) {
            val date = legacyDate(legacy.dateOfBirth, "date_of_birth")
            val today = mapping.timezone.today(request.now)
            val expected = date > today
            if (expected && hasRecords) reject("date de naissance dans le futur, mais des saisies d'enfant")
            val sex = Sex.parse(legacy.sex) ?: reject("sex : inconnu")
            val result = Child.create(PersonId.random(), legacy.name, sex, date.takeUnless { expected }, date.takeIf { expected }, growthReference = null, today = today)
            when (result) {
                is ChildResult.Valid -> result.child
                is ChildResult.Invalid -> reject("enfant refusé par la v1.0 : ${result.problem.field} (${result.problem})")
            }
        }
    }

    private companion object {
        val BCRYPT = Regex("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")
    }
}
