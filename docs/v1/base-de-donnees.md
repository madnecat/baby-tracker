# Base de données et migrations

- **Statut** : proposé, en attente de la décision de Thomas (SQLite ou PostgreSQL)
- **Date** : 2026-12-08
- **Carte** : B-003
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, k3s) et `docs/v1/architecture.md` (dépôt public, coexistence avec la 0.20)

## En bref

- **Une décision à prendre : SQLite ou PostgreSQL.** C'est elle qui dit si le backend peut être mis à jour sans aucune coupure. Ma recommandation est **PostgreSQL**, en un seul exemplaire dans k3s, avec deux pods backend. La comparaison est juste en dessous.
- **Le modèle de données est le même dans les deux cas.**
  - Un niveau central : comptes, sessions, foyers, membres, invitations.
  - Les données d'un foyer : personnes (enfants et adultes), fonctions activées, saisies, médicaments, croissance, congélateur, préférences d'affichage.
- **Migrations** : des fichiers SQL numérotés, joués une seule fois chacun, jamais modifiés après le merge, testés en CI. Une sauvegarde est faite avant chaque migration. Le retour arrière passe par l'image précédente de l'app, ou en dernier recours par la restauration de cette sauvegarde.
- **Test d'upgrade** : des schémas figés et des données fictives, comme `server/src/upgradeFromProduction.test.js` aujourd'hui. Aucune copie de la prod dans le dépôt, même anonymisée.

## La décision : SQLite ou PostgreSQL

| | A · SQLite, un fichier par foyer (comme la 0.20) | B · PostgreSQL, une base pour tous les foyers |
|---|---|---|
| Où vivent les données | un fichier central (comptes, sessions, invitations) et un fichier par foyer | un serveur PostgreSQL dans son propre pod, unique, avec son volume |
| Pods backend | **un seul**, parce qu'un fichier SQLite ne s'ouvre bien que depuis un seul processus | **deux**, qui ne gardent aucune donnée |
| Mise à jour du backend | l'ancien pod s'arrête, puis le nouveau démarre : **5 à 10 s de coupure** à chaque déploiement | les pods sont remplacés un par un : **aucune coupure** |
| Panne d'un pod | coupure le temps que k3s le redémarre | l'autre pod continue de répondre |
| Isolation entre foyers | **physique** : chaque foyer est dans son fichier | par le code, avec une seconde barrière dans la base (voir « Isolation des foyers ») et des tests dédiés |
| Migrations | rejouées sur chaque fichier de foyer au démarrage (comme la 0.20) | une seule fois, sur une seule base |
| Sauvegardes | copie des fichiers, restic et rclone (comme la 0.20) | copie de la base chaque nuit (`pg_dump`), restic et rclone |
| Supprimer un foyer | supprimer son fichier | supprimer ses lignes (en cascade) |
| À exploiter en plus | rien | un service de plus : PostgreSQL, ~150 Mo de RAM, une mise à jour majeure par an environ |
| Statistiques de l'admin (tous foyers) | il faut ouvrir tous les fichiers | une requête |
| Migration depuis la 0.20 | proche : SQLite vers SQLite | un import par foyer (B-007, B-117) |

**Pourquoi je recommande B.** L'exigence n° 4 de l'ADR demande un backend « disponible en permanence ». Avec A, chaque déploiement coupe l'API quelques secondes, et une panne coupe tout jusqu'au redémarrage. Avec B, ni l'un ni l'autre. Le prix, c'est un service de plus à faire tourner, et une isolation entre foyers qui ne vient plus des fichiers : elle passe par une règle appliquée par la base elle-même, et c'est testé.

**Ce que A garde pour lui** : la simplicité (un seul processus, des fichiers), l'isolation physique, et une migration depuis la 0.20 plus directe. Si une coupure de quelques secondes par déploiement te convient, A reste une option saine.

`design/decisions.md` dit aujourd'hui « une base SQLite par foyer ». Cette ligne sera mise à jour selon ta décision.

## Le modèle de données

Il est écrit pour PostgreSQL. Avec SQLite, ce sont les mêmes tables, sans la colonne `household_id` dans les fichiers de foyer, et avec des types SQLite.

### Conventions

