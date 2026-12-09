# Plan de tests et intégration continue

- **Statut** : proposé, en relecture
- **Date** : 2026-12-09
- **Carte** : B-008
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, tests à trois niveaux), `docs/v1/architecture.md` (modules Gradle, dépôt public, CI filtrée par dossier), `docs/v1/base-de-donnees.md` (PostgreSQL, Flyway, isolation des foyers, sécurité du modèle), `docs/v1/api.md` (contrat, rôles, temps réel, règles du temps), `docs/v1/logs.md` (test « canari » reporté en P-07) et `docs/v1/veille.md` (Dependabot, CodeQL reporté en P-08)

## En bref

Version MVP : le minimum qui protège les données des familles, rien de plus.

- **Quatre niveaux** : règles métier en tests unitaires (`backend/domain`), base de données (isolation des foyers, contraintes), API (moteur de test de Ktor), migrations et reprise de la 0.20.
- **Un vrai PostgreSQL dans les tests**, lancé par Testcontainers, à la même version que la prod. L'isolation des foyers repose sur la base (*row-level security*) : elle ne se teste que sur la vraie base.
- **Des données fictives seulement**, créées par des fonctions de construction (*builders*) dans le code des tests. Jamais de donnée réelle, jamais de copie de la prod, même anonymisée, ni dans le dépôt, ni dans la CI.
- **L'isolation des foyers est testée sur chaque route**, et un test échoue si une nouvelle route n'est pas dans la liste.
- **Les règles métier sont couvertes cas par cas** : prochaine dose et maximum sur 24 h, planificateur du congélateur, séries de contractions, minuteurs, logique de sommeil portée de la 0.20 (avec ses ~95 tests), découpage des jours et changements d'heure.
- **GitHub Actions** lance tout à chaque PR qui touche `serelina/`, en moins de 10 minutes pour le backend. Rien la nuit en v1.0. Les PR de documentation ne lancent rien de plus qu'aujourd'hui et ne changent aucune version.
- **La CI de la 0.20 ne change pas.**

## Principes

1. **Les tests suivent le découpage en modules.** Une règle métier se teste dans `backend/domain`, sans base ni HTTP. La base et l'API ne testent que ce qui leur est propre.
2. **L'heure est toujours fournie au code**, jamais lue sur la machine. Le domaine reçoit l'instant présent et le fuseau du foyer en paramètre ; l'app reçoit une horloge (`java.time.Clock`). Les tests utilisent une horloge fixe : un test donne le même résultat à 3 h du matin, un jour de changement d'heure ou dans un an.
3. **Pas d'attente fixe dans un test** (pas de `sleep`). Un test qui échoue au hasard est corrigé ou supprimé dans la semaine. Pas de relance automatique en CI.
4. **Ce qui tourne en CI tourne aussi sur le PC** : la même commande, `./gradlew check`.

## Les niveaux de tests

| Niveau | Où | Ce qu'il couvre | Vitesse |
|---|---|---|---|
| **1 · Règles métier** | `backend/domain` | Toutes les règles : prochaine dose, congélateur, contractions, minuteurs, sommeil, agrégats, validation des `details` par type, mots de passe | quelques secondes, sans base |
| **2 · Base de données** | `backend/persistence` | Isolation des foyers par la base, `SET LOCAL` par transaction, contraintes (paire foyer-identifiant, numéro de poche unique, tailles maximales), liens à usage unique, droits des trois comptes PostgreSQL | ~1 minute, vrai PostgreSQL |
| **3 · API** | `backend/app` | Chaque route : accès selon le rôle, isolation entre foyers, codes d'erreur, authentification (cookie et jeton), protection contre les requêtes forgées, temps réel (WebSocket) | 2 à 4 minutes, vrai PostgreSQL |
| **4 · Migrations** | `backend/persistence` | Toutes les migrations sur une base vide, puis le test d'upgrade depuis les schémas figés | ~1 minute |
| **5 · Reprise de la 0.20** | outil de migration (B-117) | L'import d'un foyer 0.20 fictif, table par table | ~30 secondes |
| **Architecture et contrat** | `architecture-tests`, `shared/api-contract` | Règles de dépendance entre modules, contrat sans logique, codes d'erreur stables | quelques secondes |
| **Clients** | `clients/*` | La compilation, et quelques tests de mise en forme | voir plus bas |

