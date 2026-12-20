package fr.candelaresi.serelina.persistence.schema

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.Role
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import java.time.Instant
import java.time.ZoneOffset

// Les types de colonnes de Serelina pour Exposed (le « DSL », l'équivalent de LINQ to SQL : les requêtes
// s'écrivent en Kotlin sur des tables décrites ici, et le compilateur vérifie noms de colonnes et types).
// Décision de Thomas du 2026-12-20 (B-105). Les tables elles-mêmes sont créées par les migrations Flyway,
// jamais par Exposed : ces objets ne font que les décrire.
//
// Chaque identifiant est lu et écrit directement dans son type (DDD léger) : une colonne `AccountId` ne
// se compare pas par erreur à un `HouseholdId`.

fun Table.accountId(name: String): Column<AccountId> = javaUUID(name).transform({ AccountId(it) }, { it.value })

fun Table.householdId(name: String): Column<HouseholdId> = javaUUID(name).transform({ HouseholdId(it) }, { it.value })

fun Table.personId(name: String): Column<PersonId> = javaUUID(name).transform({ PersonId(it) }, { it.value })

fun Table.invitationId(name: String): Column<InvitationId> = javaUUID(name).transform({ InvitationId(it) }, { it.value })

/** `parent` ou `caregiver` en base, [Role] en Kotlin. */
fun Table.role(name: String): Column<Role> = text(name).transform({ Role.trusted(it) }, { it.code })

/**
 * Un `timestamptz` lu et écrit comme un [Instant] (UTC). Passe par `OffsetDateTime` : le fuseau de la
 * machine ou de la session n'entre jamais en jeu (les tests tournent en `Asia/Kolkata` pour le vérifier).
 */
fun Table.instant(name: String): Column<Instant> =
    timestampWithTimeZone(name).transform({ it.toInstant() }, { it.atOffset(ZoneOffset.UTC) })
