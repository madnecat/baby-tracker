# Plan de tests et intégration continue

- **Statut** : décidé (réponses de Thomas du 2026-12-14)
- **Date** : 2026-12-09
- **Carte** : B-008
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, tests à trois niveaux), `docs/v1/architecture.md` (modules Gradle, dépôt public, CI filtrée par dossier), `docs/v1/base-de-donnees.md` (PostgreSQL, Flyway, isolation des foyers, sécurité du modèle), `docs/v1/api.md` (contrat, rôles, temps réel, règles du temps), `docs/v1/logs.md` (test « canari » reporté en P-07 « métriques ») et `docs/v1/veille.md` (Dependabot, CodeQL reporté en P-08)

## En bref

Version MVP : le minimum qui protège les données des familles, rien de plus.

- **Les trois niveaux de l'ADR** : règles métier en tests unitaires (`backend/domain`) ; intégration sur un vrai PostgreSQL (la base, puis l'API avec le moteur de test de Ktor) ; migrations (schéma de la v1.0 et reprise de la 0.20).
- **Un vrai PostgreSQL dans les tests**, lancé par Testcontainers, à la même version que la prod. L'isolation des foyers repose sur la base (*row-level security*) : elle ne se teste que sur la vraie base, avec le compte applicatif de la prod.
- **Des données fictives seulement**, créées par des fonctions de construction (*builders*) dans le code des tests. Jamais de donnée réelle, jamais de copie de la prod, même anonymisée (décidé le 2026-12-14), ni dans le dépôt, ni dans la CI.
- **L'isolation des foyers est testée sur chaque route**, et un test échoue si une nouvelle route n'est pas dans la liste.
- **Les règles métier sont couvertes cas par cas** : prochaine dose et maximum sur 24 h, planificateur du congélateur, séries de contractions, minuteurs, logique de sommeil portée de la 0.20 (avec ses ~95 tests), découpage des jours et changements d'heure.
- **GitHub Actions** lance `./gradlew check` à chaque PR qui touche `serelina/`, en moins de 10 minutes. L'image Docker est ensuite construite et essayée avec tous les scénarios Postman (depuis le 2026-12-22 ; avant, l'image n'était essayée qu'au merge). Elle n'est publiée qu'au merge dans `main`. Rien la nuit. Les PR de documentation ne lancent rien de plus qu'aujourd'hui et ne changent aucune version.
- **La CI de la 0.20 ne change pas.**

## Les cartes citées

Chaque code renvoie à une carte du backlog (`backlog.md`). B = backend et cadrage, C = apps, P = après la v1.0.

| Carte | En clair |
|---|---|
| B-003 | base de données et migrations |
| B-007 | plan de migration de la 0.20 |
| B-008 | plan de tests |
| B-101 | squelette du backend |
| B-102 | schéma de la base |
| B-103 | comptes et connexion par e-mail |
| B-105 | foyers, membres, invitations |
| B-107 | saisies et minuteurs |
| B-108 | médicaments |
| B-110 | congélateur |
| B-111 | contractions |
| B-112 | Aujourd'hui et Tendances |
| B-116 | déploiement de la v1 sur le VPS |
| B-117 | import réel des données de la 0.20 |
| C-201 | projet Kotlin Multiplatform |
| C-204 | écrans de bienvenue et de compte |
| C-211 | écran Contractions |
| P-07 | métriques |
| P-08 | CodeQL |

## Principes

1. **Les tests suivent le découpage en modules.** Une règle métier se teste dans `backend/domain`, sans base ni HTTP. La base et l'API ne testent que ce qui leur est propre.
2. **L'heure est toujours fournie au code**, jamais lue sur la machine. Le domaine reçoit l'instant présent et le fuseau du foyer en paramètre ; l'app reçoit une horloge (`java.time.Clock`). Les tests utilisent une horloge fixe : un test donne le même résultat à 3 h du matin, un jour de changement d'heure ou dans un an.
3. **Pas d'attente fixe dans un test** (pas de `sleep`). Toute attente a une limite (`withTimeout`). Un test qui échoue au hasard est corrigé ou supprimé dans la semaine. Pas de relance automatique en CI.
4. **Ce qui tourne en CI tourne aussi sur le PC** : la même commande, `./gradlew check -Pserelina.clients=false` (sans cette option, le build contient aussi les apps et demande le SDK Android).

## Les niveaux de tests

L'ADR prévoit trois niveaux. Ce document les garde, et précise ce que chacun contient.

| Niveau (ADR) | Où | Ce qu'il couvre | Durée visée |
|---|---|---|---|
| **1 · Règles métier** | `backend/domain` | Toutes les règles : prochaine dose, congélateur, contractions, minuteurs, sommeil, agrégats, validation des `details` par type, mots de passe | quelques secondes, sans base |
| **2 · Intégration : base** | `backend/persistence` | Isolation des foyers par la base, `SET LOCAL` par transaction, contraintes, liens à usage unique, droits des comptes PostgreSQL | ~1 minute |
| **2 · Intégration : API** | `backend/app` | Chaque route : accès selon le rôle, isolation entre foyers, codes d'erreur, saisies idempotentes, authentification, protection contre les requêtes forgées, temps réel | 2 à 4 minutes |
| **3 · Migrations** | `backend/persistence`, outil de reprise (B-117, import réel des données de la 0.20) | Toutes les migrations sur une base vide, le test d'upgrade depuis les schémas figés, l'import d'un foyer 0.20 fictif | ~1 minute |

