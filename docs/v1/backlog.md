# Backlog Serelina v1.0

Chaque carte est faite pour **une session Claude Code indépendante** : elle dit le contexte, ce qu'on attend, où regarder, et quand c'est fini. On les prend dans l'ordre des lots, puis selon `docs/v1/plan.md` une fois validé (avec une seconde file pour les clients) ; une carte ne démarre que si ses dépendances sont faites.

## Comment lancer une session

Copier dans Claude Code, depuis la racine du dépôt, à jour de `main` :

> Lis `design/README.md`, `design/decisions.md` et `docs/v1/backlog.md`. Fais la carte **B-XXX** et rien d'autre. Ne touche jamais au code de la 0.20 (`server/`, `web/`) sauf si la carte le dit. Travaille sur une branche courte partie de `main` (par exemple `b-xxx-<sujet>`), commits en français, et ouvre une PR vers `main`. Si une décision manque, arrête-toi et pose la question au lieu d'inventer.

Règles communes à toutes les cartes :

- La 0.20 reste en production et intacte tant que la v1.0 n'a pas fait ses preuves.
- Rien d'inventé : une fonction qui n'est ni dans `design/decisions.md` ni dans la 0.20 n'entre pas sans accord de Thomas.
- v1.0 = une API **sans tâche planifiée** (pas de notifications, pas de rappels, pas d'e-mails de rappel).
- Jamais de donnée de santé ni de prénom dans les logs.
- Jamais de photo d'enfant (règle de Thomas, 2026-12-09).
- Mot de passe : 12 caractères minimum (règle actuelle du backend).
- Pas de modifications non commitées en fin de session : on commit ou on supprime.

Taille : **S** une session courte, **M** une session, **L** une session longue ou deux.

---

## Lot 0 — Cadrage technique (des documents, pas de code)

Les cartes du lot 0 produisent des documents dans `docs/v1/` que Thomas relit et valide. Elles ne changent aucun code.

### B-001 · Choix de la techno du backend v1 (ADR) — M
- **Contexte** : le serveur 0.20 est en Node/Express + better-sqlite3, une base SQLite par foyer (`server/src/households.js`), migrations par `PRAGMA user_version` (`server/src/migrations.js`). Thomas connaît surtout C#/.NET ; les clients seront en Kotlin (Compose Multiplatform).
- **À faire** : `docs/v1/adr-001-backend.md` qui compare trois options — faire évoluer le serveur Node, réécrire en Kotlin/Ktor, réécrire en C#/.NET — sur : effort, réutilisation du code 0.20 (congélateur, auth, sessions, sauvegardes, migrations), partage de code avec les clients, hébergement Docker actuel, tests, maintenance par une seule personne. Une recommandation argumentée.
- **Fini quand** : le document existe, Thomas a tranché, la décision est notée dans `design/decisions.md`.
- **Dépend de** : rien.

### B-002 · Architecture du dépôt et coexistence avec la 0.20 — M
- **À faire** : `docs/v1/architecture.md` : arborescence cible (projet backend, projet web, projet Android, projet iOS, bibliothèques communes Kotlin), où reste la 0.20 (`server/`, `web/`), outils de build (Gradle pour Kotlin, npm ou autre pour le backend selon B-001), conventions de branches (trunk-based : branches courtes partant de `main`, mergées dans `main`, la 0.20 et la v1.0 vivant dans des dossiers séparés), comment les deux versions tournent côte à côte (même machine, sous-domaine, ports), schéma d'ensemble.
- **Fini quand** : validé par Thomas.
- **Dépend de** : B-001.

### B-003 · Base de données et migrations — M
- **Contexte** : une base SQLite par foyer ; la v1.0 ajoute des comptes par e-mail, des foyers à plusieurs parents et aidants, des invitations, des fonctions par personne, le congélateur au niveau du foyer.
- **À faire** : `docs/v1/base-de-donnees.md` : modèle de données v1 (tables, clés, index), ce qui est central (comptes, sessions, invitations ?) et ce qui reste par foyer, outil et format des migrations (versionnées, idempotentes, testées), sauvegarde automatique avant chaque migration, retour arrière, test d'upgrade sur des données fictives, jamais de copie de la prod (s'inspirer de `server/src/upgradeFromProduction.test.js`).
- **Fini quand** : validé ; le modèle couvre tous les écrans de `design/`.
- **Dépend de** : B-001.

