# ADR-001 · Techno du backend v1.0

- **Statut** : proposé, en attente de la décision de Thomas
- **Date** : 2026-12-07
- **Carte** : B-001

## Contexte

**Le serveur 0.20 aujourd'hui** (Node 22, Express 4, better-sqlite3, bcryptjs, nodemailer), en production sur le VPS en Docker Compose :

- Environ 3 700 lignes de JS et 2 800 lignes de tests (`node --test`, 9 fichiers, environ 170 tests).
- Une base SQLite par foyer (`households.js`, 509 lignes). Les comptes et les sessions vivent **dans** le fichier du foyer : il n'y a ni base centrale ni `household_id`.
- Migrations par `PRAGMA user_version` (`migrations.js`, 158 lignes) et test d'upgrade sur des copies de la prod (`upgradeFromProduction.test.js`).
- Sauvegardes chiffrées : `backups.js` (536 lignes) pilote les binaires `restic` et `rclone`.
- Une partie du code disparaît en v1.0, qui n'a pas de tâche planifiée : `reminders.js`, `freezerAlerts.js` et `notificationsService.js`, soit environ 360 lignes.

**Ce que la v1.0 change** (voir `design/decisions.md`) :

- Connexion par e-mail vérifié, alors qu'un compte appartient aujourd'hui à un seul foyer.
- Foyers à plusieurs parents et aidants, et invitations.
- Fonctions activées par personne.
- Congélateur au niveau du foyer.

Il faut donc au minimum un niveau central (comptes, sessions, invitations) au-dessus des données par foyer (B-003). **Le cœur du modèle se refait de toute façon, quel que soit le langage.**

**Ce qui est déjà décidé** :

- Clients en Kotlin / Compose Multiplatform (Android, iOS, web).
- Projets séparés dans le même dépôt, avec des bibliothèques communes.
- Thomas connaît surtout C#/.NET.
- Une seule personne maintient le projet, et Claude écrit la majorité du code.

## Ce qu'on peut reprendre de la 0.20

