# Base de données et migrations

- **Statut** : proposé ; PostgreSQL choisi par Thomas le 2026-12-08, document en relecture
- **Date** : 2026-12-08
- **Carte** : B-003
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, k3s) et `docs/v1/architecture.md` (dépôt public, coexistence avec la 0.20)

## En bref

- **PostgreSQL**, en un seul exemplaire dans k3s, avec deux pods backend : mises à jour sans aucune coupure (choix de Thomas, 2026-12-08). La comparaison avec SQLite reste ci-dessous, pour mémoire.
- **Le modèle de données** ne couvre que ce qui est dessiné dans `design/`. Les rendez-vous, la diversification et les premières fois sont reportés après la v1.0 (voir la fin du document).
  - Un niveau central : comptes, sessions, foyers, membres, invitations.
  - Les données d'un foyer : personnes (enfants et adultes), fonctions activées, saisies, médicaments, croissance, congélateur, préférences d'affichage.
- **Migrations** : des fichiers SQL numérotés, joués une seule fois chacun, jamais modifiés après le merge, testés en CI. Une sauvegarde est faite avant chaque migration. Le retour arrière passe par l'image précédente de l'app, ou en dernier recours par la restauration de cette sauvegarde.
- **Test d'upgrade** : des schémas figés et des données fictives, comme `server/src/upgradeFromProduction.test.js` aujourd'hui. Aucune copie de la prod dans le dépôt, même anonymisée.

## La décision : PostgreSQL plutôt que SQLite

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

**Pourquoi B, choisi le 2026-12-08.** L'exigence n° 4 de l'ADR demande un backend « disponible en permanence ». Avec A, chaque déploiement coupe l'API quelques secondes, et une panne coupe tout jusqu'au redémarrage. Avec B, ni l'un ni l'autre. Le prix, c'est un service de plus à faire tourner, et une isolation entre foyers qui ne vient plus des fichiers : elle passe par une règle appliquée par la base elle-même, et c'est testé.

**Ce que A gardait pour lui** : la simplicité (un seul processus, des fichiers), l'isolation physique, et une migration depuis la 0.20 plus directe. `design/decisions.md` est mis à jour : la v1.0 n'a plus « une base SQLite par foyer ».

## Le modèle de données

### Conventions