À côté des trois niveaux, deux vérifications rapides : le **test d'architecture** et le **contrat** (quelques secondes), et quelques **tests côté clients** (voir plus bas).

**Au total**, `./gradlew check` prend **3 à 5 minutes** sur le PC comme en CI, plus le démarrage de Gradle en CI.

### 1 · Règles métier

Du Kotlin pur, des entrées et des sorties. C'est là que se trouve l'essentiel des tests, parce que c'est là que se trouvent les règles (exigence n° 2 de l'ADR). La liste des cas obligatoires est plus bas, dans « Ce qui doit être couvert ».

### 2 · Intégration : la base

**Les comptes PostgreSQL viennent d'un seul script.** Un script SQL d'amorçage crée les trois comptes (propriétaire, applicatif, sauvegarde) et leurs droits (`CREATE ROLE`, `GRANT`). Le même script sert en prod (B-116, déploiement de la v1 sur le VPS) et dans les tests, où Testcontainers le joue au démarrage du conteneur (`withInitScript`). Il ne contient aucun mot de passe : ils sont fournis à l'exécution, fictifs dans les tests. Ensuite, Flyway joue les migrations avec le compte propriétaire, et tous les tests parlent à la base **avec le compte applicatif**.

C'est essentiel : un superutilisateur ignore les règles par ligne, même avec `FORCE ROW LEVEL SECURITY`. Un test qui tournerait avec le compte par défaut du conteneur passerait sans rien prouver. **Un test vérifie donc que la connexion des tests n'est ni superutilisateur ni `BYPASSRLS`.**

**Vérifier qu'un foyer n'a pas changé** : le compte propriétaire est lui aussi soumis aux règles par ligne (`FORCE`), il ne verrait rien. Les relectures de contrôle passent par le superutilisateur du conteneur, seulement pour ces lectures et seulement dans les tests. Et chaque relecture a un **témoin** : elle doit retrouver exactement les lignes connues du foyer 2. Une relecture qui ne trouve rien fait échouer le test, au lieu de le faire passer.

Tests obligatoires :

- **Deux foyers sur la même connexion** : le pool est réglé sur une seule connexion ; une transaction déclare le foyer 1 et écrit, la suivante déclare le foyer 2 et ne voit rien du foyer 1 (`base-de-donnees.md`, « Sécurité du modèle », point 1). Même chose après une transaction annulée.
- **Sans foyer déclaré, on ne voit rien**, et non pas tout.
- **Une requête « oubliée »** (sans filtre sur le foyer) ne renvoie que les lignes du foyer déclaré.
- **Toutes les tables d'un foyer sont protégées** : un test lit le catalogue de PostgreSQL et échoue si une table qui a une colonne `household_id` n'a pas la sécurité par ligne activée et forcée. Une table ajoutée plus tard sans protection fait donc échouer la CI.
- **Les droits des comptes** : le compte applicatif ne peut pas modifier la structure ; le compte de sauvegarde ne peut qu'écrire dans `backup_runs` ; personne d'autre que le propriétaire n'écrit dans `admins`.
- **Les contraintes** : une saisie ne peut pas viser la personne d'un autre foyer ; `ended_at` après `started_at` ; deux poches congelées ne partagent pas un numéro ; `details` de plus de 4 Ko refusé.
- **Un lien ne sert qu'une fois** : deux consommations lancées en même temps sur le même jeton (invitation, mot de passe oublié, confirmation d'e-mail) donnent exactement un succès.

### 2 · Intégration : l'API

Avec `testApplication` de Ktor : l'app tourne en mémoire, avec ses vrais plugins, ses vraies routes et une vraie base. Les requêtes ne passent pas par le réseau.

- **Chaque route a au moins** un cas qui marche, un cas refusé par le rôle, un cas refusé par l'isolation, et les codes d'erreur qu'elle peut renvoyer.
- **Les e-mails** passent par un faux expéditeur en mémoire, qui garde les messages pour que le test lise le lien.
- **Les réponses d'erreur** ne contiennent ni pile d'appels ni version de composant.

