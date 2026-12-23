---
name: serelina-backend
description: Conventions du backend Serelina v1.0 (Kotlin, Ktor, PostgreSQL, dossier serelina/). À lire avant d'écrire ou de relire du code dans serelina/ : où va une règle métier, comment logger, comment renvoyer une erreur, comment tester.
---

# Conventions du backend Serelina v1.0

Code lisible plutôt que malin : Thomas découvre Kotlin, Gradle et Ktor. Chaque fichier a un commentaire
d'en-tête en français qui dit à quoi il sert et renvoie au doc de `docs/v1/` qui le décide.

## Où va le code

| Ce que c'est | Où | Jamais dans |
|---|---|---|
| Une règle métier (prochaine dose, congélateur, jours, minuteurs…) | `backend/domain`, avec ses tests | `shared`, un client, une route, une requête SQL |
| Un format de requête ou de réponse, un code d'erreur, un chemin | `shared/api-contract` : classes de données, énumérations, constantes | — (aucune fonction, aucun calcul) |
| SQL, tables, migrations, dépôts | `backend/persistence` | `domain`, `app` |
| Route, plugin Ktor, options, e-mails | `backend/app` | — |
| Un écran des apps | `clients/ui`, un paquet par écran ; appels HTTP dans `ui/api`, couleurs et styles dans `ui/theme` ; `internal` par défaut | `clients/android`, `ios`, `web` (des coquilles). Aucune règle métier |

`architecture-tests` fait échouer la CI si une dépendance interdite apparaît.

## DDD léger (docs/v1/audit-ddd.md, décision du 2026-12-15)

- **Identifiants typés** : `AccountId`, `HouseholdId`, `PersonId`… (`@JvmInline value class` dans `domain`), jamais un `UUID` nu hors de `persistence`. `EmailAddress` ne se construit que valide.
- **Un objet métier seulement là où des règles doivent toujours tenir** : `Account`, `Household` (B-105), `Timer` (B-107), `Freezer` (B-110). Il vit dans `domain`, sans base ni HTTP.
- **Un calcul** (prochaine dose, séries de contractions, sommeil) : une fonction pure dans `domain`, pas un objet.
- **Une saisie simple** (couche, biberon, mesure) : pas d'objet métier, la requête SQL suffit.
- **Un `if` sur l'état métier** (confirmé, bloqué, rôle, minuteur en pause…) va dans `domain`, pas dans un service de `app`.
- **Les services de `app` restent minces** : ouvrir la transaction (`database.inHousehold` …), charger, appeler `domain`, sauvegarder.
- **Une route n'appelle jamais `persistence` directement** : toujours un service.
- **Un test de route vérifie ce que l'API répond**, pas l'intérieur. C'est ce qui rendra le DDD complet (P-09, après la v1.0) peu cher.
- **Pas de bus d'événements** : le temps réel passe par `NOTIFY`, envoyé au commit.

## Requêtes (décision du 2026-12-20, B-105)

- Les dépôts s'écrivent en **DSL Exposed** (l'équivalent de LINQ to SQL) sur les tables de `backend/persistence/.../schema/` : `AccountsTable.selectAll().where { … }`, `insert { }`, `update({ … }) { }`, `updateReturning`, `deleteWhere`. Pas de mode DAO (objets).
- Une colonne d'identifiant se déclare avec son type (`accountId("account_id")`, `householdId(…)`) ; un instant avec `instant(…)` (UTC, jamais le fuseau de la machine).
- Une nouvelle table ou colonne : la migration Flyway d'abord, puis sa description dans `schema/` (jamais créée par Exposed).
- SQL écrit en texte seulement pour ce que le DSL ne sait pas dire (`set_config`, verrous conseillés), toujours avec des paramètres et un commentaire qui dit pourquoi.
- En cas d'erreur SQL, Exposed rejoue jusqu'à 3 fois **tout** le bloc d'une transaction : n'y mettre que des écritures en base, jamais un e-mail ni un appel extérieur.

## Le temps

- Le domaine reçoit l'instant présent et le fuseau du foyer en paramètre. L'app reçoit une `java.time.Clock`. Jamais `Instant.now()` sans horloge, jamais `ZoneId.systemDefault()`.
- Tout est en UTC dans l'API et la base. Les jours se coupent dans le fuseau du foyer.
- Les tests tournent en `Asia/Kolkata` exprès : un oubli de fuseau fait échouer le test.

## Logs (docs/v1/logs.md)

- Seulement `AppLog.info/warn/error(LogEvent.X, LogField.Y to valeur)`. Jamais `println`, jamais un logger avec un texte libre.
- Un nouvel événement ou un nouveau champ s'ajoute aux énumérations `LogEvent` / `LogField`, en vérifiant qu'il ne peut contenir ni donnée de santé, ni prénom, ni e-mail, ni IP, ni jeton, ni texte saisi.
- Une exception se logge avec `AppLog.error(event, e)` : seules les classes et les lignes de code sortent.

## Erreurs (docs/v1/api.md)

- Une erreur prévue : `throw ApiException(ErrorCode.X, "English message for developers", field = "champ")`. Le message ne recopie jamais une valeur reçue.
- Un nouveau code : l'ajouter à `ErrorCode`, à `ErrorCodeTest` et au tableau de `docs/v1/api.md`. On ne renomme ni ne supprime jamais un code.
- Un foyer dont on n'est pas membre répond `404`, pas `403`.

## Routes

- Toute nouvelle route s'ajoute à la table de `RouteTableTest`, avec son accès. Sans ça, la CI échoue.
- Chaque route a un `.describe { }` (résumé, réponses) : c'est ce qui produit la description OpenAPI de `/docs`.
- Requêtes autres que GET/HEAD/OPTIONS : l'en-tête `X-Requested-With: serelina` est vérifié pour toutes, rien à faire par route.

## Tests (docs/v1/tests.md)

- `./gradlew check -Pserelina.clients=false`, la même commande en local et en CI (sans l'option, il faut le SDK Android ; les apps ont leur CI). Docker doit tourner (Testcontainers).
- Données fictives seulement : prénoms d'une liste fixe, e-mails en `@example.test`, dates fixes, hasard à graine fixe. Jamais de copie de la prod.
- Pas de `sleep` : une attente a toujours une limite (`withTimeout`).
- La base des tests est un vrai PostgreSQL (`TestPostgres`), avec le compte applicatif `serelina_app`, jamais le superutilisateur (sauf pour les relectures de contrôle).

## Versions

Toutes dans `serelina/gradle/libs.versions.toml`. L'image PostgreSQL y est aussi, et doit être la même que dans `serelina/compose.yaml` (la CI le vérifie). La version de l'app est dans `serelina/gradle.properties` ; elle ne monte que quand le code de `serelina/` change, jamais pour de la doc. La répéter dans `serelina/clients/ios/Config/Serelina.xcconfig` (`MARKETING_VERSION`), sinon la CI des apps échoue.