### 1 · Règles métier

Du Kotlin pur, des entrées et des sorties. C'est là que se trouve l'essentiel des tests, parce que c'est là que se trouvent les règles (exigence n° 2 de l'ADR). La liste des cas obligatoires est plus bas, dans « Ce qui doit être couvert ».

### 2 · Base de données

Ces tests parlent à PostgreSQL **avec le compte applicatif**, celui de la prod, jamais avec le compte propriétaire ni un superutilisateur. C'est essentiel : un superutilisateur ignore les règles par ligne, même avec `FORCE ROW LEVEL SECURITY`. Un test qui tournerait avec le compte par défaut du conteneur passerait sans rien prouver.

Tests obligatoires :

- **Deux foyers sur la même connexion** : le pool est réglé sur une seule connexion ; une transaction déclare le foyer 1 et écrit, la suivante déclare le foyer 2 et ne voit rien du foyer 1 (`base-de-donnees.md`, « Sécurité du modèle », point 1). Même chose après une transaction annulée.
- **Sans foyer déclaré, on ne voit rien**, et non pas tout.
- **Une requête « oubliée »** (sans filtre sur le foyer) ne renvoie que les lignes du foyer déclaré.
- **Toutes les tables d'un foyer sont protégées** : un test lit le catalogue de PostgreSQL et échoue si une table qui a une colonne `household_id` n'a pas la sécurité par ligne activée et forcée. Une table ajoutée plus tard sans protection fait donc échouer la CI.
- **Les droits des comptes** : le compte applicatif n'est ni superutilisateur ni `BYPASSRLS` et ne peut pas modifier la structure ; le compte de sauvegarde ne peut qu'écrire dans `backup_runs` ; personne d'autre que le propriétaire n'écrit dans `admins`.
- **Les contraintes** : une saisie ne peut pas viser la personne d'un autre foyer ; `ended_at` après `started_at` ; deux poches congelées ne partagent pas un numéro ; `details` de plus de 4 Ko refusé.
- **Un lien ne sert qu'une fois** : deux consommations lancées en même temps sur le même jeton (invitation, mot de passe oublié, confirmation d'e-mail) donnent exactement un succès.

### 3 · API

Avec `testApplication` de Ktor : l'app tourne en mémoire, avec ses vrais plugins, ses vraies routes et une vraie base. Les requêtes ne passent pas par le réseau.

- **Chaque route a au moins** un cas qui marche, un cas refusé par le rôle, un cas refusé par l'isolation, et les codes d'erreur qu'elle peut renvoyer.
- **Les e-mails** passent par un faux expéditeur en mémoire, qui garde les messages pour que le test lise le lien.
- **Le temps réel** : un client branché sur `/live` reçoit l'avis quand un autre membre note une saisie ; un aidant ne reçoit pas les avis sur une fiche adulte ; un membre du foyer 2 ne reçoit rien du foyer 1. Un test lance **deux instances de l'app sur la même base** et vérifie qu'un changement fait sur l'une prévient un client branché sur l'autre (`LISTEN` / `NOTIFY`, le cas des deux pods).
- **Les réponses d'erreur** ne contiennent ni pile d'appels ni version de composant.

### 4 · Migrations et upgrade du schéma

Comme décrit dans `base-de-donnees.md` :