**Saisies idempotentes** (`PUT /events/{id}`, l'identifiant est choisi par le client) :

- deux `PUT` identiques envoyés en même temps créent **une seule** saisie, et les deux répondent avec son état ;
- un identifiant déjà utilisé **par le foyer 2** donne une création normale dans le foyer 1, **jamais** `409` ni `500` : sinon la réponse révélerait qu'il existe ailleurs. Il faut pour cela que l'unicité soit par paire (`household_id`, `id`), et non sur `id` seul : **à vérifier dans le schéma en B-102 (schéma de la base)**, pour `events` comme pour les autres tables dont le client choisit l'identifiant.

**Temps réel** (WebSocket `/live`) :

- **Origine vérifiée** : la connexion s'ouvre par un `GET` avec le cookie, donc `X-Requested-With` ne la protège pas, et `baby.candelaresi.fr` est sur le même site. Avec un cookie, le serveur refuse toute origine autre que `https://serelina.candelaresi.fr`, et une connexion sans en-tête `Origin`. Les apps, qui utilisent le jeton `Bearer`, ne sont pas concernées. Tests : origine exacte acceptée ; `https://baby.candelaresi.fr`, une autre origine et l'absence d'origine refusées avec un cookie.
- **Avis reçus et non reçus** : un client branché reçoit l'avis quand un autre membre note une saisie ; un aidant ne reçoit pas les avis sur une fiche adulte ; un membre du foyer 2 ne reçoit rien du foyer 1.
- **Connexion fermée** à la déconnexion, au blocage du compte et quand le membre est retiré du foyer (l'app se reconnecte alors avec ses nouveaux droits).
- **`LISTEN` / `NOTIFY`** : l'écoute utilise une connexion dédiée, hors du pool (une connexion du pool peut être rendue et réutilisée par une autre requête). Les attentes sont bornées par `withTimeout`. Pour prouver qu'un avis **n'arrive pas**, le test envoie ensuite un avis témoin, qui lui doit arriver : s'il arrive seul, l'avis interdit n'a pas été envoyé.
- **MVP** : une seule instance de l'app et son écoute. Le test à deux instances sur la même base (le cas des deux pods) vient après la v1.0.

### 3 · Migrations et upgrade du schéma

Comme décrit dans `base-de-donnees.md` :

- **Base vide** : Flyway joue toutes les migrations avec le compte propriétaire. Les tests du niveau 2 tournent ensuite sur ce schéma : il n'y a pas d'autre façon de créer les tables dans les tests.
- **Test d'upgrade** : à chaque version publiée de la v1.0, le schéma est figé dans un fichier SQL (structure seule, `pg_dump --schema-only`, sans aucune donnée). Le test charge ce schéma, y insère des données fictives par un script, joue les migrations suivantes et vérifie que rien n'est perdu (nombres de lignes, quelques valeurs choisies). Le premier schéma figé est celui de la v1.0 à sa sortie ; avant, il n'y a rien à mettre à jour.
- **Une migration n'est jamais modifiée après le merge** : un petit script de la CI échoue si une PR modifie ou supprime un fichier `V*.sql` déjà présent sur `main`. Flyway le détecterait aussi, mais seulement au déploiement, donc trop tard.
- **Compatibilité avec la version précédente de l'app** (règle 3 de `base-de-donnees.md`) : vérifiée à la relecture de chaque PR qui ajoute une migration. Le test automatique vient après la v1.0 : il n'a de sens qu'à partir de la deuxième version publiée.

La sauvegarde avant migration et le retour arrière sont des procédures d'exploitation (B-116). Elles se répètent **une fois à la main avant J1 (B-116)**, avec des données fictives : sauvegarde, migration, restauration, et l'app repart. Le pas à pas : `operations.md`, étape 7.

### 3 · Reprise des données de la 0.20

L'outil de migration (B-007 « plan de migration de la 0.20 », B-117, module `backend/import-0-20`) lit les fichiers SQLite de la 0.20. Ses tests suivent le modèle de `server/src/upgradeFromProduction.test.js`, et reprennent toute la liste « Ce que la CI vérifie » de `migration-0.20.md` (section « Tests ») :

- un fichier SQLite est **créé pendant le test**, à partir du schéma figé de la dernière 0.20 (`schema.sql`, comme `server/src/fixtures/schema-v*.sql`) et de lignes fictives (comme `server/src/fixtures/productionData.js`) ;
- aucun fichier de base binaire (`.db`, `.sqlite`) n'est commité ;
- le test importe ce foyer, puis vérifie chaque ligne du tableau « Depuis la 0.20 » de `base-de-donnees.md` : comptes et hachages bcrypt gardés (un test d'API se connecte ensuite avec le mot de passe fictif et obtient directement une session : le compte importé a son adresse confirmée et son consentement santé ; le hachage est alors converti), parent de `mom_user_id` devenu fiche adulte avec la fonction `medication_temperature` (et `contractions` si l'enfant est à venir), saisies `who = 'mom'` rattachées à cette fiche, une fiche `medications` par nom distinct, kilogrammes en grammes, statuts du congélateur, premières fois mises de côté ;
- **une date mal formée** dans une saisie arrête l'import de ce foyer, avec un message qui dit quelle ligne, et rien n'est écrit pour ce foyer ;
- **un minuteur en cours** (saisie sans fin) arrête l'import ;
- **des données « Maman » avec `mom_user_id` vide, ou avec un parent « Maman » non repris**, arrêtent l'import ;
- **un échec au milieu de l'import** n'écrit rien (la transaction est annulée) ;
- **le mode essai** (sans écriture) n'écrit rien dans la base v1.0 ;
- deux foyers importés restent isolés l'un de l'autre ;
- un import relancé sur un foyer déjà importé est refusé ;
- **la sortie de la commande** ne contient aucune des valeurs fictives du test (prénoms, adresses, identifiants, noms de médicament) : seulement des comptages.

**La répétition sur les vraies données** (B-117) se fait sur le VPS, sur une copie qui ne quitte jamais le VPS. Elle ne fait pas partie des tests : elle n'affiche que des comptages, et rien n'en sort.

### Architecture et contrat

- **Test d'architecture** (Konsist, décidé dans l'ADR) : le tableau « Règles de dépendance » de `architecture.md`, et `shared/api-contract` qui ne contient que des classes de données, des énumérations et des constantes.
- **Codes d'erreur stables** : un test compare la liste des codes et de leurs statuts HTTP à une liste écrite dans le test. Renommer ou supprimer un code fait échouer la CI : en `v1`, on n'ajoute que (`api.md`, « Adresse et versions »).
- **Le contrat ignore les champs inconnus** : un test lit une réponse avec un champ en plus, comme le fera une app plus ancienne.

### Clients

Les clients n'ont pas de règle métier : ils ont donc peu de tests.

- **La compilation** d'Android, du web et du code Kotlin de l'iPhone en CI (et de l'app iPhone entière, sans signature, à la demande). Le contrat partagé fait le reste : un champ renommé côté serveur casse la compilation des apps.
- **Les composants du design system** (C-202 « Design system en Compose »), affichés et touchés sur la JVM de la machine (`jvmTest`) : ce qu'annonce le lecteur d'écran, l'appui, la roue, la feuille, la grande taille de texte.
- **Quelques tests unitaires** dans `clients/ui` (code commun) pour la mise en forme : conversion en oz, lb et °F, durées (« 1 h 35 »), heures dans le fuseau du foyer, accords (« éveillée », « éveillé »), français et anglais. Leurs noms s'écrivent `avec_des_soulignés`, pas entre accents graves : ils peuvent tourner sur iOS et le web, où tous les caractères ne passent pas.
- **Pas de tests d'écran automatiques en v1.0.** Chaque carte d'écran (C-204 à C-211) se vérifie à la main, sur un foyer de démo fictif.

## Outils

| Besoin | Choix | Pourquoi |
|---|---|---|
| Lancer les tests | **JUnit 5**, assertions `kotlin.test` | Le standard de Gradle et de Kotlin, rien de plus à apprendre. Kotest n'apporte rien d'indispensable au MVP |
| Tester l'API | **`testApplication` de Ktor** | Fourni par Ktor : l'app en mémoire, avec WebSocket |
| PostgreSQL dans les tests | **Testcontainers**, image `postgres` à la version exacte de la prod | Voir ci-dessous |
| Architecture | **Konsist** | Décidé dans l'ADR |
| Couverture | **Kover** (JetBrains), en rapport seulement | Voir « Couverture » |
| Horloge | `java.time.Clock` fixe | Rien à ajouter |

### PostgreSQL : Testcontainers plutôt que les autres options

| Option | Pour | Contre |
|---|---|---|
| Base en mémoire (H2) | rapide, rien à installer | n'a ni la sécurité par ligne, ni `SET LOCAL`, ni `jsonb`, ni `LISTEN` / `NOTIFY` : **ne teste pas ce qui compte**. Écartée |
| PostgreSQL « service » de GitHub Actions | simple en CI | n'existe pas sur le PC : il faudrait installer et configurer PostgreSQL à la main, et les tests ne tourneraient pas de la même façon |
| **Testcontainers** | le même PostgreSQL en local et en CI, lancé et arrêté par les tests eux-mêmes, à la version de la prod | demande Docker sur le PC : sous Windows, Docker Desktop avec WSL 2 ; ~5 secondes au démarrage |

- **Une version récente de Testcontainers, figée** dans le version catalog : d'anciennes versions ont cessé de marcher avec l'API de Docker 29. Elle entre dans le calendrier de `veille.md` (une mise à jour de Docker Desktop peut demander la sienne).
- **Un conteneur par module de tests** : `persistence` et `app` tournent dans deux JVM séparées, chacune démarre le sien une fois, avec le script des comptes et les migrations joués une fois.
- **Chaque test crée ses propres foyers**, avec des identifiants aléatoires, au lieu de vider la base entre deux tests. Les tests ne se gênent pas, et chaque test vérifie au passage qu'il ne voit pas les foyers des autres.

## Données de test

- **Toujours fictives.** Le dépôt est public : jamais de donnée réelle, jamais de copie de la prod, même anonymisée (décidé le 2026-12-14), ni dans le dépôt, ni dans la CI, ni dans les logs des tests.
- **Des builders** dans un ensemble de sources partagé entre modules (`testFixtures` de Gradle) : `unFoyer()`, `unEnfant(naissance = …)`, `uneTetee(debut, fin)`, `unMedicament(intervalleMinutes = 360, max24h = 4)`, `unePoche(numero = 1, quantiteMl = 120)`… (noms sans accents, pour que le code se lise pareil sur tous les postes ; fait en B-102, `TestData.kt`) Chacun a des valeurs par défaut ; un test ne précise que ce qui compte pour lui.
- **Prénoms et e-mails visiblement fictifs** : prénoms d'une liste fixe, adresses en `@example.test` (domaine réservé, qui ne reçoit jamais d'e-mail).
- **Des dates fixes et fictives**, jamais la date de naissance d'un vrai enfant.
- **Le hasard est toujours initialisé par une graine fixe** : un test qui échoue échoue de la même façon deux fois (comme `web/src/lib/sleepFixtures.js`).
- **Un foyer de démo** construit avec les mêmes builders, chargé par une tâche Gradle dans une base locale : pour essayer l'app à la main et pour la démo de chaque carte (skill `workflow`). Fait en B-102 : `./gradlew :backend:persistence:loadDemoHousehold` (serelina/README.md).
- **Garde-fou** : la CI échoue si un fichier de base binaire (`.db`, `.sqlite`, `.dump`) apparaît dans `serelina/`.

## Ce qui doit être couvert

### Règles métier, cas par cas

Pour chaque règle, les cas ci-dessous sont **obligatoires** : la carte qui écrit la règle n'est pas finie sans eux.

| Règle | Carte | Cas obligatoires |
|---|---|---|
| **Prochaine dose et maximum sur 24 h** | B-108 (médicaments) | intervalle simple ; pile à l'intervalle ; maximum atteint sur 24 h glissantes (la prochaine dose possible est alors l'heure où la plus ancienne prise sort de la fenêtre, si elle est plus tardive que l'intervalle) ; pile 24 h après ; médicament quotidien (« donné aujourd'hui » selon le jour du foyer, y compris un jour de 23 h ou de 25 h) ; « à la demande » (sans intervalle) ; sans maximum ; prise datée après coup ou corrigée ; fiche modifiée sans changer l'historique (dose copiée dans la saisie) ; fiche archivée ; deux personnes, même médicament, compteurs séparés (repris de `web/src/lib/medications.test.js`) ; **une dose « trop tôt » n'est jamais refusée**, seulement signalée (`canGiveNow: false`) |
| **Planificateur du congélateur** | B-110 | les 21 tests de `server/src/freezerPlanner.test.js`, portés tels quels (dont la comparaison avec une recherche exhaustive sur 300 stocks tirés au hasard, avec une graine fixe) ; jusqu'à trois options, la suggérée en premier |
| **Poches du congélateur** | B-110 | les tests de `server/src/freezer.test.js` qui restent vrais en v1.0, au niveau du foyer (numéro suivant, jamais réutilisé, numéro pris, date limite à 4 mois, 31 octobre → 28 ou 29 février, décongélation tout ou rien, annulation) ; « périmée » calculée à la lecture dans le fuseau du foyer, jamais écrite ; `discarded` distinct de `expired`. Les tests des e-mails d'alerte ne sont pas portés : la v1.0 n'en a pas |
| **Séries de contractions** | B-111 | nouvelle série après 1 h sans contraction (59 min, 60 min, 61 min) ; écarts début à début ; durées ; contraction en cours (sans fin) ; intensité facultative ; « dernière heure » ; une contraction corrigée ou supprimée qui coupe ou réunit deux séries |
| **Minuteurs** | B-107 (saisies et minuteurs) | deux au plus par personne, une seule tétée en cours ; pause, reprise, changement de côté, arrêt, et le temps de chaque côté qui en découle (repris de `web/src/lib/breastfeeding.test.js` et `feedPauses.test.js`) ; deux téléphones qui agissent sur le même minuteur ; action sur un minuteur arrêté ; fin avant le début ; plus de 5 minutes dans le futur |
| **Saisies** | B-107 | `details` valides et invalides pour chaque type ; type désactivé pour la personne ; même identifiant pour une autre personne ou un autre type du même foyer (conflit). Les renvois et les envois simultanés sont testés au niveau de l'API (voir plus haut) |
| **Logique de sommeil** | B-112 (Aujourd'hui et Tendances) | voir ci-dessous |
| **Agrégats et jours** | B-112 | voir « Le temps » ci-dessous |
| **Mots de passe** | B-103 (comptes et connexion par e-mail) | 12 caractères ; Argon2id pour les nouveaux ; hachages bcrypt `$2a$` et `$2b$` de la 0.20 acceptés puis convertis à la connexion suivante |

### Logique de sommeil : portage avec ses tests

La logique de sommeil de la 0.20 (`web/src/lib/sleep*.js`) est portée **telle quelle** sur le serveur (B-112, décision de Thomas du 2026-12-09). Ses tests le sont aussi : **les ~95 tests** de `sleep.test.js`, `sleepPhases.test.js`, `sleepProgress.test.js`, `sleepRhythm.test.js`, `sleepBand.test.js`, `sleepTimeline.test.js` et `sleepScenarios.test.js`.

- **Les mêmes entrées donnent les mêmes sorties**, défauts compris. Corriger un défaut est une décision à part, qui viendra avec la refonte de l'algorithme.
- **Les données générées** par `sleepFixtures.js` et `sleepScenarios.js` sont exportées une fois en JSON par un petit script lancé sur la 0.20, avec les résultats attendus. Les tests Kotlin lisent ces fichiers : pas besoin de porter le générateur, et une différence de calcul se voit tout de suite. Ces données sont fictives par construction.
- **Le fuseau devient un paramètre.** La 0.20 calcule dans le fuseau du navigateur ; le serveur calcule dans celui du foyer. Les tests portés passent `Europe/London` explicitement (voir « Le temps » pour le fuseau de la JVM).

### Isolation des foyers et accès

C'est la règle la plus importante : un membre du foyer 1 ne peut jamais lire ni modifier le foyer 2.

- **Une table des routes**, écrite dans les tests, donne pour chaque route son accès (`api.md` : P, P+A, connecté, sans connexion, admin). Un test lit les routes enregistrées dans Ktor et **échoue si une route n'est pas dans la table**. Une nouvelle route ne peut donc pas échapper aux tests ci-dessous.
- **Pour chaque route sous `/households/{h}`**, avec deux foyers fictifs remplis :
  - un membre du foyer 1 qui met l'identifiant du foyer 2 dans l'adresse reçoit `404` ;
  - un membre du foyer 1 qui met dans son propre foyer l'identifiant d'une personne, d'une saisie, d'un médicament, d'une poche, d'une invitation ou d'un membre du foyer 2 reçoit `404` (sauf `PUT /events/{id}`, qui crée normalement, voir plus haut) ;
  - après chaque tentative, le foyer 2 est relu par le superutilisateur du conteneur, avec son témoin : on retrouve exactement ses lignes connues, inchangées.
- **Pour l'aidant** : `403 FORBIDDEN_ROLE` sur les routes de parent, `404` sur une fiche adulte, et seulement ses propres saisies en suppression.
- **Administration** : `403` pour un compte qui n'est pas admin ; mot de passe redemandé à chaque action sur un compte ; un admin n'accède jamais aux données d'un autre foyer par les routes des foyers ; les réponses de `/admin/households` et `/admin/overview` ne contiennent aucun des prénoms fictifs du test.
- **Export** : tout le foyer 1, rien du foyer 2.
- **Suppressions en cascade** : dernier parent supprimé, le foyer part en entier ; un membre retiré, ses saisies restent avec `entered_by` inchangé (« qui a saisi » reste lisible) ; un compte supprimé, ses saisies restent avec `entered_by` vide (« ancien membre »).

### Authentification, sessions et liens

| Sujet | Cas obligatoires |
|---|---|
| Sessions | seul le hachage du jeton est en base ; fin après 90 jours sans usage (horloge fixe) ; « me déconnecter de mes autres appareils » ; changement de mot de passe et blocage qui ferment les sessions ; blocage revérifié à chaque requête |
| Cookie et jeton | cookie `__Host-session` avec `HttpOnly`, `Secure`, `SameSite=Lax`, sans `Domain` ; jeton jamais dans un corps de réponse pour le web ; `Authorization: Bearer` pour Android et iOS, prioritaire sur le cookie |
| Requêtes forgées | toute requête autre que `GET`, `HEAD` et `OPTIONS` sans `X-Requested-With: serelina` est refusée, connexion et inscription comprises, **avec un cookie comme avec un jeton `Bearer`** (`api.md` ne fait pas d'exception : une seule règle, les apps envoient l'en-tête aussi) ; `HEAD` et `OPTIONS` ne modifient jamais rien ; la requête préalable CORS (`OPTIONS`) répond sans session ; CORS n'autorise que l'origine exacte du web |
| Comptes (B-103) | inscription et mot de passe oublié répondent toujours `202`, que l'adresse existe ou non ; `EMAIL_NOT_VERIFIED` et `ACCOUNT_BLOCKED` seulement après un mot de passe correct ; nouvelle inscription d'une adresse non confirmée qui annule les anciens liens ; `CONSENT_REQUIRED` sans les deux cases à l'inscription |
| Limitation des tentatives | `TOO_MANY_ATTEMPTS` après trop d'essais, compteur en base (une seule instance de l'app dans les tests) ; purge après 24 heures |
| Liens à usage unique | confirmation d'e-mail (24 h), mot de passe oublié (1 h), invitation (7 jours, annulable) : un deuxième usage, un lien expiré ou annulé sont refusés ; deux usages simultanés, un seul passe (niveau 2) ; au moins 128 bits aléatoires |