- **Identifiants** : UUID (version 7, triés dans le temps) partout. Un identifiant ne permet pas de deviner les autres (pas de `/events/41`, `/events/42`).
- **Instants** : `timestamptz`, stockés en UTC. Le fuseau du foyer (`households.timezone`, par exemple `Europe/London`) sert au serveur pour couper les journées de minuit à minuit et calculer la plage de nuit.
- **Dates du calendrier** (date limite d'une poche, date de naissance) : `date`.
- **Mesures** : en entiers et en unités du système international : grammes, millimètres, millilitres, dixièmes de degré. Les unités choisies dans les réglages ne servent qu'à l'affichage.
- **Toute table d'un foyer porte `household_id`**, et ses références vers une autre table du foyer passent par la paire `(household_id, id)`. Une saisie ne peut donc pas pointer vers la personne d'un autre foyer : la base le refuse.
- `created_at` et `updated_at` sur chaque table. `created_by` désigne le compte qui a saisi (l'avatar « qui a saisi » du Journal).

### Schéma complet (option B, PostgreSQL)

`PK` clé primaire, `FK` clé étrangère, `UK` unique. Dans les tables d'un foyer, `household_id` fait partie de chaque clé étrangère vers une autre table du foyer : la référence se fait par la paire (`household_id`, `id`).

```mermaid
erDiagram
  accounts {
    uuid id PK
    text email UK "insensible à la casse"
    timestamptz email_verified_at "vide tant que non vérifiée"
    text password_hash "bcrypt"
    text display_name
    text language "fr, en"
    text units "metric, imperial"
    text theme "light, dark, vide = auto"
    timestamptz health_consent_at "vide = consentement retiré"
    boolean is_admin
    timestamptz blocked_at
    timestamptz created_at
    timestamptz updated_at
  }
  sessions {
    text token_hash PK "SHA-256 du jeton"
    uuid account_id FK
    timestamptz created_at
    timestamptz last_used_at
    timestamptz expires_at
  }
  email_tokens {
    text token_hash PK
    uuid account_id FK
    text purpose "verify_email, reset_password"
    timestamptz expires_at
    timestamptz used_at
    timestamptz created_at
  }
  login_attempts {
    uuid id PK
    text key "hachage de l'IP ou de l'e-mail"
    timestamptz attempted_at
  }
  households {
    uuid id PK
    text timezone "ex. Europe/London"
    time night_start
    time night_end
    timestamptz created_at
    timestamptz updated_at
  }
  memberships {
    uuid household_id PK, FK
    uuid account_id PK, FK
    text role "parent, caregiver"
    uuid person_id FK "fiche de l'adulte, vide pour un aidant"
    timestamptz joined_at
  }
  invitations {
    uuid id PK
    uuid household_id FK
    text token_hash UK
    text role "parent, caregiver"
    uuid created_by FK "accounts"
    timestamptz expires_at "7 jours"
    timestamptz used_at
    uuid used_by FK "accounts"
    timestamptz revoked_at
    timestamptz created_at
  }
  announcements {
    uuid id PK
    jsonb text_by_language
    timestamptz active_from
    timestamptz active_until
    timestamptz created_at
  }
  persons {
    uuid id PK
    uuid household_id FK
    text kind "child, adult"
    text display_name
    text sex "female, male, unspecified"
    date birth_date "vide si à venir"
    date due_date
    text color
    timestamptz created_at
    timestamptz updated_at
  }
  person_features {
    uuid household_id PK, FK
    uuid person_id PK, FK
    text feature PK "breastfeeding, bottle, ..."
    boolean enabled
    timestamptz changed_at
  }
  events {
    uuid id PK
    uuid household_id FK
    uuid person_id FK
    text type "breastfeeding, bottle, diaper, ..."
    timestamptz started_at
    timestamptz ended_at "vide pendant un minuteur"
    uuid medication_id FK "type medication seulement"
    jsonb details "vérifié par backend/domain"
    uuid created_by FK "accounts, vide si compte supprimé"
    timestamptz created_at
    timestamptz updated_at
  }
  medications {
    uuid id PK
    uuid household_id FK
    uuid person_id FK
    text name
    text preset_key "vide pour Autre"
    numeric dose_amount
    text dose_unit
    int interval_minutes
    int max_doses_per_24h
    boolean daily "ex. vitamine D"
    timestamptz archived_at
    timestamptz created_at
    timestamptz updated_at
  }
  growth_measurements {
    uuid id PK
    uuid household_id FK
    uuid person_id FK
    date measured_on
    int weight_g
    int length_mm
    int head_circumference_mm
    text notes
    uuid created_by FK "accounts"
    timestamptz created_at
    timestamptz updated_at
  }
  milestones {
    uuid household_id PK, FK
    uuid person_id PK, FK
    text milestone_key PK
    date completed_on
    uuid created_by FK "accounts"
    timestamptz created_at
  }
  appointments {
    uuid id PK
    uuid household_id FK
    uuid person_id FK
    text title
    timestamptz starts_at
    text notes
    uuid created_by FK "accounts"
    timestamptz created_at
    timestamptz updated_at
  }
  freezer_bags {
    uuid id PK
    uuid household_id FK
    int reference "UK parmi les poches congelées du foyer"
    int quantity_ml "1 à 500"
    date frozen_on
    date expires_on
    text status "frozen, used, expired, discarded"
    timestamptz status_at
    text notes
    uuid created_by FK "accounts"
    timestamptz created_at
    timestamptz updated_at
  }
  display_preferences {
    uuid account_id PK, FK
    uuid household_id PK, FK
    uuid displayed_person_id FK "persons"
    jsonb today_cards "ordre et cartes masquées, par personne"
    jsonb trends_cards
    jsonb dismissed_suggestions
    timestamptz updated_at
  }

  accounts ||--o{ sessions : "ouvre"
  accounts ||--o{ email_tokens : "reçoit"
  accounts ||--o{ memberships : "appartient à"
  households ||--o{ memberships : "réunit"
  persons |o--o| memberships : "fiche de l'adulte"
  households ||--o{ invitations : "invite"
  accounts ||--o{ invitations : "crée ou utilise"
  households ||--o{ persons : "contient"
  persons ||--o{ person_features : "active"
  persons ||--o{ events : "concerne"
  accounts |o--o{ events : "a saisi"
  medications |o--o{ events : "prise de"
  persons ||--o{ medications : "suit"
  persons ||--o{ growth_measurements : "mesure"
  persons ||--o{ milestones : "franchit"
  persons ||--o{ appointments : "a rendez-vous"
  households ||--o{ freezer_bags : "stocke"
  accounts ||--o{ display_preferences : "choisit"
  households ||--o{ display_preferences : "pour ce foyer"
  persons |o--o{ display_preferences : "personne affichée"
```

**Suppressions en cascade** :
- supprimer un compte supprime ses sessions, jetons, préférences et adhésions ; ses saisies restent, avec `created_by` vide (« ancien membre ») ;
- supprimer un foyer supprime toutes ses lignes ;
- supprimer une personne supprime ses saisies, fiches, mesures et fonctions, après confirmation dans l'app.

`login_attempts` et `announcements` ne sont liées à rien : la première est purgée au fil de l'eau, la seconde est gérée par l'administration.

### Niveau central

| Table | Colonnes principales | Remarques |
|---|---|---|
| `accounts` | `id`, `email` (unique, insensible à la casse), `email_verified_at`, `password_hash`, `display_name`, `language`, `units`, `theme` (`light`, `dark` ou vide pour auto), `health_consent_at`, `is_admin`, `blocked_at` | Mot de passe : bcrypt, 12 caractères minimum (vérifié par `backend/domain`). Suppression du compte : immédiate et définitive (`DELETE`). |
| `sessions` | `token_hash` (clé), `account_id`, `created_at`, `last_used_at`, `expires_at` | Seul le hachage du jeton est stocké, comme dans la 0.20. « Me déconnecter de mes autres appareils » supprime les autres lignes. |
| `email_tokens` | `token_hash`, `account_id`, `purpose` (`verify_email` ou `reset_password`), `expires_at`, `used_at` | Mot de passe oublié : 1 heure, usage unique. Le changement de mot de passe supprime toutes les sessions. |
| `login_attempts` | `key` (hachage de l'adresse IP ou de l'e-mail), `attempted_at` | Limitation des tentatives de connexion. Dans la 0.20, elle vit en mémoire, ce qui ne marche plus avec deux pods. |
| `households` | `id`, `timezone`, `night_start`, `night_end`, `created_at` | La plage de nuit est unique pour le foyer. |
| `memberships` | `household_id`, `account_id`, `role` (`parent` ou `caregiver`), `person_id` (la fiche de l'adulte dans ce foyer, vide pour un aidant), `joined_at` | Clé : (`household_id`, `account_id`). Le foyer survit à la suppression d'un compte s'il lui reste un parent. |
| `invitations` | `id`, `household_id`, `token_hash`, `role`, `created_by`, `expires_at` (7 jours), `used_at`, `used_by`, `revoked_at` | QR code ou lien, usage unique, annulable. |
| `announcements` | `id`, `text_by_language`, `active_from`, `active_until` | L'annonce de l'administration. |

### Données d'un foyer

| Table | Colonnes principales | Remarques |
|---|---|---|
| `persons` | `id`, `household_id`, `kind` (`child` ou `adult`), `display_name`, `sex` (`female`, `male` ou `unspecified`, pour un enfant), `birth_date` (vide si « À venir »), `due_date`, `color` | Les enfants, et la fiche de chaque parent (pour ses propres saisies : contractions, médicaments, température). Un aidant n'a pas de fiche. |
| `person_features` | `household_id`, `person_id`, `feature`, `enabled`, `changed_at` | Fonctions à la carte, par personne. Une fonction désactivée cache ses saisies sans les effacer. Liste des fonctions plus bas. |
| `events` | `id`, `household_id`, `person_id`, `type`, `started_at`, `ended_at` (vide pendant un minuteur), `medication_id`, `details` (JSONB), `created_by`, `created_at`, `updated_at` | Une table pour toutes les saisies, comme dans la 0.20. Le contenu de `details` est vérifié par type dans `backend/domain` (détail plus bas). Une saisie supprimée est effacée ; l'« annuler » de l'app la recrée. |
| `medications` | `id`, `household_id`, `person_id`, `name`, `preset_key`, `dose_amount`, `dose_unit`, `interval_minutes`, `max_doses_per_24h`, `daily` (pour un médicament quotidien comme la vitamine D), `archived_at` | La fiche d'un médicament (planche 25 bis). La prochaine dose et le maximum sur 24 h sont calculés par le serveur à partir des saisies. Le retrait archive la fiche et garde l'historique. |
| `growth_measurements` | `id`, `household_id`, `person_id`, `measured_on`, `weight_g`, `length_mm`, `head_circumference_mm`, `notes`, `created_by` | Courbes OMS. |
| `milestones` | `household_id`, `person_id`, `milestone_key`, `completed_on` | Repris de la 0.20 (« premières fois »). |
| `appointments` | `id`, `household_id`, `person_id`, `title`, `starts_at`, `notes` | Pour « Vaccin 4 mois · jeu. 11 déc. » dans « À venir » et les anneaux du Journal (mois). **Question pour Thomas, plus bas.** |
| `freezer_bags` | `id`, `household_id`, `reference`, `quantity_ml` (1 à 500), `frozen_on`, `expires_on`, `status` (`frozen`, `used`, `expired`, `discarded`), `status_at`, `notes`, `created_by` | Au niveau du foyer, comme décidé. Un numéro est unique parmi les poches encore congelées du foyer. La 0.20 confond « périmée » et « jetée », alors que l'historique du design les distingue : `discarded` est ajouté. |
| `display_preferences` | `account_id`, `household_id`, `displayed_person_id`, `today_cards` (ordre et cartes masquées, par personne), `trends_cards`, `dismissed_suggestions` | Ce que chaque compte a choisi d'afficher. Ce sont des réglages d'affichage, pas des règles métier. |

**Fonctions** (`person_features.feature`) : `breastfeeding`, `bottle`, `pumping_freezer`, `solids`, `diapers`, `sleep`, `night_and_naps`, `outings`, `tummy_time`, `medication_temperature`, `growth`, `contractions` (pour la fiche d'un adulte).

**Saisies** (`events.type`) et leur `details` :

| Type | Durée | `details` |
|---|---|---|
| `breastfeeding` | oui | `firstSide`, `sides` (temps à gauche et à droite), `pauses` (début et fin), `quality` et `afterFeed` (facultatifs, à l'arrêt) |
| `bottle` | non | `volumeMl`, `contents` (lait maternel ou infantile) |
| `solids` | non | à préciser : le design active la fonction « Diversification » mais ne montre pas sa saisie (question plus bas) |
| `diaper` | non | `wet`, `dirty`, `consistency` |
| `sleep` | oui | rien en v1.0 (l'algorithme de sommeil est un chantier séparé) |
| `outing` | oui | `location` (facultatif) |
| `tummy_time` | oui | rien |
| `medication` | non | `doseAmount`, `doseUnit` (copiés de la fiche au moment de la prise, pour que l'historique ne change pas si la fiche change) |
| `temperature` | non | `tenthsC` (37,8 °C est stocké 378) |
| `contraction` | oui | `intensity` (facultatif) |

Le nom d'un médicament « Autre… » et la note facultative d'une poche sont les deux seuls textes libres. Ils sont traités comme des données de santé : jamais dans les logs.

**Pourquoi une seule table `events` avec du JSONB**, plutôt qu'une table par type : les écrans Aujourd'hui, Journal et Tendances lisent toutes les saisies d'une personne sur une période, dans l'ordre du temps, et une seule table le fait en une requête. Les règles de chaque type sont écrites en Kotlin dans `backend/domain`, avec une classe par type, testées, et les seules à écrire dans `details`. La base garde, elle, ce qui ne doit jamais casser : le type autorisé, la personne du même foyer, `ended_at` après `started_at`.

### Index

- `events (household_id, person_id, started_at DESC)` : Aujourd'hui, Journal, Tendances.
- `events (household_id, person_id, type, started_at DESC)` : « dernières fois », prochaine dose, côté suggéré.
- `events (household_id, person_id) WHERE ended_at IS NULL` : minuteurs en cours (deux au plus, règle vérifiée par le domaine).
- `freezer_bags (household_id, reference) UNIQUE WHERE status = 'frozen'`, et `freezer_bags (household_id, status, expires_on)` : « poches qui périment ».
- `sessions (expires_at)`, `email_tokens (expires_at)`, `invitations (token_hash) UNIQUE`, `accounts (lower(email)) UNIQUE`.

### Isolation des foyers (option B)

Trois barrières :

1. **Le code** : chaque requête d'un foyer passe par un dépôt de `backend/persistence` qui exige le foyer en paramètre. Le foyer vient de la session et de `memberships`, jamais de ce que le client envoie.
2. **La base** : PostgreSQL applique une règle par ligne (*row-level security*) sur toutes les tables d'un foyer. Une transaction ne voit que les lignes du foyer qu'elle a déclaré. Une requête oubliée ne renvoie donc rien d'un autre foyer, au lieu de tout renvoyer.
3. **Les tests** : pour chaque route, un test vérifie qu'un membre du foyer 1 ne peut ni lire ni modifier le foyer 2.

## Couverture des écrans

| Écran (`design/`) | Tables |
|---|---|
| Bienvenue, compte, connexion, mot de passe oublié | `accounts`, `email_tokens`, `sessions`, `login_attempts` |
| Onboarding : enfant « À venir », fonctions, inviter | `persons` (`due_date`), `person_features`, `invitations` |
| Aujourd'hui : frise 24 h, résumé de la nuit, prochain sommeil, dernières fois, à venir, cartes contextuelles, suggestions, ordre des cartes | `events`, `households` (plage de nuit, fuseau), `medications`, `appointments`, `freezer_bags`, `display_preferences` |
| Le + et les saisies (tétée, biberon, couche, sommeil, médicament, température, sortie, tummy time, contraction, congeler une poche) | `events`, `medications`, `freezer_bags` |
| Minuteurs (deux au plus) | `events` (`ended_at` vide) |
| Journal : jour, semaine, mois, « qui a saisi », correction, oubli, suppression | `events` (`created_by`), `appointments`, `milestones` |
| Tendances, courbes OMS | `events`, `growth_measurements`, `persons` (sexe, naissance), `display_preferences` |
| Contractions : séries, dernière heure | `events` (`contraction`) ; les séries sont calculées par le serveur |
| Foyer : personnes, rôles, congélateur, ajouter un enfant | `persons`, `memberships`, `freezer_bags` |
| Médicaments : fiche, modifier, retirer | `medications` |
| Réglages : personne affichée, plage de nuit, langue, unités, apparence, compte, données, consentement, suppression du compte | `display_preferences`, `households`, `accounts` ; l'export CSV / JSON est calculé, sans table |
| Aidant : Aujourd'hui, le +, carte Congélateur | `memberships` (`caregiver`) |
| Administration web : chiffres, bloquer ou supprimer un compte, annonce, état du serveur | `accounts` (`blocked_at`), `announcements` ; les chiffres sont des comptages |

## Migrations

- **Outil** : Flyway. Il joue des fichiers SQL numérotés (`V001__comptes.sql`, `V002__...`) et note dans une table ce qui a été joué. Il marche avec PostgreSQL comme avec SQLite.
- **Pour accéder aux données en Kotlin**, deux candidats :
  - **Exposed** (JetBrains) : des requêtes écrites en Kotlin, l'option la plus courante avec Ktor ;
  - **SQLDelight** : on écrit le SQL, et il génère le code Kotlin typé.

  Je recommande **Exposed**, en mode « requêtes » et pas en mode « objets », pour garder le SQL visible. Le choix se confirme au squelette (B-101).
- **Règles** :
  1. Un fichier de migration n'est jamais modifié après le merge. Pour corriger, on écrit une nouvelle migration.
  2. Chaque migration tourne dans une transaction : elle passe en entier ou pas du tout.
  3. **Elle reste compatible avec la version précédente de l'app**, parce que pendant une mise à jour sans coupure l'ancien pod tourne encore. On ajoute d'abord : nouvelle colonne facultative, nouvelle table. On ne supprime ou ne renomme que dans une version suivante, quand plus rien ne s'en sert.
  4. Les migrations sont jouées par une tâche Kubernetes dédiée (un *Job*) avant le remplacement des pods, jamais par les pods eux-mêmes. Un pod qui démarre vérifie que la base est à la version attendue ; sinon, il ne se déclare pas prêt (`/health/ready`).
- **Tests en CI** : toutes les migrations sont jouées sur une base vide (PostgreSQL lancé dans la CI), puis le test d'upgrade tourne.
- **Test d'upgrade**, sur le modèle de `upgradeFromProduction.test.js` :
  - chaque version publiée du schéma est figée dans un fichier de test ;
  - des données fictives, mais réalistes, y sont chargées par un script ;
  - toutes les migrations suivantes sont jouées, et on vérifie que rien n'est perdu.

  Les copies anonymisées de la vraie prod (B-008) ne servent qu'en local ou sur le VPS, jamais dans le dépôt (voir `architecture.md`, « Dépôt public »).
- **Sauvegarde avant chaque migration** : le déploiement lance d'abord une copie de la base (`pg_dump`, chiffrée par restic), puis le Job de migration, puis les pods. Si la copie échoue, rien ne continue.
- **Retour arrière** :
  1. D'abord, revenir à l'image précédente de l'app. C'est sans risque, puisque la migration est compatible avec elle (règle 3).
  2. En dernier recours, restaurer la copie faite avant la migration. On perd alors les saisies faites depuis : c'est une décision de Thomas, jamais automatique.
- **Option A (SQLite)** : les mêmes règles, mais les migrations sont rejouées sur chaque fichier de foyer au démarrage du pod unique, et la sauvegarde avant migration copie les fichiers.

## Depuis la 0.20 (pour B-007 et B-117)

Le modèle reprend tout ce que la 0.20 stocke :

| 0.20 | v1.0 |
|---|---|
| un fichier par foyer | une ligne `households` et ses données |
| `users` (identifiant, nom, hachage bcrypt) | `accounts`. Le hachage est gardé, donc pas de nouveau mot de passe. **Il manque l'e-mail** : la 0.20 n'en a pas pour chaque parent. B-117 dit comment chacun ajoute le sien à la migration. |
| `child` | `persons` (`child`) |
| `settings.mom_user_id` | la fiche `persons` (`adult`) de ce parent, avec la fonction `contractions` |
| `settings.hide_contractions`, `hide_baby_medication` | `person_features` désactivées |
| `events` (`details.who = 'mom'` pour un médicament ou une température) | `events` rattachés à la fiche de ce parent ; les autres, à l'enfant |
| médicaments saisis librement | une fiche `medications` créée par nom distinct |
| `growth_measurements` (kg, cm) | `growth_measurements` (g, mm) |
| `milestone_completions` | `milestones` |
| `freezer_bags` | `freezer_bags` (le statut `expired` reste `expired`) |
| `sessions` | non repris : une reconnexion |
| `notification_prefs`, `medication_reminders`, `freezer_alert_runs` | non repris : la v1.0 n'a pas de tâche planifiée |

## Questions pour Thomas

1. **SQLite (A) ou PostgreSQL (B)** ? Je recommande B pour le déploiement sans coupure.
2. **Ce que le design montre sans écran pour le saisir**, et qu'aucune carte du backlog ne couvre :
   - les **rendez-vous** (« Vaccin 4 mois » dans « À venir », anneaux du mois dans le Journal) ;
   - la **diversification** (fonction activable, sans feuille de saisie).

   Je prévois les tables, et on ajoute au backlog une carte de design pour leurs écrans. Ou bien on les retire de la v1.0 ?
3. **Premières fois** : la 0.20 a des jalons (`milestones`). On les garde en v1.0 (« les fonctions de la 0.20 restent »), même si aucune planche haute fidélité ne les montre ?