- **Base vide** : Flyway joue toutes les migrations avec le compte propriétaire. Les tests des niveaux 2 et 3 tournent ensuite sur ce schéma : il n'y a pas d'autre façon de créer les tables dans les tests.
- **Test d'upgrade** : à chaque version publiée de la v1.0, le schéma est figé dans un fichier SQL (structure seule, `pg_dump --schema-only`, sans aucune donnée). Le test charge ce schéma, y insère des données fictives par un script, joue les migrations suivantes et vérifie que rien n'est perdu (nombres de lignes, quelques valeurs choisies). Le premier schéma figé est celui de la v1.0 à sa sortie ; avant, il n'y a rien à mettre à jour.
- **Une migration n'est jamais modifiée après le merge** : un petit script de la CI échoue si une PR modifie ou supprime un fichier `V*.sql` déjà présent sur `main`. Flyway le détecterait aussi, mais seulement au déploiement, donc trop tard.
- **Compatibilité avec la version précédente de l'app** (règle 3 de `base-de-donnees.md`) : vérifiée à la relecture de chaque PR qui ajoute une migration. Un test automatique (jouer les tests de la version N−1 sur le schéma N) vient après la v1.0 : il n'a de sens qu'à partir de la deuxième version publiée.

La sauvegarde avant migration et le retour arrière sont des procédures d'exploitation (B-116). Elles se répètent **une fois à la main avant l'ouverture**, avec des données fictives : sauvegarde, migration, restauration, et l'app repart.

### 5 · Reprise des données de la 0.20

L'outil de migration (B-007, B-117) lit les fichiers SQLite de la 0.20. Ses tests suivent le modèle de `server/src/upgradeFromProduction.test.js` :

- un fichier SQLite est **créé pendant le test**, à partir du schéma figé de la dernière 0.20 (`schema.sql`, comme `server/src/fixtures/schema-v*.sql`) et de lignes fictives (comme `server/src/fixtures/productionData.js`) ;
- aucun fichier de base binaire (`.db`, `.sqlite`) n'est commité ;
- le test importe ce foyer, puis vérifie chaque ligne du tableau « Depuis la 0.20 » de `base-de-donnees.md` : comptes et hachages bcrypt gardés (un test d'API se connecte ensuite avec le mot de passe fictif), parent de `mom_user_id` devenu fiche adulte avec la fonction `contractions`, saisies `who = 'mom'` rattachées à cette fiche, une fiche `medications` par nom distinct, kilogrammes en grammes, statuts du congélateur, premières fois mises de côté ;
- deux foyers importés restent isolés l'un de l'autre ;
- un import relancé sur un foyer déjà importé est refusé.

**La répétition sur les vraies données** (B-117) se fait sur le VPS, sur une copie qui ne quitte jamais le VPS. Elle ne fait pas partie des tests : elle n'affiche que des comptages, et rien n'en sort.

### Architecture et contrat

- **Test d'architecture** (Konsist, décidé dans l'ADR) : le tableau « Règles de dépendance » de `architecture.md`, et `shared/api-contract` qui ne contient que des classes de données, des énumérations et des constantes.
- **Codes d'erreur stables** : un test compare la liste des codes et de leurs statuts HTTP à une liste écrite dans le test. Renommer ou supprimer un code fait échouer la CI : en `v1`, on n'ajoute que (`api.md`, « Adresse et versions »).
- **Le contrat ignore les champs inconnus** : un test lit une réponse avec un champ en plus, comme le fera une app plus ancienne.

### Clients

Les clients n'ont pas de règle métier : ils ont donc peu de tests.

- **La compilation** d'Android et du web en CI (iOS est compilé sur le Mac, décision déjà prise). Le contrat partagé fait le reste : un champ renommé côté serveur casse la compilation des apps.
- **Quelques tests unitaires** dans `clients/ui` (code commun) pour la mise en forme : conversion en oz, lb et °F, durées (« 1 h 35 »), heures dans le fuseau du foyer, accords (« éveillée », « éveillé »), français et anglais.
- **Pas de tests d'écran automatiques en v1.0.** Chaque carte d'écran (C-204 à C-211) se vérifie à la main, sur un foyer de démo fictif.

## Outils