### B-004 · Logs et observabilité — S
- **Contexte** : la 0.20 utilise `console.log` (une quarantaine d'appels).
- **À faire** : `docs/v1/logs.md` : logs structurés (JSON), niveaux, identifiant de requête, ce qu'on journalise (requêtes, erreurs, connexions, migrations, sauvegardes) et ce qu'on ne journalise **jamais** (données de santé, prénoms, e-mails en clair, jetons), rotation et rétention, où les lire (k3s), un état de santé (`/health`) et quelques compteurs simples.
- **Fini quand** : validé.
- **Dépend de** : B-001.

### B-005 · Veille technique et mises à jour — S
- **À faire** : `docs/v1/veille.md` + proposition de configuration : mises à jour automatiques des dépendances (Dependabot ou Renovate, regroupées, PR hebdomadaires), alertes de sécurité GitHub, analyse CodeQL, calendrier des versions à suivre (JDK LTS, Kotlin, Ktor, Gradle, PostgreSQL, k3s, Compose Multiplatform, Android SDK, Xcode), v1.0 seulement (pas la 0.20), checklist mensuelle de 15 minutes.
- **Fini quand** : validé ; les fichiers de configuration sont prêts à committer.
- **Dépend de** : B-001.

### B-006 · Contrat d'API v1 — L
- **À faire** : `docs/v1/api.md` (ou OpenAPI `docs/v1/openapi.yaml`) écrit **à partir des écrans** de `design/canvas/HF-*` : authentification, comptes, foyers, membres et rôles, invitations, enfants, fonctions à la carte, saisies (tous les types, minuteurs, corrections), médicaments, température, croissance, congélateur, contractions, réglages, export, suppression, administration, annonces. Pour chaque écran : quels appels il fait. Décider ce qui se calcule côté serveur (agrégats d'Aujourd'hui et des Tendances) ou côté client. Erreurs avec codes stables (comme `server/src/routes/errorCodes.js`).
- **Fini quand** : chaque écran haute fidélité a ses appels ; validé.
- **Dépend de** : B-003.

### B-007 · Migration des données 0.20 → v1.0 — M
- **Contexte** : la 0.20 se connecte avec un nom d'utilisateur, la v1.0 avec un e-mail vérifié ; l'onglet « Maman » de la 0.20 devient des fonctions de parent ; le congélateur passe au niveau du foyer.
- **À faire** : `docs/v1/migration-0.20.md` : correspondance table par table, comptes existants (comment ils obtiennent un e-mail), foyers, saisies, médicaments, congélateur, réglages ; calendrier de bascule ; retour arrière ; communication aux familles.
- **Fini quand** : validé.
- **Dépend de** : B-003.

### B-008 · Plan de tests et intégration continue — S
- **À faire** : `docs/v1/tests.md` : niveaux de tests (unitaires, API, migrations, upgrade depuis la prod), données de test, ce qui tourne dans GitHub Actions et quand, couverture visée sur les règles métier (prochaine dose, planificateur du congélateur, séries de contractions).
- **Dépend de** : B-001, B-002.

### B-009 · Plan de dev — S
- **À faire** : `docs/v1/plan.md` : ordre des lots, jalons (« API utilisable par un client », « app Android en test interne »…), risques et parades. Mettre à jour ce backlog si l'ordre change.
- **Dépend de** : B-001 à B-008.

### B-010 · Audit des écrans et du design — S
- **Contexte** : des écarts existent entre les maquettes basse et haute définition, par exemple sur les écrans d'administration (constaté par Thomas le 2026-12-09).
- **À faire** : `docs/v1/audit-design.md` : comparer, écran par écran, la basse et la haute définition de `design/canvas/`, ainsi que `design/decisions.md` et `design/design-system.md`. Lister les écarts (écran manquant, contenu différent, état oublié, composant hors du design system), et pour chacun la version qui fait foi ou la question à poser à Thomas.
- **Fini quand** : la liste des écarts est validée par Thomas.
- **Dépend de** : rien.

### B-011 · Adapter le design aux décisions prises — L
- **Contexte** : le design a été fait en supposant que la v1.0 garderait SQLite, une API sous Docker Compose et des sauvegardes par cron sur la machine. Depuis, B-001 à B-004 ont choisi Kotlin/Ktor, k3s, PostgreSQL et des sauvegardes par CronJob k3s. Certains écrans et textes ne sont donc plus vrais : par exemple l'écran 42.4 dit « les sauvegardes tournent par cron sur la machine, hors API ».
- **À faire** : corriger `design/` (canvas, `decisions.md`) pour suivre les documents de `docs/v1/` validés, et corriger les écarts retenus par B-010 et la liste « À revoir dans le design » de `docs/v1/api.md`. Mettre à jour les cartes de ce backlog qui décrivent l'ancienne hypothèse (B-101 `docker compose up`, B-116 Docker Compose et cron).
- **Fini quand** : plus aucun écran ni aucune carte ne contredit `docs/v1/` ; validé par Thomas. C'est la dernière carte avant le code (lot 1).
- **Dépend de** : B-001 à B-010.

---

## Lot 1 — Fondations du backend

### B-101 · Squelette du backend v1 — M
- Projet backend selon B-001/B-002, qui démarre à côté de la 0.20 sans la gêner : configuration (fichier d'options comme la 0.20), logs structurés (B-004), `/health`, gestion d'erreurs avec codes stables, tests, image Docker, CI. Selon B-006 : module partagé (formats, codes d'erreur), authentification par cookie (web) ou jeton (apps), connexion temps réel (WebSocket, `LISTEN` / `NOTIFY` de PostgreSQL), description OpenAPI générée à partir du code avec sa page.
- **Fini quand** : `docker compose up` lance la v1 sur son port, la CI est verte.
- **Dépend de** : lot 0 validé.

### B-102 · Migrations et modèle de données — M
- Mettre en place l'outil de migrations (B-003), le schéma initial, la sauvegarde avant migration, le test d'upgrade.
- **Dépend de** : B-101.

### B-103 · Comptes et connexion par e-mail — L
- Inscription (prénom, e-mail, mot de passe 12 caractères, consentement santé non pré-coché), vérification de l'e-mail obligatoire, connexion, sessions, déconnexion, « Me déconnecter de mes autres appareils » (reprendre `deleteOtherSessions` de la 0.20), limitation des tentatives (reprendre `loginThrottle.js`), blocage par l'admin (booléen vérifié à la connexion).
- **Dépend de** : B-102, B-115.

### B-104 · Mot de passe oublié — S
- Demande par e-mail (même réponse que le compte existe ou non), jeton à usage unique valable 1 heure (vérifié à l'ouverture, sans tâche planifiée), nouveau mot de passe (un seul champ côté app), déconnexion des autres appareils.
- **Dépend de** : B-103.

### B-115 · E-mails transactionnels — S
- Trois e-mails seulement : confirmation d'adresse, mot de passe oublié, et « vous avez déjà un compte » (ajouté par Thomas le 14 déc.), en français et en anglais, envoyés à la demande (reprendre la partie SMTP de `mailer.js`). Aucun e-mail de rappel. Fait : `docs/v1/emails.md`.
- **Dépend de** : B-101.

### B-116 · Déploiement de la v1 à côté de la 0.20 — M
- k3s (comme l'ADR, confirmé par Thomas le 15 déc.), à côté de la 0.20 en Docker Compose : manifestes dans `serelina/deploy/k3s/`, tunnel Cloudflare séparé, `api-serelina.candelaresi.fr`, secrets créés sur le VPS, sauvegarde de la nuit et d'avant migration par CronJob (restic + rclone, hors API), procédure de mise à jour et de retour arrière, répétition d'une restauration. Fait : `docs/v1/operations.md`.
- Écrire dans `docs/v1/operations.md` la vérification à la main du temps réel en ligne (deux pods, deux clients connectés), jouée au jalon « API utilisable par un client » (`docs/v1/plan.md`).
- **Dépend de** : B-102, et k3s installé sur le VPS (action de Thomas).

---

## Lot 2 — Le métier côté backend

### B-105 · Foyers, membres, rôles, invitations — L
- Un foyer créé avec le compte ; rôles parent et aidant ; invitation par lien ou QR code, 7 jours, usage unique, annulable, rôle annoncé avant la création du compte ; retirer un membre ; le foyer reste s'il a un autre parent quand un compte est supprimé.
- DDD léger (`audit-ddd.md`) : objet métier `Household` dans `domain` (au moins un parent, invitations).
- **Dépend de** : B-103.

### B-106 · Enfants et fonctions à la carte — M
- Enfants (prénom, date de naissance ou « à venir », sexe fille / garçon / non précisé), passage « jour J » ; fonctions activées par enfant et par parent (dont « Grossesse et contractions » pour la personne enceinte). Parents non genrés.
- **Dépend de** : B-105.

### B-107 · Saisies et minuteurs — L
- Tous les types de la 0.20 (tétée avec côtés et pauses, biberon, couche, sommeil, sortie, température…), minuteurs démarrés et arrêtés côté serveur, deux minuteurs en même temps, pause, correction des heures, saisie après coup, suppression, « qui a saisi ». Reprendre et nettoyer `eventsService.js`.
- DDD léger (`audit-ddd.md`) : objet métier `Timer` dans `domain` ; saisies simples sans objet ; temps réel par `NOTIFY`, pas de bus d'événements.
- **Dépend de** : B-106.

### B-108 · Médicaments — M
- Fiches (préréglages selon le pays, dose habituelle, intervalle, maximum par 24 h, « à la demande »), modifier et retirer une fiche, prises, prochaine dose possible recalculée selon l'heure réelle de prise. Pour les enfants et les parents.
- **Dépend de** : B-107.

### B-109 · Croissance et courbes OMS — S
- Mesures (poids, taille, tour de tête), données OMS (reprendre `web/src/data/who/`), référence demandée si sexe non précisé.
- **Dépend de** : B-106.

### B-110 · Congélateur au niveau du foyer — M
- Reprendre la logique de la 0.20 (`freezerService.js`, `freezerPlanner.js`, `freezerDates.js` et leurs tests) au niveau du foyer : poches numérotées, date limite à 4 mois, historique, modifier, jeter, décongeler avec suggestions, annulation. Supprimer les e-mails d'alerte ; exposer de quoi afficher « poches qui périment » à la volée.
- DDD léger (`audit-ddd.md`) : objet métier `Freezer` dans `domain` (numéros, date limite, décongeler, annuler).
- **Dépend de** : B-105.

### B-111 · Contractions — S
- Saisie début / fin, intensité facultative, séries (nouvelle série après 1 h sans contraction), données pour la carte « Dernière heure » et le graphique de série. Totalement neutre.
- **Dépend de** : B-107.

### B-112 · Agrégats pour Aujourd'hui et Tendances — M
- Selon B-006 : dernières 24 h, résumé de la nuit (plage de nuit), dernières fois, compteurs par jour sur 7 j / 30 j / 3 mois, nuit et siestes. Estimation du prochain sommeil et suggestion « Nuit et siestes » : porter en Kotlin, côté serveur, la logique de la 0.20 qui tourne aujourd'hui dans le navigateur (`web/src/lib/sleep.js`, `sleepGuidance.js` et les fichiers voisins, avec leurs tests) : `predictNextSleep` pour la carte, `detectPhase` (phase 2) pour la suggestion. Sans la refondre, même imparfaite (décision de Thomas, 2026-12-09) ; refonte de l'algorithme = chantier à part.
- **Dépend de** : B-107.

### B-113 · Réglages, export, suppression du compte — M
- Plage de nuit, langue, unités, apparence ; export CSV / JSON ; retrait du consentement ; suppression immédiate et définitive avec confirmation par mot de passe.
- **Dépend de** : B-105.

### B-114 · Administration — M
- Chiffres seulement (jamais de prénom ni de donnée de santé), retrouver un compte par e-mail exact, bloquer la connexion, supprimer, annonce (bannière) avec aperçu, état du serveur en lecture seule. Reprendre `announcement.js`.
- **Dépend de** : B-103.

### B-117 · Migration réelle 0.20 → v1.0 — L
- Écrire et tester l'outil de migration décrit en B-007 (données fictives), les scripts du VPS, la répétition à blanc et la procédure de bascule (`operations.md`, « Migrer une famille depuis la 0.20 »). La bascule des familles elle-même se fait aux jalons J4 et J5 (`plan.md`), quand les apps sont prêtes.
- **Dépend de** : B-105 à B-113.

---

## Lot 3 — Les clients (Kotlin, Compose Multiplatform)

### C-201 · Projet Kotlin Multiplatform — M
- Projets Android, iOS (compilé sur le Mac de Thomas), web (Wasm, bêta assumée), bibliothèque commune ; CI qui compile Android et web, et l'iPhone à la demande ; retrait de l'onde Material sur iOS (une ligne de réglage). Un premier écran affiche la version du serveur (`GET /v1/version`, jalon J1).
- **Dépend de** : B-101 (il s'ajoute au build Gradle de `serelina/` créé par le squelette).

### C-202 · Design system en Compose — L
- Jetons de `design/design-system.md` (couleurs, thèmes clair / sombre / nuit, typographie Inter, espacements, rayons), composants de `design/canvas/Ref-Composants`, icônes de `design/assets/svg/icones/`. Une page de démonstration.
- Avec eux, ce qui sert à plusieurs écrans : feuille, tuiles du +, carte du minuteur et mini-barre.
- Ailleurs, avec l'écran qui fournit leurs données : frise des 24 h (C-205 « Aujourd'hui »), frises du Journal (C-207 « Journal »), graphiques (C-208 « Tendances »), barre d'onglets, rail et panneau de droite (C-203 « Navigation et tailles d'écran »).
- **Dépend de** : C-201.

### C-203 · Navigation et tailles d'écran — M
- Barre d'onglets, rail, barre latérale, trois classes de largeur, changement en direct sans perte d'état, panneau de saisie à droite en moyen et large.
- **Dépend de** : C-202.

### C-204 à C-211 · Les écrans — L chacun
- C-204 Bienvenue, compte, onboarding, mot de passe oublié · C-205 Aujourd'hui · C-206 Saisie (le + et les feuilles) · C-207 Journal · C-208 Tendances · C-209 Foyer et congélateur · C-210 Réglages · C-211 Contractions.
- Référence : les planches `design/canvas/HF-*` et `HF-Tailles*`.
- **Dépend de** : C-203 et les cartes backend correspondantes.

### C-212 · Minuteur sur l'écran verrouillé — M
- Live Activity sur iOS, notification en cours sur Android (100 % local, pas de serveur).
- **Dépend de** : C-206.

### C-213 · Langues — M
- Formats selon la langue (heures, durées, unités, dates), français et anglais d'abord ; la liste des langues prioritaires reste à décider.
- **Dépend de** : C-202.

### C-214 · Assets pour les stores — S
- PNG aux tailles exigées depuis `design/assets/svg/`, icônes d'app, captures ; badges officiels App Store et Google Play.
- **Dépend de** : C-201.

---

## Hors backlog (actions de Thomas)

- Trancher les décisions ouvertes de `design/todo.md`
- Identifiant d'app, réservation du nom sur les stores, recherche de marque
- Installer k3s sur le VPS (phase « k »), en vérifiant la 0.20 avant et après chaque étape : avant B-116
- Ouvrir les comptes développeur Google Play et Apple (payants) : avant le pilote (`docs/v1/plan.md`, J4)

## Après la v1.0 (rappels pour Thomas)

Retirés de la v1.0 parce qu'ils ne sont pas dessinés (décision du 2026-12-08, B-003). Règle : la v1.0 ne fait que ce qui est dessiné dans `design/`. Chacun demande d'abord un passage de design, puis le backend et les clients.

- **P-01 · Rendez-vous** (vaccins, pédiatre) : le design montre « Vaccin 4 mois » dans « À venir » et des anneaux dans le Journal (mois), sans écran de saisie.
- **P-02 · Diversification alimentaire** : fonction activable dans le design (« à partir de 4–6 mois »), sans écran de saisie.
- **P-03 · Premières fois** (jalons de la 0.20) : pas encore dessinées. Ceux déjà notés dans la 0.20 ne sont ni repris ni gardés (Thomas, 22 déc.).

Outillage d'exploitation (ce n'est pas une fonction de l'app, donc pas de passage de design) :

- **P-04 · Skills Claude Code pour l'exploitation** : des skills dans `.claude/skills/` pour que Claude réponde seul à « on en est où ? » : lire et filtrer les logs (`kubectl logs`, fichiers de Vector, par `correlationId`, `accountId` ou `event`), interroger `/health/live`, `/health/ready` et `/metrics`, l'état des pods, des Jobs et de la dernière sauvegarde. En lecture seule, par SSH, sans rien recopier hors du VPS qui contienne une donnée. S'appuie sur `docs/v1/logs.md` (B-004) et sur le déploiement (B-116).
- **P-05 · Historique des logs** : en v1.0, les logs ne vivent que tant que le pod existe (décision du 2026-12-09, B-004). Ajouter un collecteur (Vector) qui copie les logs dans un fichier par jour sur le VPS, avec une purge à 30 jours. Détail dans `docs/v1/logs.md`.
- **P-06 · Surveillance et alertes** : en v1.0, seule l'alerte d'échec de sauvegarde existe (décision du 2026-12-09, B-004). Ajouter Healthchecks.io (gratuit, ne reçoit aucune donnée) : un signal après chaque sauvegarde réussie (e-mail si rien depuis 48 h) et un CronJob qui vérifie l'app toutes les 5 minutes (e-mail si elle ou le VPS ne répond plus). Garder l'e-mail mensuel « tout va bien » de la 0.20.
- **P-07 · Métriques et outils de diagnostic** : retirés de la v1.0 pour rester minimal (décision du 2026-12-09, B-004). `/metrics` au format Prometheus (Micrometer : HTTP, JVM, pool de connexions), un test « canari » en CI qui vérifie qu'aucune donnée fictive reconnaissable n'arrive dans les logs (sur un vrai PostgreSQL), `pg_stat_statements` pour les requêtes lentes, réglages fins des sondes (seuils, pause à l'arrêt), en-tête `CF-Ray` dans les logs.
- **P-08 · CodeQL** : l'analyse de sécurité du code par GitHub, gratuite sur un dépôt public, en configuration par défaut (un clic, aucun fichier). Reportée après la v1.0 pour rester minimal (décision du 2026-12-09, B-005).
- **P-09 · DDD complet du backend** : DDD léger pendant la v1.0, DDD complet après (décision du 2026-12-15). Domaine par domaine : entités, dépôts par agrégat, interfaces de dépôt dans `domain`. Environ 8 à 12 jours si le DDD léger est tenu. Détail dans `docs/v1/audit-ddd.md`.
