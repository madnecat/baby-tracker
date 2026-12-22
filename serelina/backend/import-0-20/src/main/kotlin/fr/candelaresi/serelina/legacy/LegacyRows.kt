package fr.candelaresi.serelina.legacy

// Un foyer de la 0.20 tel que son fichier SQLite le contient (server/schema.sql, version 8), sans rien interpréter :
// les valeurs sont converties et vérifiées par `HouseholdConversion`. Aucun `toString` ne montre de donnée.

class LegacyUser(
    val id: Long,
    val username: String,
    val displayName: String,
    val passwordHash: String,
    val language: String?,
    val theme: String?,
    val createdAt: String,
)

class LegacyChild(val name: String, val dateOfBirth: String, val sex: String)

class LegacyEvent(
    val id: Long,
    val type: String,
    val startedAt: String,
    val endedAt: String?,
    val details: String,
    val createdBy: Long,
    val createdAt: String,
    val updatedAt: String,
)

class LegacyGrowth(
    val id: Long,
    val measuredAt: String,
    val weightKg: Double?,
    val heightCm: Double?,
    val headCircumferenceCm: Double?,
    val notes: String?,
    val createdBy: Long,
    val createdAt: String,
)

class LegacyBag(
    val id: Long,
    val reference: Int,
    val quantityMl: Int,
    val frozenOn: String,
    val expiresOn: String,
    val status: String,
    val usedAt: String?,
    val notes: String?,
    val createdBy: Long?,
    val createdAt: String,
)

class LegacyHousehold(
    val users: List<LegacyUser>,
    val child: LegacyChild?,
    val momUserId: Long?,
    val hideContractions: Boolean,
    val events: List<LegacyEvent>,
    val growth: List<LegacyGrowth>,
    val bags: List<LegacyBag>,
    /** Les premières fois : pas reprises en v1.0 (P-03), seulement comptées pour le compte rendu. */
    val milestones: Int,
)