| Besoin | Choix | Pourquoi |
|---|---|---|
| Lancer les tests | **JUnit 5**, assertions `kotlin.test` | Le standard de Gradle et de Kotlin, rien de plus à apprendre. Kotest n'apporte rien d'indispensable au MVP |
| Tester l'API | **`testApplication` de Ktor** | Fourni par Ktor : l'app en mémoire, avec WebSocket |
| PostgreSQL dans les tests | **Testcontainers**, image `postgres` à la version exacte de la prod | Voir ci-dessous |
| Architecture | **Konsist** | Décidé dans l'ADR |
| Couverture | **Kover** (JetBrains) | Le plugin Gradle de couverture pour Kotlin |
| Horloge | `java.time.Clock` fixe | Rien à ajouter |

### PostgreSQL : Testcontainers plutôt que les autres options

| Option | Pour | Contre |
|---|---|---|
| Base en mémoire (H2) | rapide, rien à installer | n'a ni la sécurité par ligne, ni `SET LOCAL`, ni `jsonb`, ni `LISTEN` / `NOTIFY` : **ne teste pas ce qui compte**. Écartée |
| PostgreSQL « service » de GitHub Actions | simple en CI | n'existe pas sur le PC : il faudrait installer et configurer PostgreSQL à la main, et les tests ne tourneraient pas de la même façon |
| **Testcontainers** | le même PostgreSQL en local et en CI, lancé et arrêté par les tests eux-mêmes, à la version de la prod | demande Docker sur le PC (Docker Desktop sous Windows) ; ~5 secondes au démarrage |

Pour rester rapide :

- **un seul conteneur** pour toute la suite de tests, démarré une fois, avec les migrations jouées une fois ;
- **chaque test crée ses propres foyers**, avec des identifiants aléatoires, au lieu de vider la base entre deux tests. Les tests ne se gênent pas, et chaque test vérifie au passage qu'il ne voit pas les foyers des autres.

## Données de test

- **Toujours fictives.** Le dépôt est public : jamais de donnée réelle, jamais de copie de la prod, même anonymisée, ni dans le dépôt, ni dans la CI, ni dans les logs des tests.
- **Des builders** dans un ensemble de sources partagé entre modules (`testFixtures` de Gradle) : `unFoyer()`, `unEnfant(naissance = …)`, `uneTétée(début, fin)`, `unMédicament(intervalle = 6.h, max24h = 4)`, `unePoche(quantité = 120)`… Chacun a des valeurs par défaut ; un test ne précise que ce qui compte pour lui.
- **Prénoms et e-mails visiblement fictifs** : prénoms d'une liste fixe, adresses en `@example.test` (domaine réservé, qui ne reçoit jamais d'e-mail).
- **Des dates fixes et fictives**, jamais la date de naissance d'un vrai enfant.
- **Le hasard est toujours initialisé par une graine fixe** : un test qui échoue échoue de la même façon deux fois (comme `web/src/lib/sleepFixtures.js`).
- **Un foyer de démo** construit avec les mêmes builders, chargé par une tâche Gradle dans une base locale : pour essayer l'app à la main et pour la démo de chaque carte (skill `workflow`).
- **Garde-fou** : la CI échoue si un fichier de base binaire (`.db`, `.sqlite`, `.dump`) apparaît dans `serelina/`.

## Ce qui doit être couvert

### Règles métier, cas par cas

Pour chaque règle, les cas ci-dessous sont **obligatoires** : la carte qui écrit la règle n'est pas finie sans eux. La couverture visée est **toutes les branches** du code de la règle.