### Logs

Le test « canari » de bout en bout, qui vérifie qu'aucune donnée fictive reconnaissable n'arrive dans les logs, est **reporté après la v1.0** (P-07, métriques). En v1.0, seulement deux tests unitaires peu coûteux, avec le squelette (B-101, squelette du backend) :

- le convertisseur de trace n'écrit ni le message d'une exception ni celui de ses causes ;
- la ligne `http.request` contient le modèle de la route, jamais le chemin réel ni la chaîne de requête.

## Le temps : jours, fuseaux et changements d'heure

Tout est en UTC, chaque foyer a son fuseau, et le serveur découpe les jours (`api.md`, « Format »). C'est là que les erreurs se cachent.

**Le fuseau de la JVM des tests n'est jamais celui d'un foyer.** `build-logic` règle toutes les tâches de test avec `-Duser.timezone=Asia/Kolkata` (dans `jvmArgs`), sans jamais appeler `TimeZone.setDefault` dans le code des tests. Un oubli du fuseau du foyer donne donc une heure fausse de 4 h 30 à 5 h 30, et le test échoue. Piège à connaître : le pilote PostgreSQL envoie ce fuseau comme `TimeZone` de la session. Un `date_trunc('day', …)` écrit en SQL sans fuseau couperait donc les jours à minuit de Calcutta : c'est voulu, ce test le fait échouer. Les jours se coupent dans le domaine, ou en SQL avec le fuseau du foyer écrit explicitement.

