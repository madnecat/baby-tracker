# ADR-001 · Techno du backend v1.0

- **Statut** : accepté. **Kotlin / Ktor**, décidé par Thomas le 2026-12-07 après relecture
- **Date** : 2026-12-07
- **Carte** : B-001

## Décision

Le backend v1.0 est écrit en **Kotlin avec Ktor** et tourne en conteneur Docker, dans Kubernetes (k3s).

- **Toute la logique métier reste sur le serveur.** Les clients affichent ce que l'API calcule.
- Le seul code partagé avec les clients est le **contrat d'API** : formats des requêtes et des réponses, et codes d'erreur.
- La 0.20 reste en service sur `baby.candelaresi.fr` pendant que la v1.0 démarre sur `serelina.candelaresi.fr`.

## Contexte

**Le serveur 0.20 aujourd'hui** (Node 22, Express 4, better-sqlite3, bcryptjs, nodemailer), en production sur le VPS en Docker Compose :

- Environ 3 700 lignes de JS et 2 800 lignes de tests (`node --test`, 9 fichiers, environ 170 tests).
- Une base SQLite par foyer (`households.js`). Les comptes et les sessions vivent **dans** le fichier du foyer : il n'y a ni base centrale ni `household_id`.
- Migrations par `PRAGMA user_version` (`migrations.js`) et test d'upgrade sur des copies de la prod (`upgradeFromProduction.test.js`).
- Sauvegardes chiffrées : `backups.js` pilote les binaires `restic` et `rclone`.
- Une partie du code disparaît en v1.0, qui n'a pas de tâche planifiée : `reminders.js`, `freezerAlerts.js` et `notificationsService.js`, soit environ 360 lignes.

**Ce que la v1.0 change** (voir `design/decisions.md`) :

- Connexion par e-mail vérifié, alors qu'un compte appartient aujourd'hui à un seul foyer.
- Foyers à plusieurs parents et aidants, et invitations.
- Fonctions activées par personne.
- Congélateur au niveau du foyer (déjà le cas dans la 0.20, qui a un fichier par foyer ; précisé par B-007).

Il faut donc un niveau central (comptes, sessions, invitations) au-dessus des données par foyer (B-003). **Le cœur du modèle se refait, quel que soit le langage.**

**Ce qui était déjà décidé** : clients en Kotlin / Compose Multiplatform (Android, iOS, web), projets séparés dans le même dépôt.

## Exigences de Thomas (relecture du 2026-12-07)

1. **Docker et Kubernetes** : le backend tourne en conteneur dans k3s, avec un déploiement sans coupure (blue-green ou rolling) piloté par GitHub Actions. Un démarrage de quelques secondes est acceptable.
   *Note du 2026-12-15 (B-116)* : k3s confirmé par Thomas ; mise à jour copie par copie (rolling), mais lancée par Thomas en SSH (`scripts/deploy.sh`) et non par GitHub Actions, pour ne mettre aucune clé du VPS dans un dépôt public. GitHub Actions construit et publie les images. Voir `operations.md`.
2. **Pas de logique backend dans les clients**, rien « à l'arrache ». Les règles métier ne vivent qu'à un seul endroit, le serveur.
3. **Une migration sans accroc** depuis la 0.20. Les deux versions peuvent tourner côte à côte sur deux noms de domaine.
4. **Un backend carré** : disponible en permanence, avec des logs exploitables. Des familles s'en serviront pour suivre la santé de leur bébé. (Le web en bêta est accepté côté client, pas côté serveur.)
5. Découvrir Kotlin est un plus, pas un frein. Le C# n'est pas un critère.

## Ce qu'on reprend de la 0.20

| Morceau | Taille | Ce qu'on en fait en Kotlin |
|---|---|---|
| Congélateur : `freezerPlanner`, `freezerDates`, `freezerService` | ~550 l. + 61 tests | Portage direct : logique pure, les tests servent de spécification |
| Auth : hachage bcrypt, sessions hachées, `loginThrottle` | ~175 l. | Portage simple. Les hachages bcrypt `$2a$`/`$2b$` existants se vérifient sur la JVM : **pas de réinitialisation forcée des mots de passe** |
| Migrations par foyer | 158 l. | Remplacées par un outil de migrations versionnées (B-003) |
| Sauvegardes restic / rclone | 536 l. | Orchestration portée, mêmes binaires |
| Mailer, gabarits d'e-mails | ~160 l. | Portage simple |
| Saisies, croissance, réglages, enfant | ~300 l. | Refaits (multi-membres, « qui a saisi ») |
| Codes d'erreur, en-têtes de sécurité, annonce | ~80 l. | Portage simple |

## Options étudiées