| Règle | Carte | Cas obligatoires |
|---|---|---|
| **Prochaine dose et maximum sur 24 h** | B-108 | intervalle simple ; pile à l'intervalle ; maximum atteint sur 24 h glissantes (la prochaine dose possible est alors l'heure où la plus ancienne prise sort de la fenêtre, si elle est plus tardive que l'intervalle) ; pile 24 h après ; médicament quotidien (« donné aujourd'hui » selon le jour du foyer, y compris un jour de 23 h ou de 25 h) ; « à la demande » (sans intervalle) ; sans maximum ; prise datée après coup ou corrigée ; fiche modifiée sans changer l'historique (dose copiée dans la saisie) ; fiche archivée ; deux personnes, même médicament, compteurs séparés (repris de `web/src/lib/medications.test.js`) ; **une dose « trop tôt » n'est jamais refusée**, seulement signalée (`canGiveNow: false`) |
| **Planificateur du congélateur** | B-110 | les 21 tests de `server/src/freezerPlanner.test.js`, portés tels quels (dont la comparaison avec une recherche exhaustive sur 300 stocks tirés au hasard, avec une graine fixe) ; jusqu'à trois options, la suggérée en premier |
| **Poches du congélateur** | B-110 | les tests de `server/src/freezer.test.js` qui restent vrais en v1.0, au niveau du foyer (numéro suivant, jamais réutilisé, numéro pris, date limite à 4 mois, 31 octobre → 28 ou 29 février, décongélation tout ou rien, annulation) ; « périmée » calculée à la lecture dans le fuseau du foyer, jamais écrite ; `discarded` distinct de `expired`. Les tests des e-mails d'alerte ne sont pas portés : la v1.0 n'en a pas |
| **Séries de contractions** | B-111 | nouvelle série après 1 h sans contraction (59 min, 60 min, 61 min) ; écarts début à début ; durées ; contraction en cours (sans fin) ; intensité facultative ; « dernière heure » ; une contraction corrigée ou supprimée qui coupe ou réunit deux séries |
| **Minuteurs** | B-107 | deux au plus par personne, une seule tétée en cours ; pause, reprise, changement de côté, arrêt, et le temps de chaque côté qui en découle (repris de `web/src/lib/breastfeeding.test.js` et `feedPauses.test.js`) ; deux téléphones qui agissent sur le même minuteur ; action sur un minuteur arrêté ; fin avant le début ; plus de 5 minutes dans le futur |
| **Saisies** | B-107 | `details` valides et invalides pour chaque type ; type désactivé pour la personne ; même `PUT` envoyé deux fois (aucun doublon) ; même identifiant pour une autre personne ou un autre type (conflit) |
| **Logique de sommeil** | B-112 | voir ci-dessous |
| **Agrégats et jours** | B-112 | voir « Le temps » ci-dessous |
| **Mots de passe** | B-103 | 12 caractères ; Argon2id pour les nouveaux ; hachages bcrypt `$2a$` et `$2b$` de la 0.20 acceptés puis convertis à la connexion suivante |

### Logique de sommeil : portage avec ses tests

La logique de sommeil de la 0.20 (`web/src/lib/sleep*.js`) est portée **telle quelle** sur le serveur (B-112, décision de Thomas du 2026-12-09). Ses tests le sont aussi : **les ~95 tests** de `sleep.test.js`, `sleepPhases.test.js`, `sleepProgress.test.js`, `sleepRhythm.test.js`, `sleepBand.test.js`, `sleepTimeline.test.js` et `sleepScenarios.test.js`.

- **Les mêmes entrées donnent les mêmes sorties**, défauts compris. Corriger un défaut est une décision à part, qui viendra avec la refonte de l'algorithme.
- **Les données générées** par `sleepFixtures.js` et `sleepScenarios.js` sont exportées une fois en JSON par un petit script lancé sur la 0.20, avec les résultats attendus. Les tests Kotlin lisent ces fichiers : pas besoin de porter le générateur, et une différence de calcul se voit tout de suite. Ces données sont fictives par construction.
- **Le fuseau devient un paramètre.** La 0.20 calcule dans le fuseau du navigateur ; le serveur calcule dans celui du foyer. Les tests portés passent `Europe/London`, et toute la suite tourne avec un fuseau par défaut de la JVM différent (par exemple `Asia/Kolkata`) : un oubli du fuseau du foyer fait échouer les tests.