- **Identifiants** : UUID version 4, entièrement aléatoires, partout. Un identifiant ne permet pas de deviner les autres (pas de `/events/41`, `/events/42`), et ne contient aucune information (pas de date, contrairement à la version 7).
- **Instants** : `timestamptz`, stockés en UTC. Le fuseau du foyer (`households.timezone`, par exemple `Europe/London`) sert au serveur pour couper les journées de minuit à minuit et calculer la plage de nuit.
- **Dates du calendrier** (date limite d'une poche, date de naissance) : `date`.
- **Mesures** : en entiers et en unités du système international : grammes, millimètres, millilitres, dixièmes de degré. Les unités choisies dans les réglages ne servent qu'à l'affichage.
- **Toute table d'un foyer porte `household_id`**, et ses références vers une autre table du foyer passent par la paire `(household_id, id)`. Une saisie ne peut donc pas pointer vers la personne d'un autre foyer : la base le refuse.
- `created_at` et `updated_at` sur chaque table. `entered_by` désigne le compte qui a fait la saisie (l'avatar « qui a saisi » du Journal), à ne pas confondre avec `person_id`, la personne dont parle la saisie.

### Schéma complet (PostgreSQL)

`PK` clé primaire, `FK` clé étrangère, `UK` unique. Dans les tables d'un foyer, `household_id` fait partie de chaque clé étrangère vers une autre table du foyer : la référence se fait par la paire (`household_id`, `id`).

```mermaid
erDiagram
  accounts {
    uuid id PK
    text email UK "insensible à la casse"
    timestamptz email_verified_at "vide tant que non vérifiée"
    text password_hash "Argon2id, ou bcrypt hérité de la 0.20"
    text display_name
    text language "fr, en"
    text units "metric, imperial"
    text theme "light, dark, vide = auto"
    timestamptz health_consent_at "vide = pas de consentement en cours, accès bloqué"
    timestamptz blocked_at
    text pending_invitation_hash "B-105 : invitation qui attend la confirmation de l'adresse"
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
    text key "HMAC de l'IP ou de l'e-mail, clé du serveur"
    timestamptz attempted_at
  }
  admins {
    uuid account_id PK, FK "accounts ; jamais écrite par l'API"
    timestamptz granted_at
  }
  households {
    uuid id PK
    text timezone "ex. Europe/London"
    time night_start
    time night_end
    boolean freezer_enabled "ne sert plus (B-119), à supprimer"
    timestamptz created_at
    timestamptz updated_at
  }
  memberships {
    uuid household_id PK, FK
    uuid account_id PK, FK
    text role "parent, caregiver"
    uuid person_id FK "avec household_id ; fiche de l'adulte, vide pour un aidant"
    timestamptz joined_at
  }
  invitations {
    uuid id PK
    uuid household_id FK
    text token_hash UK
    text role "parent, caregiver"
    uuid entered_by FK "accounts"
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
  admin_actions {
    uuid id PK
    uuid admin_account_id FK "accounts"
    text action "block, unblock, delete"
    uuid target_account_id "pas de FK : reste après la suppression du compte"
    text reason "abus, demande_rgpd, autre ; vide pour un déblocage"
    timestamptz created_at
  }
  backup_runs {
    uuid id PK
    text kind "nightly, pre_migration"
    timestamptz started_at
    timestamptz finished_at
    text status "ok, failed"
    bigint size_bytes
    smallint disk_free_percent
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
    text growth_reference "female, male ; vide sauf si sexe non précisé"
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
    uuid id PK "choisi par le client ; voir la note pour B-102"
    uuid household_id FK
    uuid person_id FK
    text type "breastfeeding, bottle, diaper, ..."
    timestamptz started_at
    timestamptz ended_at "vide pendant un minuteur"
    uuid medication_id FK "type medication seulement"
    jsonb details "vérifié par backend/domain"
    uuid entered_by FK "accounts, vide si compte supprimé"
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
    uuid entered_by FK "accounts"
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
    uuid entered_by FK "accounts"
    timestamptz created_at
    timestamptz updated_at
  }
  display_preferences {
    uuid account_id PK, FK
    uuid household_id PK, FK
    uuid displayed_person_id FK "avec household_id"
    jsonb today_cards "mode, ordre et cartes masquées (B-112 : pour toutes les personnes)"
    jsonb trends_cards "graphiques choisis, B-112"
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
  accounts |o--o{ events : "a fait la saisie"
  medications |o--o{ events : "prise de"
  persons ||--o{ medications : "suit"
  persons ||--o{ growth_measurements : "mesure"
  households ||--o{ freezer_bags : "stocke"
  accounts |o--o| admins : "administre"
  accounts ||--o{ admin_actions : "admin qui agit"
  memberships ||--o{ display_preferences : "membre qui choisit"
  persons |o--o{ display_preferences : "personne affichée"
```

**Suppressions en cascade** :
- supprimer un compte supprime ses sessions, jetons, préférences et adhésions ; ses saisies pour les autres personnes du foyer restent, avec `entered_by` vide (« ancien membre ») ; toutes ses fiches adultes partent avec leurs contractions, médicaments et températures, même dans un foyer quitté (`persons.account_id`, V007 ; décisions de Thomas du 2026-12-21, B-113) ;
- supprimer un foyer supprime toutes ses lignes ;
- quand le dernier parent supprime son compte, le foyer est supprimé en entier, aidants compris (le foyer ne reste que s'il a un autre parent) ; chaque aidant garde son compte et retrouve un foyer vide à lui (B-113) ;
- supprimer une personne supprime ses saisies, fiches, mesures et fonctions, après confirmation dans l'app.

`login_attempts`, `announcements` et `backup_runs` ne sont liées à rien : la première est purgée après 24 heures, la deuxième est gérée par l'administration, la troisième est écrite par la sauvegarde. `admin_actions` ne référence que l'admin qui agit : le compte visé peut avoir été supprimé.

`display_preferences` référence `memberships` : on ne peut enregistrer des préférences que pour un foyer dont on est membre.

### Niveau central

| Table | Colonnes principales | Remarques |
|---|---|---|
| `accounts` | `id`, `email` (unique, insensible à la casse), `email_verified_at`, `password_hash`, `display_name`, `language`, `units`, `theme` (`light`, `dark` ou vide pour auto), `health_consent_at`, `blocked_at` | `health_consent_at` vide : pas de consentement en cours, l'accès aux données du foyer est bloqué. Un compte repris de la 0.20 est créé avec son consentement (l'heure de l'import : Thomas a l'accord écrit des familles). Mot de passe : Argon2id, 12 caractères minimum (vérifié par `backend/domain`) ; les hachages bcrypt de la 0.20 sont acceptés et convertis à la connexion suivante. Suppression du compte : immédiate et définitive (`DELETE`). `consent_version` (V009, P-30) : la version des textes acceptés à l'inscription, vide pour un compte repris de la 0.20 ou créé par une app d'avant 0.38.0. `pending_invitation_hash` (V004, B-105) : le hachage du lien d'invitation envoyé à l'inscription, utilisé puis effacé à la confirmation de l'adresse. |
| `sessions` | `token_hash` (clé), `account_id`, `created_at`, `last_used_at`, `expires_at` | Seul le hachage du jeton est stocké, comme dans la 0.20. « Me déconnecter de mes autres appareils » supprime les autres lignes. |
| `email_tokens` | `token_hash`, `account_id`, `purpose` (`verify_email` ou `reset_password`), `expires_at`, `used_at` | Mot de passe oublié : 1 heure, usage unique. Le changement de mot de passe supprime toutes les sessions. Un lien expiré est effacé peu à peu, à chaque nouvelle connexion ou nouvel e-mail (P-30). |
| `login_attempts` | `key` (HMAC de l'adresse IP ou de l'e-mail, avec une clé du serveur), `attempted_at` | Limitation des tentatives de connexion. Dans la 0.20, elle vit en mémoire, ce qui ne marche plus avec deux pods. Purgée après 24 heures (l'adresse IP est une donnée personnelle). |
| `admins` | `account_id`, `granted_at` | Les comptes administrateurs (Thomas). L'API ne sait pas écrire dans cette table : elle se remplit à la main, sur le serveur. |
| `households` | `id`, `timezone`, `night_start`, `night_end`, `created_at` | La plage de nuit est unique pour le foyer. |
| `memberships` | `household_id`, `account_id`, `role` (`parent` ou `caregiver`), `person_id` (la fiche de l'adulte dans ce foyer, vide pour un aidant), `joined_at` | Clé : (`household_id`, `account_id`). Le foyer survit à la suppression d'un compte s'il lui reste un parent. |
| `invitations` | `id`, `household_id`, `token_hash`, `role`, `entered_by`, `expires_at` (7 jours), `used_at`, `used_by`, `revoked_at` | QR code ou lien, usage unique, annulable. |
| `announcements` | `id`, `text_by_language`, `active_from`, `active_until` | L'annonce de l'administration. |
| `admin_actions` | `id`, `admin_account_id`, `action` (`block`, `unblock`, `delete`), `target_account_id`, `reason` (`abus`, `demande_rgpd`, `autre`, ou vide), `created_at` | Le « Journal des actions » de l'écran d'administration des comptes (42.5). Aucun e-mail ni texte libre. Pas de purge en v1.0 : quelques lignes par an. Ajoutée le 2026-12-09 (B-004). |
| `backup_runs` | `id`, `kind` (`nightly` ou `pre_migration`), `started_at`, `finished_at`, `status`, `size_bytes`, `disk_free_percent` | L'état des sauvegardes de l'écran « Serveur » (42.4) : dernière sauvegarde, taille de toutes les sauvegardes gardées (B-116), espace disque libre (les pods de l'API ne voient pas le disque du VPS). Une ligne par sauvegarde, écrite par le compte de sauvegarde. Pas de purge en v1.0. Ajoutée le 2026-12-09 (B-004). |

### Données d'un foyer

| Table | Colonnes principales | Remarques |
|---|---|---|
| `persons` | `id`, `household_id`, `kind` (`child` ou `adult`), `display_name`, `sex` (`female`, `male` ou `unspecified`, pour un enfant), `birth_date` (vide si « À venir »), `due_date`, `color`, `growth_reference` (courbes OMS filles ou garçons, choisies quand le sexe est « non précisé »), `account_id` (V007 : le compte à qui est une fiche adulte) | Les enfants, et la fiche de chaque parent (pour ses propres saisies : contractions, médicaments, température). Un aidant n'a pas de fiche. |
| `person_features` | `household_id`, `person_id`, `feature`, `enabled`, `changed_at` | Fonctions à la carte, par personne. Une fonction désactivée cache ses saisies sans les effacer. Liste des fonctions plus bas. |
| `events` | `id`, `household_id`, `person_id`, `type`, `started_at`, `ended_at` (vide pendant un minuteur), `medication_id`, `details` (JSONB), `entered_by`, `created_at`, `updated_at` | Une table pour toutes les saisies, comme dans la 0.20. Le contenu de `details` est vérifié par type dans `backend/domain` (détail plus bas). Une saisie supprimée est effacée ; l'« annuler » de l'app la recrée. **Note pour B-102** : `id` est choisi par le client (`PUT` idempotent, `api.md`), et la clé est ici `id` seul. Un `id` déjà pris dans un autre foyer doit donner une création normale, jamais `409` ni `500`, pour ne rien révéler de l'autre foyer. Le plus simple : une clé (`household_id`, `id`). Même règle pour les autres identifiants choisis par le client. |
| `medications` | `id`, `household_id`, `person_id`, `name`, `preset_key`, `dose_amount`, `dose_unit`, `interval_minutes`, `max_doses_per_24h`, `daily` (pour un médicament quotidien comme la vitamine D), `archived_at` | La fiche d'un médicament (planche 25 bis). La prochaine dose et le maximum sur 24 h sont calculés par le serveur à partir des saisies. Le retrait archive la fiche et garde l'historique. |
| `growth_measurements` | `id`, `household_id`, `person_id`, `measured_on`, `weight_g`, `length_mm`, `head_circumference_mm`, `notes`, `entered_by` | Courbes OMS. |
| `freezer_bags` | `id`, `household_id`, `reference`, `quantity_ml` (1 à 500), `frozen_on`, `expires_on`, `status` (`frozen`, `used`, `expired`, `discarded`), `status_at`, `notes`, `entered_by` | Au niveau du foyer, comme décidé. Un numéro est unique parmi les poches encore congelées du foyer. La 0.20 confond « périmée » et « jetée », alors que l'historique du design les distingue : `discarded` est ajouté. |
| `display_preferences` | `account_id`, `household_id`, `displayed_person_id`, `today_cards` (ordre et cartes masquées, par personne), `trends_cards`, `dismissed_suggestions` | Ce que chaque compte a choisi d'afficher. Ce sont des réglages d'affichage, pas des règles métier. |

**Fonctions** (`person_features.feature`) : `breastfeeding`, `bottle`, `diapers`, `sleep`, `night_and_naps`, `outings`, `tummy_time`, `medication_temperature`, `growth`, `contractions` (pour la fiche d'un adulte). Le congélateur n'est plus une fonction de la personne : il est au foyer (décision de Thomas, 2026-12-14, `audit-design.md`), toujours actif depuis le 2026-12-22 (B-119).

**Saisies** (`events.type`) et leur `details` :

| Type | Durée | `details` |
|---|---|---|
| `breastfeeding` | oui | `firstSide`, `sides` (temps à gauche et à droite), `pauses` (début et fin), `quality` et `afterFeed` (facultatifs, à l'arrêt) |
| `bottle` | non | `volumeMl`, `contents` (lait maternel ou infantile) |
| `diaper` | non | `wet`, `dirty`, `consistency` |
| `sleep` | oui | rien en v1.0 (l'algorithme de sommeil est un chantier séparé) |
| `outing` | oui | `location` (facultatif) |
| `tummy_time` | oui | rien |
| `medication` | non | `doseAmount`, `doseUnit` (copiés de la fiche au moment de la prise, pour que l'historique ne change pas si la fiche change) |
| `temperature` | non | `tenthsC` (37,8 °C est stocké 378) |
| `contraction` | oui | `intensity` (facultatif) |

Les textes libres sont : le nom d'un médicament « Autre… », la note facultative d'une poche, la note d'une mesure de croissance (`growth_measurements.notes`) et le lieu d'une sortie (`location`). Ils sont tous traités comme des données de santé : jamais dans les logs.

**Pourquoi une seule table `events` avec du JSONB**, plutôt qu'une table par type : les écrans Aujourd'hui, Journal et Tendances lisent toutes les saisies d'une personne sur une période, dans l'ordre du temps, et une seule table le fait en une requête. Les règles de chaque type sont écrites en Kotlin dans `backend/domain`, avec une classe par type, testées, et les seules à écrire dans `details`. La base garde, elle, ce qui ne doit jamais casser : le type autorisé, la personne du même foyer, `ended_at` après `started_at`.

### Index

- `events (household_id, person_id, started_at DESC)` : Aujourd'hui, Journal, Tendances.
- `events (household_id, person_id, type, started_at DESC)` : « dernières fois », prochaine dose, côté suggéré.
- `events (household_id, person_id) WHERE ended_at IS NULL` : minuteurs en cours (deux au plus, règle vérifiée par le domaine).
- `freezer_bags (household_id, reference) UNIQUE WHERE status = 'frozen'`, et `freezer_bags (household_id, status, expires_on)` : « poches qui périment ».
- `sessions (expires_at)`, `email_tokens (expires_at)`, `invitations (token_hash) UNIQUE`, `accounts (lower(email)) UNIQUE`.

### Isolation des foyers

Trois barrières :

1. **Le code** : chaque requête d'un foyer passe par un dépôt de `backend/persistence` qui exige le foyer en paramètre. Le foyer vient de la session et de `memberships`, jamais de ce que le client envoie : l'identifiant de foyer présent dans l'adresse d'un appel (B-006) ne sert qu'à le choisir, et il est toujours vérifié dans `memberships`.
2. **La base** : PostgreSQL applique une règle par ligne (*row-level security*) sur toutes les tables d'un foyer. Une transaction ne voit que les lignes du foyer qu'elle a déclaré. Une requête oubliée ne renvoie donc rien d'un autre foyer, au lieu de tout renvoyer.
3. **Les tests** : pour chaque route, un test vérifie qu'un membre du foyer 1 ne peut ni lire ni modifier le foyer 2.

## Sécurité du modèle

Revue faite le 2026-12-08, avant le merge. Ce qui suit fait partie du modèle : B-101 (squelette) le met en place, et des tests le vérifient.

### Dans la base

1. **Le foyer est déclaré par transaction, jamais par connexion** (`SET LOCAL`). Le backend réutilise ses connexions : un foyer déclaré pour toute la connexion fuiterait vers la requête suivante, celle d'un autre parent. Un test enchaîne deux foyers sur la même connexion et vérifie que le second ne voit rien du premier.
2. **Trois comptes PostgreSQL** :
   - un compte propriétaire des tables, utilisé seulement par le Job de migration ;
   - un compte applicatif, sans droit de modifier la structure, soumis aux règles par ligne (`FORCE ROW LEVEL SECURITY` sur toutes les tables d'un foyer, pour que même le propriétaire y soit soumis) ;
   - un compte de sauvegarde (ajouté le 2026-12-09, B-004), utilisé seulement par la sauvegarde de la nuit et celle d'avant migration. `pg_dump` doit lire tous les foyers, ce que `FORCE ROW LEVEL SECURITY` empêche : ce compte a donc `BYPASSRLS`, mais il est en lecture seule, sauf le droit d'ajouter des lignes à `backup_runs`.
3. **L'administration est hors de `accounts`**, dans `admins`, que l'API ne sait pas écrire. Une route qui recopierait un champ de trop ne peut donc pas faire d'un compte un administrateur.
4. **Les chiffres de l'administration** : l'admin, c'est Thomas, et il s'engage à ne pas regarder les données des familles. L'écran d'administration n'affiche que des comptages. Le compte administrateur est protégé comme tout le reste : mot de passe fort et unique, et le mot de passe redemandé à chaque action sur un compte (B-006 : pas de sessions courtes, car ce compte est aussi celui d'un parent).
5. **Aucune donnée dans les logs de PostgreSQL** : ni valeur dans les messages d'erreur (un doublon d'e-mail n'écrit pas l'e-mail), ni paramètre de requête, ni requête lente avec ses valeurs. Seuls les connexions, les erreurs sans détail et les durées sont journalisés.
6. **Toutes les références d'un foyer passent par la paire (foyer, identifiant)**, y compris `memberships.person_id` et `display_preferences.displayed_person_id`. `display_preferences` exige en plus que le compte soit membre du foyer.
7. **`login_attempts` ne stocke que des HMAC** (clé secrète du serveur), jamais un hachage simple d'e-mail ou d'adresse IP qui se retrouverait par essais, et est purgée après 24 heures.
8. **Des tailles maximales dans la base** : `details` (4 Ko), les notes, le nom d'un médicament, les prénoms. Un client ne peut pas remplir le disque.
9. **Un lien ne s'utilise qu'une fois, garanti par la base** (invitation, mot de passe oublié, vérification d'e-mail) : il est consommé en une seule requête, qui ne réussit que s'il n'est ni utilisé, ni annulé, ni expiré. Deux clics simultanés ne peuvent pas passer tous les deux. Les liens contiennent au moins 128 bits aléatoires.

### Accès à PostgreSQL

- Joignable **seulement depuis les pods backend, le Job de migration et le CronJob de sauvegarde** (règle réseau de k3s : `serelina/deploy/k3s/base/network-policies.yaml`). Aucun port publié.
- **Thomas a son propre identifiant** (`create-db-user.sh`, B-114 : lecture seule, soumis à la règle par ligne) pour interroger la base directement, à travers SSH (`kubectl port-forward` sur le VPS), jamais par un port ouvert sur Internet. Ses connexions sont journalisées, sans le contenu des requêtes.
- Mots de passe forts, rangés dans des secrets Kubernetes créés sur le VPS, jamais dans le dépôt.

### À reporter dans l'API (B-101, B-102)

Ces règles ne sont pas dans la base, mais elles touchent aux mêmes données :
- **Mots de passe** : Argon2id pour les nouveaux (bcrypt ignore tout au-delà de 72 octets) ; les hachages bcrypt de la 0.20 sont acceptés et convertis à la connexion suivante.
- **Sessions** : une fin après 90 jours sans utilisation, sans durée maximale (`api.md` : « pas d'expiration courte », B-103). Changer de mot de passe ou bloquer un compte supprime ses sessions, et le blocage est revérifié à chaque requête.
- **Retrait du consentement santé** : il mène à l'export des données puis à la suppression du compte, deux fonctions déjà prévues, à adapter à la nouvelle base. `health_consent_at` vide ne veut donc pas dire « retiré » : c'est un compte sans consentement, et son accès aux données du foyer est bloqué. En pratique, cela n'arrive pas : l'inscription exige le consentement, et les comptes repris de la 0.20 l'ont dès l'import.

### Risques acceptés

- **Les données ne sont pas chiffrées sur le disque du VPS.** Les sauvegardes le sont (restic), mais l'hébergeur pourrait techniquement lire le volume. Le chiffrement du disque n'est pas simple sur ce VPS : risque accepté par Thomas le 2026-12-08.

## Couverture des écrans

| Écran (`design/`) | Tables |
|---|---|
| Bienvenue, compte, connexion, mot de passe oublié | `accounts`, `email_tokens`, `sessions`, `login_attempts` |
| Onboarding : enfant « À venir », fonctions, inviter | `persons` (`due_date`), `person_features`, `invitations` |
| Aujourd'hui : frise 24 h, résumé de la nuit, prochain sommeil, dernières fois, à venir (prochaine dose), cartes contextuelles, suggestions, ordre des cartes | `events`, `households` (plage de nuit, fuseau), `medications`, `freezer_bags`, `display_preferences` |
| Le + et les saisies (tétée, biberon, couche, sommeil, médicament, température, sortie, tummy time, contraction, congeler une poche) | `events`, `medications`, `freezer_bags` |
| Minuteurs (deux au plus) | `events` (`ended_at` vide) |
| Journal : jour, semaine, mois, « qui a saisi », correction, oubli, suppression | `events` (`entered_by`) |
| Tendances, courbes OMS | `events`, `growth_measurements`, `persons` (sexe, naissance), `display_preferences` |
| Contractions : séries, dernière heure | `events` (`contraction`) ; les séries sont calculées par le serveur |
| Foyer : personnes, rôles, congélateur, ajouter un enfant | `persons`, `memberships`, `freezer_bags` |
| Médicaments : fiche, modifier, retirer | `medications` |
| Réglages : personne affichée, plage de nuit, langue, unités, apparence, compte, données, consentement, suppression du compte | `display_preferences`, `households`, `accounts` ; l'export CSV / JSON est calculé, sans table |
| Aidant : Aujourd'hui, le +, carte Congélateur | `memberships` (`caregiver`) |
| Administration web : chiffres, bloquer ou supprimer un compte, journal des actions, annonce, état du serveur | `accounts` (`blocked_at`), `admin_actions`, `announcements`, `backup_runs` ; les chiffres sont des comptages |

## Migrations

- **Outil** : Flyway. Il joue des fichiers SQL numérotés (`V001__comptes.sql`, `V002__...`) et note dans une table ce qui a été joué.
- **Pour accéder aux données en Kotlin**, deux candidats :
  - **Exposed** (JetBrains) : des requêtes écrites en Kotlin, l'option la plus courante avec Ktor ;
  - **SQLDelight** : on écrit le SQL, et il génère le code Kotlin typé.

  Choix confirmé : **Exposed**, en mode « requêtes » (le DSL, l'équivalent de LINQ to SQL en .NET) et pas en mode « objets » (DAO, l'équivalent d'Entity Framework). **Décision de Thomas du 2026-12-20 (B-105)** : les dépôts s'écrivent dans ce DSL, sur les tables décrites dans `persistence/schema/` ; plus de SQL écrit en texte, sauf ce que le DSL ne sait pas dire (`set_config` pour la règle par ligne, `pg_advisory_xact_lock`), toujours avec des paramètres et un commentaire qui dit pourquoi. Les tables restent créées par les migrations Flyway, jamais par Exposed.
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

  Aucune copie de la vraie prod, même anonymisée, ne sert aux tests (décision du 2026-12-14, `tests.md`). La seule passe sur de vraies données est la répétition de l'import (B-117), sur le VPS, qui n'affiche que des comptages.
- **Sauvegarde avant chaque migration** : le déploiement lance d'abord une copie de la base (`pg_dump`, chiffrée par restic), puis le Job de migration, puis les pods. Si la copie échoue, rien ne continue.
- **Retour arrière** :
  1. D'abord, revenir à l'image précédente de l'app. C'est sans risque, puisque la migration est compatible avec elle (règle 3).
  2. En dernier recours, restaurer la copie faite avant la migration. On perd alors les saisies faites depuis : c'est une décision de Thomas, jamais automatique.

## Depuis la 0.20 (pour B-007 et B-117)

Le modèle reprend tout ce que la 0.20 stocke. Le détail, ligne par ligne, est dans `docs/v1/migration-0.20.md` (B-007) ; ce tableau en est le résumé.

| 0.20 | v1.0 |
|---|---|
| un fichier par foyer | une ligne `households` et ses données. `timezone` = `Europe/London` par défaut, nuit de 19:00 à 07:00 (la 0.20 ne stocke pas de nuit) |
| `users` (identifiant, nom, hachage bcrypt) | `accounts`. Le hachage est gardé, donc pas de nouveau mot de passe. **Il manque l'e-mail** : la 0.20 n'en a pas pour chaque parent. `docs/v1/migration-0.20.md` (B-007) : adresse récupérée par Thomas auprès de la famille, compte créé complet (adresse confirmée et consentement santé à l'heure de l'import). `notification_prefs.email` existe pour certains parents, mais n'est pas utilisé. |
| `users.language`, `users.theme` | `accounts.language` (vide → `en`), `accounts.theme` : copiés |
| `child` | `persons` (`child`) |
| chaque parent repris | une fiche `persons` (`adult`) et son adhésion. Pas de fiche adulte sans adhésion |
| `settings.mom_user_id` | L'onglet « Maman » est commun à tout le foyer. `mom_user_id` vient de la configuration de l'add-on et peut être vide. Ses données vont à la fiche adulte du parent qu'il désigne, avec la fonction `medication_temperature`. Vide, ou parent non repris : l'import s'arrête, et Thomas désigne le parent. |
| `settings.hide_contractions` = 1, ou enfant déjà né | fonction `contractions` désactivée sur la fiche de Maman (l'historique reste) |
| `settings.hide_baby_medication` | non repris : il ne fait que replier une section du Journal |
| `settings.feed_prompt` | non repris |
| `events` | Médicament : `who` = `baby` → l'enfant ; `mom` ou pas de `who` → Maman. Température : `who` = `mom` → Maman, sinon l'enfant. Contraction → Maman. Tout le reste → l'enfant. Aucun minuteur en cours (une tétée, un sommeil, une sortie ou une contraction sans `ended_at` arrête l'import). Tétée : `side` et `tags` → `firstSide`, `sides`, `quality` (`both` = répartition vide). `valueC` → `tenthsC`. |
| notes des températures et des sorties | non reprises |
| médicaments saisis librement | une fiche `medications` par personne et par nom distinct (sans tenir compte des majuscules ; noms suggérés reconnus en français et en anglais). Dose, unité et intervalle de la prise la plus récente, chacun peut être vide. `preset_key` rempli si le nom est un nom suggéré (enfant ou adulte). Archivée si la dernière prise date de plus de 30 jours et que son délai est passé |
| `growth_measurements` (kg, cm) | `growth_measurements` (g, mm) |
| `milestone_completions` | pas de table en v1.0 : ni reprises ni gardées (Thomas, 22 déc.) ; la fonction reviendra avec la carte P-03 (premières fois) |
| `freezer_bags` | `freezer_bags` (le statut `expired` devient `discarded` si la date limite n'est pas passée : poche jetée ; `used_at` → `status_at` pour une poche utilisée ; `created_by` → `entered_by`). La 0.20 range déjà le congélateur par foyer |
| `sessions` | non repris : une reconnexion |
| `notification_prefs`, `medication_reminders`, `freezer_alert_runs` | non repris : la v1.0 n'a pas de tâche planifiée |

## Décisions de Thomas (2026-12-08)

1. **PostgreSQL**, un seul exemplaire dans k3s, deux pods backend.
2. **Seulement ce qui est dessiné.** Rendez-vous, diversification et premières fois sont retirés de la v1.0 et gardés en rappel après la v1.0 (backlog, section « Après la v1.0 » ; board, cartes P-01 à P-03 ; note sur le canvas de design).
3. **`entered_by`** plutôt que `created_by`, pour ne pas confondre la personne qui saisit et la personne concernée.
4. **Revue de sécurité du modèle** : intégrée (section « Sécurité du modèle »). Identifiants en UUID version 4, sans date. Risque du disque non chiffré accepté.

## Ajouts du 2026-12-09 (B-004, logs et observabilité)

Décidés en écrivant `docs/v1/logs.md`, et écrits ici parce que le schéma n'est décrit que dans ce document :

1. **`admin_actions`** : le journal des actions de l'écran d'administration des comptes.
2. **`backup_runs`** : l'état des sauvegardes affiché par l'écran « Serveur ».
3. **Un troisième compte PostgreSQL, pour la sauvegarde**, sans lequel `pg_dump` ne peut pas lire la base protégée par `FORCE ROW LEVEL SECURITY`.

## Ajouts du 2026-12-09 (B-006, contrat d'API)

Décidés en écrivant `docs/v1/api.md` :

1. **`persons.growth_reference`** : la référence des courbes OMS d'un enfant de sexe « non précisé », choisie une fois (écran H4.7) et modifiable dans sa fiche.
2. **Un compte n'appartient qu'à un seul foyer en v1.0** : aucun écran ne permet de passer d'un foyer à l'autre. Un index unique sur `memberships.account_id` le garantit ; il pourra être retiré si plusieurs foyers par compte reviennent un jour.
3. **Pas de nom de foyer** : le titre « Le foyer de Léa » se compose à l'affichage à partir des prénoms des enfants.
4. **Le fuseau du foyer** (`households.timezone`) sert au serveur pour découper les jours, et les clients affichent les heures dans ce fuseau.
5. **Médicament « à la demande »** : `interval_minutes` vide et `daily` faux. `max_doses_per_24h` vide = sans maximum.
6. **Poches périmées** : l'API ne stocke pas le statut `expired`, elle le calcule à partir de `expires_on`. Le statut `expired` ne vient que des poches reprises de la 0.20.

## Ajouts du 2026-12-09 (B-007, B-008)

Décidés en écrivant `docs/v1/migration-0.20.md` et `docs/v1/tests.md` :

1. **« Depuis la 0.20 »** suit `migration-0.20.md` : e-mails donnés par la famille, comptes créés complets (adresse confirmée, consentement enregistré), onglet « Maman » commun rattaché au parent de `mom_user_id`, règles de `who`, fiches de médicament, réglages non repris.
2. **`accounts.health_consent_at` vide** = pas de consentement en cours, accès aux données du foyer bloqué (et non « retiré »). Les comptes repris de la 0.20 sont créés avec leur consentement. Le retrait reste : export, puis suppression du compte.
3. **Textes libres** : nom d'un médicament « Autre », note d'une poche, `growth_measurements.notes`, lieu d'une sortie. Tous des données de santé, jamais dans les logs.
4. **`events.id` choisi par le client** : B-102 rend le `PUT` sûr quand l'identifiant existe dans un autre foyer (clé (`household_id`, `id`) le plus simplement).

## Fait en B-102 (2026-12-14)

Le schéma ci-dessus est écrit dans `serelina/backend/persistence/src/main/resources/db/migration` (`V001` à `V003`). Ce que l'écriture a précisé :

1. **Toutes les tables d'un foyer ont pour clé la paire (`household_id`, `id`)**, pas seulement `events`. Un identifiant choisi par le client (`PUT /events/{id}`) peut donc exister dans deux foyers sans conflit ni fuite, et toutes les références d'un foyer passent par la paire, comme prévu.
2. **La règle par ligne** (corrigée après la relecture de la PR 33 : les exceptions ne valent que pour la lecture, une table a une règle de lecture et une règle d'écriture) : la transaction déclare son foyer par `set_config('serelina.household_id', …, true)` (l'équivalent de `SET LOCAL`), dans `Database.inHousehold`. Sans foyer déclaré, une table d'un foyer paraît vide. `households` est protégée aussi. Deux exceptions, pour trouver son foyer avant de le connaître : un compte voit sa propre adhésion (`serelina.account_id`, `Database.asAccount`), et qui tient le lien d'une invitation voit cette invitation (`serelina.invitation_token_hash`). Écrire, modifier ou supprimer exige toujours le foyer déclaré. Conséquences pour **B-105** (foyers) : créer un foyer = tirer son identifiant, le déclarer, puis insérer (le `DEFAULT` de `households.id` ne sert jamais) ; accepter une invitation = lire son foyer avec le lien, déclarer ce foyer, puis la consommer en une seule requête conditionnelle.
3. **Une prise de médicament ne vise qu'un médicament de la même personne** (clé étrangère sur `household_id`, `person_id`, `medication_id`), et une saisie `medication` a toujours son médicament.
4. **Droits** : l'app lit `admins`, `backup_runs` et l'historique des migrations sans pouvoir les écrire ; elle ajoute des lignes à `admin_actions` sans pouvoir les modifier ni les effacer. Le compte de sauvegarde lit tout et n'ajoute qu'à `backup_runs`. `admin_actions.admin_account_id` se vide si l'admin supprime son compte.
5. **Tailles maximales** : `details` 4 Ko ; prénoms et noms de médicament 100 caractères ; notes 500 ; préférences d'affichage 8 Ko.
6. **`/health/ready`** répond `503` tant que la base n'a pas joué toutes les migrations connues de l'app. Une base plus récente que l'app est acceptée (l'ancien pod pendant une mise à jour). Les migrations sont jouées par `app migrate` (Job de k3s en prod, service `migrate` de docker compose en local), jamais par les pods.
7. **Reste à faire ailleurs** :
   - la sauvegarde avant migration et le retour arrière sont des procédures d'exploitation : **faites en B-116** (déploiement de la v1 sur le VPS, `operations.md`), ainsi que les réglages de logs de PostgreSQL (point 5 de « Sécurité du modèle ») ;
   - les **chiffres de l'administration** (comptages sur tous les foyers) ne passent pas la règle par ligne : **B-114** (administration) les lit par une fonction dédiée, qui ne renvoie que des comptages (**fait**, V008) ;
   - les tables Exposed et les dépôts sont écrits par chaque carte avec ses routes (B-103 comptes, B-105 foyers, B-107 saisies…) ;
   - le test « un lien ne sert qu'une fois » vient avec la requête qui consomme le lien (B-103, B-104, B-105) ;
   - le premier schéma figé du test d'upgrade : à la sortie de la v1.0, en gardant les propriétaires et les lignes de `flyway_schema_history` (`db/frozen/README.md`) ;
   - un mot de passe de démo connu pour les comptes du foyer de démo : **B-103** (comptes).

## Fait en B-105 (2026-12-20)

Foyers, membres, rôles, invitations. Ce que l'écriture a précisé :

1. **Migration `V004`** : `accounts.pending_invitation_hash`, le hachage du lien d'invitation reçu par `POST /auth/signup` (`invitationToken`). La confirmation de l'adresse le lit, l'efface, et fait rejoindre le foyer si l'invitation est encore en attente ; sinon le compte reçoit son propre foyer. Compatible avec la 0.5.1 (une colonne vide de plus).
2. **Dépôts** : `persistence/household/` (`Households.kt`, `Memberships.kt`, `Persons.kt`, `Invitations.kt`), écrits en DSL Exposed sur les tables de `persistence/schema/` (ceux de B-103 aussi ; `Jdbc.kt` et son SQL en texte disparaissent). L'objet métier `Household` (`domain/household`) garde la règle « au moins un parent » ; `Invitation` sait si elle est en attente et qui peut l'accepter ; `HouseholdUsage` dit si un foyer est vide.
3. **Au moins un parent, même en concurrence** : retirer un membre verrouille la ligne du foyer (`SELECT … FOR UPDATE`) avant de relire les membres. Deux parents qui se retirent l'un l'autre en même temps ne laissent pas un foyer sans parent.
4. **Accepter une invitation**, en une transaction : lire l'invitation par son lien (exception de lecture `serelina.invitation_token_hash`), vérifier le foyer actuel (déclaré à son tour) sans rien écrire, déclarer le foyer de l'invitation, la consommer en une seule requête conditionnelle (usage unique, testé avec huit acceptations simultanées), puis seulement supprimer l'ancien foyer vide et insérer l'adhésion.
5. **Fiche adulte** : un parent a toujours la sienne ; un parent qui rejoint un foyer en reçoit une nouvelle, même s'il y revient. Un membre retiré laisse sa fiche dans le foyer et retrouve un foyer vide à lui (décision de Thomas du 2026-12-20).
6. **Après la relecture technique de la PR 51** :
   - un parent retiré voit ses invitations en attente annulées (sinon il pourrait revenir comme parent par un lien créé avant) ;
   - accepter une invitation verrouille aussi le foyer actuel, dans l'ordre des identifiants, avant de vérifier qu'il est vide ; un foyer qui attend une invitation envoyée n'est pas vide ;
   - les routes de parent revérifient l'adhésion dans la transaction qui lit ou écrit (`HouseholdAccess.inParentHousehold`).
7. **Exceptions assumées à « le foyer vient de la session »** (point 1 de « Sécurité du modèle ») : `inspect` et `accept` déclarent le foyer **lu dans l'invitation** trouvée par le hachage du lien ; c'est le lien (256 bits) qui donne le droit de voir les prénoms des enfants (api.md) ou d'entrer. Accepter une invitation, et retirer un membre (qui reçoit un foyer vide), déclarent plusieurs foyers l'un après l'autre dans la même transaction ; chaque écriture vise le foyer déclaré à ce moment-là.
8. **Compatibilité de V004 avec la 0.5.1** (pendant une mise à jour, les deux versions tournent) : un lien de confirmation traité par un pod 0.5.1 laisse le hachage d'invitation sur le compte (sans effet : il n'est relu qu'à une confirmation) ; et la 0.5.1 refuse `invitationToken` (`400`). Aucun client ne l'envoie avant la v1.0 : sans conséquence.
9. **Reporté** : un parent qui revient dans le foyer reçoit une nouvelle fiche adulte (l'ancienne reste, sans `accountId`) → à revoir avec B-106 (enfants et fonctions) si besoin ; le choix « invitation, sinon son propre foyer » à la confirmation est dans `app` (`Joining`) → `domain` avec **P-09** (DDD complet) ; la relecture par le superutilisateur avec témoin (tests.md, isolation) est vérifiée ici par l'API seulement → harnais d'isolation commun avec **B-107**.

## Fait en B-106 (2026-12-20)

Enfants et fonctions à la carte. Ce que l'écriture a précisé :

1. **Migration `V005`** : `persons.display_name` devient facultatif, seulement pour un enfant sans date de naissance (H7.4 bis : « Prénom (facultatif si à venir) ») ; un enfant a toujours une date, de naissance ou prévue (deux contraintes CHECK). Compatible avec la 0.6.0 tant qu'aucun enfant à venir sans prénom n'existe : vérification à faire avant un retour arrière (`operations.md`, « Retour arrière »).
2. **Objet métier `Child`** (`domain/person`) : né ou à venir, prénom obligatoire une fois né, dates plausibles dans le fuseau du foyer, jour J, prénom sans caractère de contrôle ; la référence OMS est gardée si le sexe change (« demandée une seule fois »). `Feature` dit quelles fonctions vont à un enfant ou à une fiche adulte, et lesquelles sont les essentiels.
3. **Après le jour J**, la date prévue est gardée (sans usage en v1.0 : l'âge corrigé n'est pas dessiné) ; les essentiels s'activent sauf ceux déjà choisis (`INSERT … ON CONFLICT DO NOTHING`) ; `contractions` passe à `enabled = false` sur les fiches adultes s'il ne reste aucun enfant à venir (une autre grossesse la garde).
4. **Dépôts** : `Persons.kt` (liste, avec les fonctions activées), `Children.kt` (lire en verrouillant, créer, modifier, supprimer), `PersonFeatures.kt`, en DSL Exposed. Supprimer un enfant efface ses saisies, médicaments, mesures et fonctions par les clés étrangères `ON DELETE CASCADE`.
5. **Fiche adulte** : elle naît avec « Médicaments et température » activée (`Feature.ADULT_DEFAULTS`, décision de Thomas du 2026-12-20 : tout ce qui sert est actif, on retire ce qu'on ne veut pas) ; « Grossesse et contractions » s'active à la main, car elle ne concerne que la personne enceinte. Les dépôts des personnes prennent toujours le foyer en paramètre et le filtrent, en plus de la règle par ligne (« Sécurité du modèle », point 1).

## Fait en B-107 (2026-12-20)

Saisies, minuteurs et temps réel. Pas de migration : la table `events` de V002 suffisait. Ce que l'écriture a précisé :

1. **`details` par type** (`domain/event`, une classe par type) : lu strictement (un champ inconnu, un texte à la place d'un nombre, une valeur hors liste répondent `VALIDATION_FAILED` avec le chemin, par exemple `details.sides.left`). Valeurs fermées reprises de la 0.20 : qualité `efficient`, `searching`, `dozed`, `hard_latch` (une seule, maquette H2.6) ; après `satisfied`, `still_hungry` ; biberon `formula`, `breast_milk`, `mixed` (volume obligatoire, 1 à 1 000 ml) ; consistance `watery`, `soft`, `normal`, `hard` (seulement avec des selles) ; intensité `mild`, `moderate`, `strong`. Température de 300 à 450 dixièmes de degré. Lieu d'une sortie : 100 caractères au plus.
2. **Saisie instantanée** (biberon, couche, médicament, température) : `ended_at = started_at`.
3. **Minuteur de tétée** (objet métier `Timer`) : son état est dans `details` pendant qu'il tourne : `currentSide`, `sideSince` (vide en pause), `sides` (secondes déjà comptées), `pauses` (20 au plus). À l'arrêt, `currentSide` et `sideSince` disparaissent. Corriger les heures d'une tétée terminée coupe ses pauses à ses bornes et ramène `sides` à la durée sans pauses (même répartition).
4. **Deux minuteurs au plus par personne, et jamais deux du même type** (la règle de la carte, « une seule tétée en cours », étendue : deux sommeils en même temps n'ont pas de sens). La ligne de la personne est verrouillée (`FOR NO KEY UPDATE`) pour créer une saisie : deux téléphones qui démarrent en même temps passent l'un après l'autre. Pour changer une saisie, la personne puis la saisie sont verrouillées, toujours dans cet ordre.
5. **`details` en `jsonb`** : un petit type de colonne pour Exposed (`Columns.kt`), sans le module JSON d'Exposed.
6. **Temps réel** : `pg_notify('serelina_live', …)` dans la transaction qui écrit (envoyé au commit seulement, rien si elle est annulée ou rejouée), et une connexion par copie de l'API, hors du pool, qui fait `LISTEN` (`persistence/live`). Le contenu de l'avis : des identifiants et une sorte de changement, jamais de données de santé.

## Fait en B-108 (2026-12-21)

1. **Pas de migration** : la table `medications` de V002 suffit.
2. **Objet métier `Medication`** (`domain/medication`) : nom (nom suggéré ou « Autre… »), dose habituelle facultative, règle (intervalle **ou** une fois par jour **ou** à la demande, maximum sur 24 h facultatif). `stateAt` calcule l'état à partir des heures réelles des prises (26 h de prises lues, et la plus récente de chaque fiche).
3. **Noms suggérés** (`MedicationPresets`) : une liste dans le code, la même pour tous les pays et toutes les personnes en v1.0, **le nom seulement** (ni dose, ni délai, ni maximum : décision de Thomas, 21 déc.). `preset_key` + `name` anglais stocké (`Paracetamol`), l'app traduit.
4. **Dépôt** `Medications.kt` en DSL Exposed : créer, lire (verrouillée), remplacer, archiver, fiches actives, heures des prises (`doseTimes`).
5. **Retrait** : `archived_at` ; la fiche n'est plus listée, ses prises restent, et une prise peut encore la viser (notée après coup).

## Fait en B-109 (2026-12-21)

1. **Pas de migration** : la table `growth_measurements` de V002 suffit (grammes, millimètres, au moins une valeur, note de 500 caractères au plus).
2. **Objet métier `GrowthMeasurement`** (`domain/growth`) : au moins une valeur, plages plausibles (poids 200 g à 60 kg, taille 15 cm à 1,80 m, tour de tête 15 à 70 cm, plus strictes que les contraintes de la base), jour entre la naissance et aujourd'hui (jamais pour un enfant à venir), note sans caractère de contrôle sauf le retour à la ligne.
3. **Courbes OMS** (`WhoCurves`) : les tables LMS de la 0.20 (`web/src/data/who/`, poids et tour de tête jusqu'à 60 mois, taille couchée jusqu'à 24 mois) copiées en CSV dans `domain/src/main/resources/who/`, même calcul que `web/src/lib/whoPercentiles.js`. Seulement les courbes : aucun centile d'une mesure n'est calculé.
4. **Dépôt** `GrowthMeasurements.kt` en DSL Exposed : créer, lister (par jour de mesure), lire verrouillée, remplacer, supprimer ; chaque requête filtre le foyer **et** l'enfant. `entered_by` : le compte qui a saisi.
5. **Référence** : le sexe de l'enfant, ou `persons.growth_reference` s'il est « non précisé » (choisie par `PATCH …/persons/{p}`, B-106).

## Fait en B-110 (2026-12-21)

1. **Migration V006** : `freezer_bags.status_by` (compte qui a décongelé ou jeté la poche, `null` au congélateur ; `ON DELETE SET NULL`), pour que l'aidant n'annule que sa propre décongélation (décision de Thomas du 2026-12-21). Retour arrière vers 0.10.0 sans risque : l'ancienne version ignore la colonne. Le reste vient de V002 (`freezer_bags`). Un numéro ne sert qu'une fois dans le foyer (règle de la 0.20, vérifiée par `Freezer`) ; l'index « un numéro par poche congelée » (`status = 'frozen'`) reste le filet de sécurité de la base.
2. **Objet métier `Freezer`** (`domain/freezer`) : toutes les poches du foyer, le fuseau et l'heure ; il décide du numéro suivant, des dates, de ce qui est encore au congélateur, de l'historique et de l'annulation, et rend les poches changées. `ThawPlanner` : le planificateur de la 0.20, fonction pure. « Périmée » se calcule à la lecture, rien ne s'écrit quand la date passe.
3. **Dépôt** `FreezerBags.kt` en DSL Exposed : lire toutes les poches du foyer, créer, enregistrer les poches changées. Chaque requête filtre le foyer.
4. **Verrou du congélateur** : `pg_advisory_xact_lock` sur `freezer:<foyer>` (comme `lockAttemptKey`), pris après le verrou partagé du foyer : deux écritures simultanées (deux parents, ou un parent et l'aidant) passent l'une après l'autre sur l'état à jour (numéro suivant, poche déjà décongelée). Les réglages du foyer (B-113) modifient la ligne `households` : ils prennent le verrou **exclusif** du foyer (`HouseholdAccess.inParentHouseholdLocked`) au lieu du partagé, sinon deux changements simultanés s'attendraient l'un l'autre.
5. **`status_at`** : l'heure de la décongélation ou du jet ; `null` au congélateur et pour une poche périmée. `entered_by` : le compte qui a congelé la poche.
6. **Écarts voulus avec la 0.20** : jeter donne `discarded` (la 0.20 écrivait `expired`) ; un jour de congélation dans le futur est refusé ; l'annulation n'a qu'un code de refus (`FREEZER_UNDO_UNAVAILABLE`) et s'arrête à la fin du jour de la date limite ; une poche inconnue répond `404` ; à coût égal, les suggestions se départagent par numéro. Le planificateur ne regarde pas les totaux au-delà de la cible + 560 ml (jamais gagnants) : sa mémoire reste petite quel que soit le stock.
7. **Dates** : une date reçue doit avoir la forme `AAAA-MM-JJ` (quatre chiffres pour l'année) : `+6000000-01-01` répond `400`, plus `500` (vaut pour toutes les routes qui lisent une date).

## Fait en B-111 (2026-12-21)

1. **Pas de migration** : une contraction est une ligne de `events` (type `contraction`, `details.intensity` facultatif), écrite par les routes des saisies (B-107). Lecture par l'index `events_person_type_time_idx`.
2. **Séries calculées à la lecture** (`domain/contraction` : `ContractionSeries`, `ContractionWindow`, fonctions pures), jamais enregistrées : une contraction corrigée ou supprimée recoupe les séries d'elle-même. Nouvelle série à 60 min de calme ou plus (de la plus tardive des fins au début suivant).
3. **Dépôt** `Contractions.kt` en DSL Exposed : toutes les contractions d'une personne, filtrées sur le foyer. Volume attendu : quelques centaines par grossesse ; tout est relu à chaque appel.

## Fait en B-113 (2026-12-21)

1. **Migration V007** : `persons.account_id` (à quel compte est une fiche adulte, `ON DELETE CASCADE`), rempli pour les fiches actuelles d'après `memberships` ; des index sur les colonnes qui désignent un compte, parcourues à chaque suppression. Une fiche détachée avant V007 n'a pas de compte. Langue, unités, thème, plage de nuit et fuseau avaient déjà leurs colonnes ; « Auto » est un `theme` vide.
2. **Supprimer un compte** (`app/account/AccountDeletion`, une seule transaction) : le foyer est verrouillé, `Household.closeAccount` (domaine) dit s'il reste, puis les fiches adultes, ou le foyer entier, partent par les clés étrangères `ON DELETE CASCADE`. La suppression par l'administration (B-114) appelle le même code.
3. **Export** (`HouseholdExportRows.kt`) : lu sous la règle de sécurité par ligne (RLS) du foyer, saisies au fil de l'eau, en une transaction qui verrouille le foyer (fichier cohérent). Rien n'est écrit sur le disque du serveur.
4. **Sauvegardes** : une donnée supprimée reste dans les sauvegardes chiffrées jusqu'à leur expiration (`serelina/deploy/backup/backup.sh` : 7 quotidiennes, 4 hebdomadaires, 12 mensuelles, et rien de plus de 360 jours). Écrit dans la politique de confidentialité ; après une restauration, les comptes supprimés depuis la sauvegarde sont à supprimer de nouveau.

## Fait en B-114 (2026-12-22)

1. **Migration V008** : la fonction `admin_household_counts()` lit tous les foyers et ne renvoie que des comptages et des dates (membres, aidants, enfants, saisies, création, dernière activité). Elle s'exécute avec les droits du propriétaire (`SECURITY DEFINER`). La règle par ligne s'applique aussi au propriétaire : quatre règles de lecture `comptages_admin` lui ouvrent les tables comptées, seulement quand il agit à travers une fonction (`session_user <> current_user`). L'API n'a que le droit d'appeler la fonction.
2. **Tables déjà là** (V001) : `admins`, `admin_actions`, `announcements`, `backup_runs`. L'API lit la première et la dernière sans pouvoir y écrire.
3. **`admins` se remplit sur le serveur** : `deploy/k3s/scripts/admin.sh`. En local : `serelina/local/admin-demo.sql`.
4. **Une seule annonce** : publier remplace la précédente, avec un nouvel identifiant.
5. **Compte PostgreSQL personnel** : rôle intégré `pg_read_all_data`, transactions en lecture seule par défaut, aucun droit d'écriture. Sans foyer déclaré, les tables des foyers paraissent vides. Il lit en revanche les tables centrales (adresses e-mail et hachages compris), les empreintes des mots de passe PostgreSQL, et un foyer s'il le déclare exprès (`set_config`).

## Fait en B-119 (2026-12-22)

1. **Pas de migration, exprès** : l'app ne lit ni n'écrit plus `households.freezer_enabled` (V002), mais la colonne reste. Pendant un déploiement, les copies de la 0.16.0 tournent encore et la lisent ; la supprimer tout de suite les casserait, et empêcherait un retour arrière.
2. **À faire ensuite** : une migration `ALTER TABLE households DROP COLUMN freezer_enabled`, dans une version **suivante**, une fois la 0.17.0 en ligne et sans retour arrière prévu. D'ici là, un nouveau foyer y a la valeur par défaut (`false`), que la 0.17.0 ne lit pas ; en cas de retour à la 0.16.0, voir « Retour arrière » dans `operations.md`.
3. **Le rôle d'un membre ne change plus** : `memberships.role` s'écrit à l'entrée dans le foyer, jamais ensuite.

## Fait en P-30 (2026-12-29)

1. **Migration V009** : `accounts.consent_version`, du texte de 20 caractères au plus. L'app envoie la date « En vigueur depuis » des pages légales (`LEGAL_VERSION`, `clients/ui/.../account/LegalLinks.kt`) ; l'API vérifie que c'est une date et ne la compare à rien. La colonne accepte le vide : l'API d'avant continue d'écrire pendant un déploiement.
2. **`email_tokens`** : les liens expirés s'effacent, par paquets de 100, quand quelqu'un se connecte, s'inscrit ou demande un e-mail. Il n'y a pas de tâche planifiée.
3. **Sauvegardes** : en plus du tri par sorte, tout ce qui a plus de 360 jours est effacé, sauvegardes d'avant migration et à la main comprises. Google Drive garde encore 30 jours ce qu'on y supprime : d'où « treize mois » dans les textes.
4. **Tables de croissance** : les six tables ont été comparées, valeur par valeur, à celles que publie l'OMS (consultées le 29 décembre 2026). Aucune différence.