**Une liste de dates pièges**, partagée par tous les tests, sert à chaque règle qui découpe le temps. Les tests qui l'utilisent sont paramétrés par le fuseau du foyer : `Europe/London`, `Europe/Paris`, `America/New_York` et `Australia/Sydney` (changements d'heure en sens inverse, dans l'hémisphère sud).

| Date piège | Ce qu'on vérifie |
|---|---|
| 29 mars 2026 à Londres et Paris, 8 mars 2026 à New York, 4 octobre 2026 à Sydney (jours de 23 h) | totaux du jour réel ; plage de nuit en heure locale ; médicament quotidien |
| 25 octobre 2026 à Londres et Paris, 1er novembre 2026 à New York, 5 avril 2026 à Sydney (jours de 25 h) | idem ; une saisie dans l'heure répétée |
| Une saisie qui chevauche un changement d'heure (un sommeil de 00:30 à 04:00 locales la nuit du changement) | sa durée réelle (2 h 30 ou 4 h 30), pas la différence des heures affichées |
| Minuit pile, et une saisie qui chevauche minuit | à quel jour elle compte, selon la règle écrite en B-112 (Aujourd'hui et Tendances) |
| Une nuit de 19:00 à 07:00 | **elle appartient à la date du matin** où elle finit |
| 31 décembre → 1er janvier, 29 février 2028 | changement d'année, année bissextile |
| « 7 jours » | les 6 jours précédents et aujourd'hui, partiel |
| Changement du fuseau du foyer | le nouveau s'applique à toutes les données, anciennes comprises |

Ces cas concernent les agrégats d'Aujourd'hui, du Journal et des Tendances, le résumé de la nuit, le médicament quotidien, la date limite des poches et la logique de sommeil.

## Couverture

- **Les cas obligatoires ci-dessus** sont la vraie mesure : la relecture de chaque carte vérifie qu'ils sont tous là.
- **Kover produit un rapport** de couverture, publié avec chaque exécution de la CI, pour repérer une règle oubliée. **Pas de seuil bloquant en v1.0** : un pourcentage se contourne facilement, et la table des routes garantit déjà que chaque route est testée.

## GitHub Actions

Un nouveau workflow, `serelina-ci.yml`. Tous ses jobs tournent sur `ubuntu-latest` : les machines Windows de GitHub ne font pas tourner de conteneurs Linux, donc pas Testcontainers. GitHub Actions est gratuit et sans limite de minutes pour un dépôt public.

| Quand | Ce qui tourne | Durée visée |
|---|---|---|
| **Chaque PR vers `main` qui touche `serelina/`** (hors `serelina/clients/`, `serelina/tools/` et les `.md`) | `./gradlew check` : les trois niveaux, architecture, contrat, rapport de couverture ; script « migrations jamais modifiées » ; garde-fou des fichiers de base. Puis l'image du backend, démarrée avec un PostgreSQL jetable : `/health/ready` répond, le processus ne tourne pas en root (comme `server-image.yml` pour la 0.20), et **tous les scénarios Postman passent** (`docs/v1/postman/`). | `check` : **moins de 10 minutes** (délai maximal du job : 20 minutes) |
| **Chaque PR qui touche les clients** (`serelina-clients-ci.yml`, depuis C-201 « projet Kotlin Multiplatform ») : `serelina/architecture-tests/`, `serelina/clients/`, `serelina/shared/`, `serelina/gradle/libs.versions.toml`, `serelina/build-logic/`, `serelina/settings.gradle.kts`, `serelina/gradle.properties` | compilation Android (debug), web (Wasm) et code Kotlin de l'iPhone, tests de `clients/ui` et de ses composants, règles de dépendance, même version dans l'app iOS | moins de 15 minutes |
| **Merge dans `main`** | les mêmes vérifications, scénarios Postman compris, puis publication de l'image du backend dans GHCR, avec l'image de la sauvegarde (construite aussi à chaque PR) : B-116 (déploiement de la v1 sur le VPS) | moins de 15 minutes |
| **La nuit** | rien en v1.0 : tout tourne déjà à chaque PR | — |
| **À la main** (`workflow_dispatch`) | tout, pour relancer sans nouveau commit | — |

- **Monter la version ne lance pas l'autre CI.** La version est commune (`serelina/gradle.properties`, et `Serelina.xcconfig` pour l'iPhone) : un premier job court (`.github/scripts/ci-utile.sh`) regarde si autre chose que cette ligne a changé, et sinon les gros jobs sont sautés. Une carte d'app ne lance donc pas la CI du backend, ni l'inverse. Le code et les fichiers Gradle communs (`shared/`, `build-logic/`, `libs.versions.toml`, etc.) lancent les deux. Sur `main`, la comparaison part aussi de la dernière CI verte : un merge des apps qui monte la version rattrape une image du backend qui n'a pas pu être publiée.
- **Les scénarios Postman** (`docs/v1/postman/*.json`) relancent aussi la CI, même modifiés seuls.
- **Le fichier du workflow lui-même** fait partie des deux filtres : le modifier relance la CI.
- **Le site des liens** (`.github/scripts/site-test.sh`, C-215) : lancé et interrogé par la CI du backend ; celle des apps vérifie que ses fichiers vont avec les identifiants et les adresses des apps.
- **Les PR Dependabot** passent par la même CI (`veille.md`).
- **Le cache Gradle** (action officielle `gradle/actions/setup-gradle`) garde les dépendances entre deux exécutions.
- **Les PR de documentation** (`docs/`, `design/`, `*.md`, hors scénarios Postman) ne lancent pas cette CI et ne changent aucune version.
- **La version de la v1.0** (`serelina/gradle.properties`) : elle monte à la main dans chaque PR qui change le code de `serelina/` (pratique depuis B-101, confirmée en B-116). Le déploiement désigne une version par son commit (étiquette des images), et l'API l'annonce sur `/v1/version` (`operations.md`).
- **Si un jour les vérifications deviennent obligatoires pour merger** : un workflow filtré par dossier reste « en attente » sur une PR qui ne touche pas `serelina/`. Il faudra alors un job toujours lancé, qui regarde lui-même les fichiers changés. Rien à faire tant qu'aucune vérification n'est obligatoire.