| Critère | A · Node/TS | B · Kotlin/Ktor | C · C#/.NET |
|---|---|---|---|
| Effort de départ | **faible** | moyen | moyen |
| Réutilisation du code 0.20 | **forte** (~1 500 l.) | portage, tests en guide | portage, tests en guide |
| Contrat d'API partagé et typé avec les clients | non (génération OpenAPI) | **oui, même code** | non (génération OpenAPI) |
| Docker / k3s | OK | OK | OK |
| Logs, métriques, santé | OK | OK (écosystème JVM) | **excellent** |
| Langages dans le dépôt v1.0 | 2 (TS + Kotlin) | **1 (Kotlin)** | 2 (C# + Kotlin) |
| Envie de Thomas | faible | **forte** | faible |

**Pourquoi B** :

1. **Un seul langage** pour le serveur et les apps : une seule pile à suivre (B-005), un seul outil de build (Gradle) et une seule CI. C'est la bonne option pour une personne seule.
2. **Un contrat d'API vérifié à la compilation des deux côtés.** Si le serveur renomme un champ, les apps ne compilent plus au lieu de casser en production. Le contrat ne contient que des données, aucune règle.
3. **La réutilisation de Node était surestimée.** Le modèle comptes / foyers / membres se refait de toute façon, et ce qui reste se porte bien, tests à l'appui.
4. **Thomas veut apprendre Kotlin**, qui sert déjà aux clients.

## Comment on tient les exigences

### Logique métier uniquement côté serveur

Le découpage en modules Gradle impose la règle par construction :

| Module | Contenu | Qui peut l'utiliser |
|---|---|---|
| `shared/api-contract` | Formats des requêtes et des réponses (kotlinx.serialization), codes d'erreur, chemins des routes. **Aucune règle, aucun calcul.** | Serveur et clients |
| `backend/domain` | Règles métier : prochaine dose, maximum sur 24 h, séries de contractions, congélateur, agrégats | Serveur seulement |
| `backend/persistence`, `backend/app` | Base, migrations, routes Ktor, auth, logs | Serveur seulement |
| `clients/*` | Écrans, navigation, appel de l'API, mise en forme (heures, unités, langue) | — |

Trois garde-fous :

- **Gradle** : un module client ne peut pas utiliser `backend/*`, qui n'est pas dans ses dépendances (et n'est pas compilé pour Android, iOS ni le web).
- **Test d'architecture en CI** (Konsist ou équivalent) : il échoue si `shared/api-contract` dépend d'autre chose que la sérialisation, ou s'il contient autre chose que des classes de données et des constantes.
- **Un skill dans le dépôt** qui rappelle la règle à Claude à chaque session : une règle métier va dans `backend/domain`, jamais dans `shared` ni dans un client.

Par exemple, l'API renvoie `nextDoseAt` (prochaine dose possible) déjà calculé. L'app ne fait que le formater (« 14 h 20 »).

### Docker, k3s et déploiement sans coupure

- Image JVM (Temurin) construite par GitHub Actions, et environ 150 à 300 Mo de RAM par pod, sans difficulté sur le VPS.
- Endpoints `/health/live` et `/health/ready` pour les sondes Kubernetes. Le pod ne reçoit du trafic qu'une fois la base ouverte et les migrations faites.
- Arrêt propre sur SIGTERM : le pod finit ses requêtes et ferme la base.
- **Point à trancher en B-003, qui vient de la base et pas du langage** : un fichier SQLite ne se partage qu'entre pods **sur la même machine** (k3s à un seul nœud, volume local). En blue-green, la nouvelle version migre la base pendant que l'ancienne tourne encore. Les migrations doivent donc rester compatibles avec la version précédente (on ajoute d'abord, on supprime dans une version suivante). B-003 compare SQLite et PostgreSQL avec cette contrainte en tête.

### Migration depuis la 0.20

- La v1.0 démarre sur `serelina.candelaresi.fr` pendant que la 0.20 continue sur `baby.candelaresi.fr`.
- L'outil de migration (B-007, B-117) lit directement les fichiers SQLite de la 0.20 et garde les hachages de mots de passe.
- Répétition sur des copies de la prod, puis bascule, avec retour arrière possible tant que la 0.20 tourne.

### Disponibilité et logs

- Logs JSON structurés (Logback, encodeur JSON) avec un identifiant par requête (plugin CallId de Ktor). Jamais de donnée de santé, de prénom, d'e-mail en clair ni de jeton (B-004).
- Métriques au format Prometheus (Micrometer), état de santé, alertes simples. Mis à jour le 2026-12-09 : en v1.0, seulement les sondes de santé et l'alerte d'échec de sauvegarde ; métriques et surveillance passent après la v1.0 (P-06, P-07, `logs.md`).
- Tests à trois niveaux : règles métier en tests unitaires, intégration sur un vrai PostgreSQL (la base, puis l'API avec le moteur de test de Ktor, requêtes en mémoire), migrations sur des données fictives, jamais sur une copie de la prod même anonymisée (B-008, détail dans `tests.md`).

## Risques et parades

| Risque | Parade |
|---|---|
| Thomas découvre Kotlin, Gradle et Ktor | Code lisible plutôt que malin, conventions écrites dans le dépôt, revue de chaque PR |
| Ktor fournit moins de choses clés en main qu'ASP.NET Core (limitation de débit, validation, OpenAPI) | Greffons officiels quand ils existent, sinon code maison testé. La limitation des tentatives de connexion est déjà écrite dans la 0.20, à porter |
| Gradle est lent ou capricieux | Cache Gradle dans GitHub Actions, versions figées (version catalog) |
| Le squelette (B-101) se révèle pénible | On le saura avant d'avoir écrit le métier. La bascule vers une autre techno reste alors peu coûteuse |

## Conséquences

- B-002 : projet Gradle multi-modules selon le tableau ci-dessus, à côté de `server/` et `web/` (0.20), qui restent intacts. Branches courtes partant de `main`, mergées dans `main`.
- B-003 : SQLite ou PostgreSQL, Exposed ou SQLDelight, outil de migrations, compatibilité avec le blue-green.
- B-004 : logs, métriques, santé, selon la section ci-dessus.
- B-005 : suivre le JDK LTS, Kotlin, Ktor et Gradle.
- B-101 : squelette avec modules, test d'architecture, sondes de santé, image Docker, déploiement k3s.
- Un skill de conventions backend à écrire avec le squelette (B-101).