### Isolation des foyers et accès

C'est la règle la plus importante : un membre du foyer 1 ne peut jamais lire ni modifier le foyer 2.

- **Une table des routes**, écrite dans les tests, donne pour chaque route son accès (`api.md` : P, P+A, connecté, sans connexion, admin). Un test lit les routes enregistrées dans Ktor et **échoue si une route n'est pas dans la table**. Une nouvelle route ne peut donc pas échapper aux tests ci-dessous.
- **Pour chaque route sous `/households/{h}`**, avec deux foyers fictifs remplis :
  - un membre du foyer 1 qui met l'identifiant du foyer 2 dans l'adresse reçoit `404` ;
  - un membre du foyer 1 qui met dans son propre foyer l'identifiant d'une personne, d'une saisie, d'un médicament, d'une poche, d'une invitation ou d'un membre du foyer 2 reçoit `404` ;
  - après chaque tentative, le foyer 2 est relu avec le compte propriétaire : rien n'a changé.
- **Pour l'aidant** : `403 FORBIDDEN_ROLE` sur les routes de parent, `404` sur une fiche adulte, et seulement ses propres saisies en suppression.
- **Administration** : `403` pour un compte qui n'est pas admin ; mot de passe redemandé à chaque action ; un admin n'accède jamais aux données d'un autre foyer par les routes des foyers ; les réponses de `/admin/households` et `/admin/overview` ne contiennent aucun des prénoms fictifs du test.
- **Export** : tout le foyer 1, rien du foyer 2.
- **Suppressions en cascade** : dernier parent supprimé, le foyer part en entier ; un membre retiré, ses saisies restent avec `entered_by` vide.

### Authentification, sessions et liens

| Sujet | Cas obligatoires |
|---|---|
| Sessions | seul le hachage du jeton est en base ; fin après 90 jours sans usage (horloge fixe) ; « me déconnecter de mes autres appareils » ; changement de mot de passe et blocage qui ferment les sessions ; blocage revérifié à chaque requête |
| Cookie et jeton | cookie `__Host-session` avec `HttpOnly`, `Secure`, `SameSite=Lax`, sans `Domain` ; jeton jamais dans un corps de réponse pour le web ; `Authorization: Bearer` pour Android et iOS, prioritaire sur le cookie |
| Requêtes forgées | toute requête autre que `GET` sans `X-Requested-With: serelina` est refusée, connexion et inscription comprises ; CORS n'autorise que l'origine exacte du web |
| Comptes | inscription et mot de passe oublié répondent toujours `202`, que l'adresse existe ou non ; `EMAIL_NOT_VERIFIED` et `ACCOUNT_BLOCKED` seulement après un mot de passe correct ; nouvelle inscription d'une adresse non confirmée qui annule les anciens liens |
| Limitation des tentatives | partagée entre deux instances de l'app (elle vit en base, plus en mémoire) ; `TOO_MANY_ATTEMPTS` ; purge après 24 heures |
| Liens à usage unique | confirmation d'e-mail (24 h), mot de passe oublié (1 h), invitation (7 jours, annulable) : un deuxième usage, un lien expiré ou annulé sont refusés ; deux usages simultanés, un seul passe (niveau 2) ; au moins 128 bits aléatoires |

### Logs

Le test « canari » de bout en bout, qui vérifie qu'aucune donnée fictive reconnaissable n'arrive dans les logs, est **reporté après la v1.0** (P-07). En v1.0, seulement deux tests unitaires peu coûteux, avec le squelette (B-101) :

- le convertisseur de trace n'écrit ni le message d'une exception ni celui de ses causes ;
- la ligne `http.request` contient le modèle de la route, jamais le chemin réel ni la chaîne de requête.

## Le temps : jours, fuseaux et changements d'heure

Tout est en UTC, chaque foyer a son fuseau, et le serveur découpe les jours (`api.md`, « Format »). C'est là que les erreurs se cachent : une liste de **dates pièges**, partagée par tous les tests, sert à chaque règle qui découpe le temps.