| Morceau | Taille | Réutilisable en Node | Si on réécrit (Kotlin ou C#) |
|---|---|---|---|
| Congélateur : `freezerPlanner`, `freezerDates`, `freezerService` | ~550 l. + 61 tests | Tel quel, puis adapté au niveau foyer | Portage direct : logique pure, les tests servent de spécification |
| Auth : hachage bcrypt, sessions hachées, `loginThrottle` | ~175 l. | Tel quel | Portage simple. Les hachages bcrypt `$2a$`/`$2b$` existants se vérifient en Kotlin comme en C# : **pas de réinitialisation forcée des mots de passe** |
| Migrations par foyer | 158 l. | Le principe reste, l'outil change (base centrale + bases foyers) | Remplacé par l'outil de la plateforme |
| Sauvegardes restic / rclone | 536 l. | Tel quel | Portage : appels de processus, fichiers d'état. Les binaires restent les mêmes |
| Mailer, gabarits d'e-mails | ~160 l. | Tel quel | Portage simple |
| Saisies, croissance, réglages, enfant | ~300 l. | À refaire en partie (multi-membres, « qui a saisi ») | À refaire |
| Codes d'erreur, en-têtes de sécurité, annonce | ~80 l. | Tel quel | Portage simple |

En résumé, la réutilisation réelle tient en **1 500 lignes de logique, plus les tests qui la décrivent**. C'est un avantage pour Node, mais pas décisif : le portage de logique pure, tests à l'appui, est la partie la plus sûre d'une réécriture.

## Les trois options

### A · Faire évoluer le serveur Node (en passant à TypeScript)

- **Effort** : le plus faible au départ. On garde le congélateur, l'auth, les sauvegardes et le mailer tels quels.
- **Partage avec les clients** : aucun partage de code. Les modèles et les règles (prochaine dose, séries de contractions, planificateur du congélateur) seraient écrits deux fois, en TS et en Kotlin, ou alors calculés uniquement côté serveur. Un contrat OpenAPI peut générer les modèles Kotlin, mais pas les règles.
- **Hébergement** : rien ne change (image actuelle, environ 60 Mo de RAM).
- **Tests** : `node --test` reste en place.
- **Maintenance** : trois langages dans le dépôt (JS legacy, TS, Kotlin). Thomas ne pratique pas l'écosystème npm, qui demande aussi beaucoup de mises à jour (B-005).
- **Risque** : better-sqlite3 est un module natif, à recompiler à chaque version de Node. C'est déjà le cas aujourd'hui.

### B · Réécrire en Kotlin / Ktor (recommandé)

- **Effort** : réécriture de la petite base (voir ci-dessus) et apprentissage de Gradle. Kotlin est de toute façon le langage des clients.
- **Partage avec les clients** : c'est le vrai gain. Une bibliothèque commune contiendrait :
  - les modèles de l'API (kotlinx.serialization) ;
  - les codes d'erreur ;
  - les règles métier (prochaine dose possible, séries de contractions, dates du congélateur, formats de durée).

  Le serveur et les apps exécuteraient **exactement le même code**. L'app pourrait donc afficher « prochaine dose à 14 h 20 » sans aller-retour, et le résultat serait garanti identique à celui du serveur. Ces règles sont la partie la plus délicate du projet, et elles touchent à la santé.
- **Base de données** : SQLite via le pilote JDBC xerial, avec Exposed ou SQLDelight, plus un outil de migrations versionnées (à choisir en B-003). SQLDelight fonctionne aussi sur les clients, ce qui servirait pour un cache local si on en veut un un jour.
- **Hébergement** : une image Docker JVM (Temurin), environ 150 à 300 Mo de RAM, sans difficulté sur le VPS de 32 Go. Le démarrage prend quelques secondes au lieu de moins d'une.
- **Tests** : JUnit / kotlin.test et le moteur de test de Ktor (requêtes HTTP en mémoire). Les tests de la 0.20 servent de spécification au portage.
- **Maintenance** : un seul langage et un seul outil de build (Gradle) pour toute la v1.0. Kotlin se lit facilement quand on vient de C# (classes, lambdas, nullabilité, coroutines proches d'async/await). Ktor est plus jeune et moins documenté qu'ASP.NET Core.
- **Risques** :
  - Gradle est lent et parfois capricieux.
  - Ktor fournit moins de choses clés en main qu'ASP.NET Core : limitation de débit, OpenAPI et validation sont des greffons ou du code maison.

### C · Réécrire en C# / .NET (ASP.NET Core)

- **Effort** : réécriture comparable à B. C'est le terrain de Thomas, et l'outillage est le plus complet : Minimal APIs, rate limiting intégré, EF Core ou Dapper avec Microsoft.Data.Sqlite, OpenAPI natif, MailKit, BCrypt.Net-Next compatible avec les hachages existants.
- **Partage avec les clients** : aucun partage de code. Mêmes limites que A : les règles sont écrites deux fois (C# et Kotlin) ou calculées uniquement côté serveur.
- **Hébergement** : image Docker officielle, environ 100 Mo de RAM, démarrage rapide.
- **Tests** : xUnit et `WebApplicationFactory` (excellent pour les tests d'API).
- **Maintenance** : Thomas peut reprendre le serveur seul, sans Claude, le plus vite possible. Le dépôt compterait en revanche trois langages (JS legacy, C#, Kotlin) et deux chaînes de build et de mises à jour (NuGet et Gradle).

## Comparaison

| Critère | A · Node/TS | B · Kotlin/Ktor | C · C#/.NET |
|---|---|---|---|
| Effort de départ | **faible** | moyen | moyen |
| Réutilisation du code 0.20 | **forte** (~1 500 l.) | portage, tests en guide | portage, tests en guide |
| Partage de code avec les clients | non | **oui (modèles + règles)** | non |
| Hébergement Docker actuel | **inchangé** | OK (JVM, plus de RAM) | OK |
| Tests | OK | OK | **excellent** |
| Maîtrise de Thomas aujourd'hui | faible | moyenne (en apprentissage pour les clients) | **forte** |
| Langages dans le dépôt v1.0 | 2 (TS + Kotlin) | **1 (Kotlin)** | 2 (C# + Kotlin) |
| Outillage serveur clé en main | moyen | moyen | **fort** |

## Recommandation : B · Kotlin / Ktor

1. **Un seul langage pour toute la v1.0.** Pour une personne seule, c'est une seule pile à suivre (B-005), un seul outil de build et une seule CI.
2. **Les règles sensibles écrites une seule fois.** La prochaine dose, le maximum sur 24 h, les séries de contractions et les dates limites du congélateur sont partagés entre le serveur et les apps. Avec A ou C, il faudrait choisir entre une double écriture (risque d'écart sur une donnée de santé) et un calcul uniquement côté serveur (l'app ne sait rien afficher sans réseau).
3. **La réutilisation de Node est surestimée.** Le modèle comptes / foyers / membres se refait de toute façon. Ce qui reste, c'est de la logique pure bien testée, qui se porte bien.
4. **Kotlin est de toute façon au programme**, et la marche depuis C# est courte.

**C est un très bon second choix.** Il s'impose si Thomas veut pouvoir reprendre le serveur seul dès le premier jour, ou s'il accepte que les règles métier vivent seulement côté serveur, les apps affichant ce que l'API calcule. **A** n'a de sens que si l'objectif est de livrer le plus vite possible en acceptant la dette.

## Ce qui ferait changer la recommandation

- Thomas préfère maîtriser seul le serveur plutôt que partager du code avec les apps → **C**.
- B-006 décide que toutes les règles se calculent côté serveur et que les apps ne font qu'afficher → le gain de B fond, **C** passe devant.
- Les premiers essais Ktor + SQLite + Gradle (squelette B-101) se révèlent pénibles → on repasse sur **C** avant d'avoir écrit le métier. Le risque est limité si la bascule a lieu pendant B-101.

## Conséquences si B est retenu

- B-002 : projet Gradle multi-modules (`backend/`, `shared/`, `androidApp/`, `iosApp/`, `webApp/`) à côté de `server/` et `web/` (0.20), qui restent intacts.
- B-003 : choisir Exposed ou SQLDelight, et l'outil de migrations (Flyway, ou migrations SQLDelight).
- B-005 : suivre le JDK LTS, Kotlin, Ktor et Gradle. Plus besoin de suivre Node pour la v1.0.
- Mots de passe existants : vérifiés avec une bibliothèque bcrypt JVM compatible `$2a$`/`$2b$`, en gardant la limite de 72 octets.
- Sauvegardes : les binaires restic et rclone restent dans l'image. Seule l'orchestration est portée.

## Décision

_À remplir par Thomas : A, B ou C, puis report dans `design/decisions.md`._
