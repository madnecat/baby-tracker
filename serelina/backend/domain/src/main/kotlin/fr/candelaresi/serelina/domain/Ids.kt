package fr.candelaresi.serelina.domain

import java.util.UUID

// Les identifiants typés (DDD léger, docs/v1/audit-ddd.md ; décision de Thomas du 2026-12-15).
//
// Un `value class` Kotlin ne coûte rien à l'exécution (c'est un UUID), mais le compilateur ne laisse
// plus passer un identifiant de compte là où on attend un foyer. C'est important pour la règle par
// ligne : `Database.inHousehold(HouseholdId)` ne peut pas recevoir un `AccountId` par erreur.
// Chaque carte ajoute les siens (`EventId`, `MedicationId`…).

@JvmInline
value class AccountId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = AccountId(UUID.randomUUID())
    }
}

@JvmInline
value class HouseholdId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = HouseholdId(UUID.randomUUID())
    }
}

@JvmInline
value class PersonId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = PersonId(UUID.randomUUID())
    }
}

@JvmInline
value class InvitationId(val value: UUID) {
    override fun toString(): String = value.toString()

    companion object {
        fun random() = InvitationId(UUID.randomUUID())
    }
}