| Date piège | Ce qu'on vérifie |
|---|---|
| 29 mars 2026 à Londres (jour de 23 h) | totaux du jour réel ; plage de nuit en heure locale ; médicament quotidien |
| 25 octobre 2026 à Londres (jour de 25 h) | idem ; une saisie dans l'heure répétée (01:00-02:00) |
| Les mêmes dates à Paris (`Europe/Paris`) | le fuseau du foyer est bien celui qui sert, pas celui de Londres |
| Minuit pile, et une saisie qui chevauche minuit | à quel jour elle compte, selon la règle écrite en B-112 |
| Une nuit de 19:00 à 07:00 | **elle appartient à la date du matin** où elle finit |
| 31 décembre → 1er janvier, 29 février 2028 | changement d'année, année bissextile |
| « 7 jours » | les 6 jours précédents et aujourd'hui, partiel |
| Changement du fuseau du foyer | le nouveau s'applique à toutes les données, anciennes comprises |

Ces cas concernent les agrégats d'Aujourd'hui, du Journal et des Tendances, le résumé de la nuit, le médicament quotidien, la date limite des poches et la logique de sommeil.

## Couverture

- **Les cas obligatoires ci-dessus** sont la vraie mesure : la relecture de chaque carte vérifie qu'ils sont tous là.
- **Kover mesure la couverture** et publie le rapport dans la CI. **Seuil bloquant sur `backend/domain` seulement : 90 % des lignes.** Pas de seuil sur les autres modules : un pourcentage n'y prouverait pas grand-chose, et la table des routes garantit déjà que chaque route est testée.

## GitHub Actions

Un nouveau workflow, `serelina-ci.yml`, qui ne regarde que `serelina/**` et son propre fichier. GitHub Actions est gratuit et sans limite de minutes pour un dépôt public.

| Quand | Ce qui tourne | Durée visée |
|---|---|---|
| **Chaque PR vers `main` qui touche `serelina/`** (hors `serelina/clients/`) | `./gradlew check` : unitaires, base, API, migrations et upgrade, reprise de la 0.20, architecture, seuil de couverture ; script « migrations jamais modifiées » ; garde-fou des fichiers de base ; construction de l'image du backend, puis démarrage avec un PostgreSQL jetable : `/health/ready` répond, le processus ne tourne pas en root (comme `server-image.yml` pour la 0.20) | **moins de 10 minutes** (délai maximal du job : 20 minutes) |
| **Chaque PR qui touche `serelina/clients/` ou `serelina/shared/`** (à partir de C-201) | compilation Android (debug) et web (Wasm), tests de `clients/ui` | moins de 15 minutes |
| **Merge dans `main`** | les mêmes vérifications, puis publication des images dans GHCR, étiquetées avec le commit (`architecture.md`) | idem |
| **La nuit** | rien en v1.0 : tout tourne déjà à chaque PR | — |
| **À la main** (`workflow_dispatch`) | tout, pour relancer sans nouveau commit | — |

- **Les PR Dependabot** passent par la même CI (`veille.md`).
- **Le cache Gradle** (action officielle `gradle/actions/setup-gradle`) garde les dépendances entre deux exécutions.
- **Les PR de documentation** (`docs/`, `design/`, `*.md`) ne lancent pas cette CI et ne changent aucune version, ni celle de `config.yaml`, ni celle de `serelina/gradle.properties`.
- **Si un jour les vérifications deviennent obligatoires pour merger** : un workflow filtré par dossier reste « en attente » sur une PR qui ne touche pas `serelina/`. Il faudra alors un job toujours lancé, qui regarde lui-même les fichiers changés. Rien à faire tant qu'aucune vérification n'est obligatoire.
- **Sur le PC** : `./gradlew check` fait la même chose que la CI, moins l'image Docker. Une à trois minutes visées.

