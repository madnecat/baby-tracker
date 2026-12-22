package fr.candelaresi.serelina.app

// La table des routes et de leur accès (api.md : P, P+A, connecté, sans connexion, admin). Chaque carte qui ajoute une
// route l'ajoute ici : RouteTableTest échoue sinon, et AdminAccessTest essaie toutes celles de l'administration.

internal enum class Access { PUBLIC, HEALTH, DOCS, SIGNED_IN, PARENT, PARENT_OR_CAREGIVER, ADMIN }

internal val ROUTE_TABLE: Map<String, Access> = mapOf(
    "GET /v1/version" to Access.PUBLIC,
    "GET /health/live" to Access.HEALTH,
    "GET /health/ready" to Access.HEALTH,
    "GET /docs" to Access.DOCS,
    "GET /docs/openapi.json" to Access.DOCS,
    "GET /docs/oauth2-redirect.html" to Access.DOCS,
    // B-103 (comptes et connexion par e-mail).
    "POST /v1/auth/signup" to Access.PUBLIC,
    "POST /v1/auth/verify-email" to Access.PUBLIC,
    "POST /v1/auth/verify-email/resend" to Access.PUBLIC,
    "POST /v1/auth/password-reset" to Access.PUBLIC,
    "POST /v1/auth/password-reset/inspect" to Access.PUBLIC,
    "POST /v1/auth/password-reset/confirm" to Access.PUBLIC,
    "POST /v1/auth/login" to Access.PUBLIC,
    "POST /v1/auth/logout" to Access.SIGNED_IN,
    "POST /v1/auth/logout-others" to Access.SIGNED_IN,
    "GET /v1/me" to Access.SIGNED_IN,
    "POST /v1/me/password" to Access.SIGNED_IN,
    // B-105 (foyers, membres, rôles, invitations).
    "GET /v1/households/{householdId}" to Access.PARENT,
    "PATCH /v1/households/{householdId}/members/{accountId}" to Access.PARENT,
    "DELETE /v1/households/{householdId}/members/{accountId}" to Access.PARENT,
    "POST /v1/households/{householdId}/invitations" to Access.PARENT,
    "DELETE /v1/households/{householdId}/invitations/{invitationId}" to Access.PARENT,
    "POST /v1/invitations/inspect" to Access.PUBLIC,
    "POST /v1/invitations/accept" to Access.SIGNED_IN,
    // B-106 (enfants et fonctions à la carte).
    "POST /v1/households/{householdId}/persons" to Access.PARENT,
    "PATCH /v1/households/{householdId}/persons/{personId}" to Access.PARENT,
    "DELETE /v1/households/{householdId}/persons/{personId}" to Access.PARENT,
    "POST /v1/households/{householdId}/persons/{personId}/birth" to Access.PARENT,
    "PUT /v1/households/{householdId}/persons/{personId}/features/{feature}" to Access.PARENT,
    // B-107 (saisies et minuteurs, temps réel).
    "PUT /v1/households/{householdId}/events/{eventId}" to Access.PARENT_OR_CAREGIVER,
    "PATCH /v1/households/{householdId}/events/{eventId}" to Access.PARENT_OR_CAREGIVER,
    "DELETE /v1/households/{householdId}/events/{eventId}" to Access.PARENT_OR_CAREGIVER,
    "POST /v1/households/{householdId}/events/{eventId}/timer" to Access.PARENT_OR_CAREGIVER,
    "GET /v1/households/{householdId}/live" to Access.PARENT_OR_CAREGIVER,
    // B-108 : médicaments.
    "GET /v1/medication-presets" to Access.SIGNED_IN,
    "GET /v1/households/{householdId}/persons/{personId}/medications" to Access.PARENT_OR_CAREGIVER,
    "POST /v1/households/{householdId}/persons/{personId}/medications" to Access.PARENT,
    "PUT /v1/households/{householdId}/medications/{medicationId}" to Access.PARENT,
    "DELETE /v1/households/{householdId}/medications/{medicationId}" to Access.PARENT,
    // B-109 : croissance.
    "GET /v1/households/{householdId}/persons/{personId}/growth" to Access.PARENT,
    "POST /v1/households/{householdId}/persons/{personId}/growth" to Access.PARENT,
    "PUT /v1/households/{householdId}/persons/{personId}/growth/{measurementId}" to Access.PARENT,
    "DELETE /v1/households/{householdId}/persons/{personId}/growth/{measurementId}" to Access.PARENT,
    // B-111 : contractions (elles s'écrivent par les saisies).
    "GET /v1/households/{householdId}/persons/{personId}/contractions" to Access.PARENT,
    // B-110 : congélateur du foyer.
    "GET /v1/households/{householdId}/freezer" to Access.PARENT_OR_CAREGIVER,
    "PUT /v1/households/{householdId}/freezer/enabled" to Access.PARENT,
    "POST /v1/households/{householdId}/freezer/bags" to Access.PARENT,
    "PATCH /v1/households/{householdId}/freezer/bags/{bagId}" to Access.PARENT,
    "POST /v1/households/{householdId}/freezer/bags/{bagId}/discard" to Access.PARENT,
    "GET /v1/households/{householdId}/freezer/thaw-plan" to Access.PARENT_OR_CAREGIVER,
    "POST /v1/households/{householdId}/freezer/thaw" to Access.PARENT_OR_CAREGIVER,
    "POST /v1/households/{householdId}/freezer/unthaw" to Access.PARENT_OR_CAREGIVER,
    // B-112 : Aujourd'hui, Tendances, Journal, préférences d'affichage.
    "GET /v1/households/{householdId}/persons/{personId}/today" to Access.PARENT_OR_CAREGIVER,
    "GET /v1/households/{householdId}/persons/{personId}/trends" to Access.PARENT,
    "GET /v1/households/{householdId}/persons/{personId}/journal/day" to Access.PARENT,
    "GET /v1/households/{householdId}/persons/{personId}/journal/period" to Access.PARENT,
    "GET /v1/households/{householdId}/display-preferences" to Access.PARENT_OR_CAREGIVER,
    "PUT /v1/households/{householdId}/display-preferences" to Access.PARENT_OR_CAREGIVER,
    // B-113 : réglages, export, suppression du compte.
    "PATCH /v1/me" to Access.SIGNED_IN,
    "POST /v1/me/delete" to Access.SIGNED_IN,
    "PATCH /v1/households/{householdId}" to Access.PARENT,
    "GET /v1/households/{householdId}/export" to Access.PARENT,
    // B-114 : annonce et administration (AdminAccessTest essaie chaque route ADMIN de cette table).
    "GET /v1/announcement" to Access.PUBLIC,
    "GET /v1/admin/overview" to Access.ADMIN,
    "GET /v1/admin/households" to Access.ADMIN,
    "GET /v1/admin/server" to Access.ADMIN,
    "GET /v1/admin/actions" to Access.ADMIN,
    "GET /v1/admin/announcement" to Access.ADMIN,
    "PUT /v1/admin/announcement" to Access.ADMIN,
    "DELETE /v1/admin/announcement" to Access.ADMIN,
    "POST /v1/admin/accounts/search" to Access.ADMIN,
    "POST /v1/admin/accounts/{accountId}/block" to Access.ADMIN,
    "POST /v1/admin/accounts/{accountId}/unblock" to Access.ADMIN,
    "POST /v1/admin/accounts/{accountId}/delete" to Access.ADMIN,
)