## Ce qui ne change pas pour la 0.20

- `server-image.yml` et `version-bump.yml` ne tournent que si la 0.20 change (`server/`, `web/`, `translations/`, `Dockerfile`, `config.yaml`, et `deploy/compose/` pour l'image) : une PR qui ne touche que `serelina/` ou `.github/` ne demande pas de changer la version de `config.yaml`.
- Les tests de la 0.20 (`node --test` dans `server/` et `web/`) continuent de tourner en local, comme le demande le skill `workflow`. Ils ne tournent pas en CI aujourd'hui, et ce document ne l'ajoute pas : la 0.20 ne reçoit plus que des corrections.

## Après la v1.0

- **Test « canari »** des logs sur un vrai PostgreSQL (P-07, métriques) et **CodeQL** (P-08, CodeQL), déjà prévus.
- **Temps réel à deux instances** de l'app sur la même base (le cas des deux pods), et la limitation des tentatives partagée entre deux instances.
- **Compatibilité N−1 automatique** : les tests d'API de la version précédente joués sur le nouveau schéma, pour les mises à jour sans coupure.
- **Seuil de couverture bloquant** sur `backend/domain`, si le rapport montre des trous.
- **Comparaison des descriptions OpenAPI** d'une version à l'autre, pour détecter un changement incompatible avant qu'une ancienne app installée ne casse.
- **Tests d'écran** (captures comparées, ou parcours automatiques sur Android et le web).
- **Tests de charge**, si le nombre de familles le demande.
- **Tests par mutation** (Pitest) sur `backend/domain`.
- **Linters** (ktlint, detekt).
- **Une exécution planifiée** de la CI sur `main`, si des problèmes apparaissent entre deux PR.

## Décisions de Thomas (2026-12-14)

1. **Docker Desktop avec WSL 2 sur le PC Windows** : oui. Testcontainers lance PostgreSQL pendant les tests en local, pas seulement en CI.
2. **Plus aucune copie de la prod, même anonymisée** : oui. Les tests génèrent des données fictives. La seule passe sur de vraies données est la répétition de B-117, sur le VPS, qui n'affiche que des comptages. `adr-001-backend.md`, `architecture.md`, `base-de-donnees.md` et la carte B-003 du backlog sont alignés dans cette PR.

## Conséquences

- **Taille** : la carte B-008 (plan de tests) était notée S ; le plan qui en sort ressemble plutôt à un M, réparti sur les cartes ci-dessous.
- **B-101 (squelette)** : JUnit 5, Kover (rapport), Testcontainers figé à une version récente, le script d'amorçage des comptes PostgreSQL et le test « ni superutilisateur ni `BYPASSRLS` », le fuseau `Asia/Kolkata` dans `build-logic`, les builders (`testFixtures`), la table des routes et son test, la vérification de l'origine du WebSocket, le test des codes d'erreur, le test d'architecture, les deux tests de logs, le workflow `serelina-ci.yml`.
- **B-102 (migrations)** : l'unicité par paire (`household_id`, `id`) pour les identifiants choisis par le client, le test « tables d'un foyer protégées », les tests de droits des comptes, le script « migrations jamais modifiées », le test d'upgrade (vide jusqu'à la sortie de la v1.0).
- **B-103 à B-105** : les tests d'authentification, de liens à usage unique, d'isolation, et la fermeture du WebSocket (déconnexion, blocage, retrait).
- **B-107 à B-112** : les cas obligatoires de chaque règle ; B-110 (congélateur) porte les tests du congélateur, B-112 ceux du sommeil (export JSON depuis la 0.20) et la liste des dates pièges.
- **B-116 (déploiement)** : le même script d'amorçage des comptes en prod, la publication des images dans GHCR, la règle de montée de version de la v1.0, la répétition à la main de la sauvegarde, de la migration et de la restauration avant J1 (B-116).
- **B-117 (reprise de la 0.20)** : les tests d'import sur un foyer 0.20 fictif, la date mal formée et le mode essai ; la répétition sur les vraies données reste sur le VPS.
- **C-201 (projet Kotlin Multiplatform)** : la CI des apps (`serelina-clients-ci.yml` : Android et web ; iPhone à la demande).
- **Documents alignés** dans cette PR : `adr-001-backend.md`, `architecture.md`, `base-de-donnees.md` et la carte B-003 du backlog (« données fictives seulement »).