## Ce qui ne change pas pour la 0.20

- `server-image.yml` et `version-bump.yml` restent tels quels. `version-bump.yml` ne regarde que les dossiers de la 0.20 : une PR qui ne touche que `serelina/` ou `.github/` ne demande pas de changer la version de `config.yaml`.
- Les tests de la 0.20 (`node --test` dans `server/` et `web/`) continuent de tourner en local, comme le demande le skill `workflow`. Ils ne tournent pas en CI aujourd'hui, et ce document ne l'ajoute pas : la 0.20 ne reçoit plus que des corrections.

## Après la v1.0

- **Test « canari »** des logs sur un vrai PostgreSQL (P-07) et **CodeQL** (P-08), déjà prévus.
- **Compatibilité N−1 automatique** : les tests d'API de la version précédente joués sur le nouveau schéma, pour les mises à jour sans coupure.
- **Comparaison des descriptions OpenAPI** d'une version à l'autre, pour détecter un changement incompatible avant qu'une ancienne app installée ne casse.
- **Tests d'écran** (captures comparées, ou parcours automatiques sur Android et le web).
- **Tests de charge**, si le nombre de familles le demande.
- **Tests par mutation** (Pitest) sur `backend/domain`, pour vérifier que les tests détectent vraiment les erreurs.
- **Linters** (ktlint, detekt).
- **Une exécution planifiée** de la CI sur `main`, si des problèmes apparaissent entre deux PR.

## Questions pour Thomas

1. **Docker Desktop sur ton PC Windows**, pour que Testcontainers lance PostgreSQL pendant les tests ? Sans lui, les tests de base et d'API ne tourneraient qu'en CI, et chaque essai demanderait un push. **Je recommande oui.**
2. **Seuil de couverture bloquant à 90 % sur `backend/domain`**, et rien sur les autres modules ? L'autre choix est un rapport sans seuil. **Je recommande le seuil**, limité au domaine : c'est là que sont les règles qui touchent à la santé (doses), et il est facile à tenir sur du code pur.
3. **Plus aucune copie anonymisée de la prod.** `adr-001-backend.md`, `architecture.md`, `base-de-donnees.md` et la carte B-003 parlent de « copies anonymisées de la prod » pour les tests. Je propose de ne pas en faire du tout : les tests utilisent des données fictives, et la seule répétition sur de vraies données est celle de B-117, sur une copie qui ne quitte jamais le VPS et dont rien ne sort que des comptages. Anonymiser des données de santé est facile à rater et donne une fausse impression de sécurité. **Je recommande oui** ; ces documents seront alignés dans une PR à part.

## Conséquences

- **B-101 (squelette)** : JUnit 5, Kover, Testcontainers avec le compte applicatif de la prod, les builders (`testFixtures`), la table des routes et son test, le test des codes d'erreur, le test d'architecture, les deux tests de logs, le workflow `serelina-ci.yml` (backend et image).
- **B-102 (migrations)** : le test « tables d'un foyer protégées », les tests de droits des comptes, le script « migrations jamais modifiées », le test d'upgrade (vide jusqu'à la sortie de la v1.0).
- **B-103 à B-105** : les tests d'authentification, de liens à usage unique et d'isolation.
- **B-107 à B-112** : les cas obligatoires de chaque règle ; B-110 porte les tests du congélateur, B-112 ceux du sommeil (export JSON depuis la 0.20) et la liste des dates pièges.
- **B-116 (déploiement)** : la répétition à la main de la sauvegarde, de la migration et de la restauration avant l'ouverture.
- **B-117 (reprise de la 0.20)** : les tests d'import sur un foyer 0.20 fictif ; la répétition sur les vraies données reste sur le VPS.
- **C-201** : le job clients du workflow (Android et web).
- **Documents à aligner** si la question 3 est acceptée : `adr-001-backend.md`, `architecture.md` et `base-de-donnees.md` (« copies anonymisées de la prod »), et la carte B-003 du backlog.
