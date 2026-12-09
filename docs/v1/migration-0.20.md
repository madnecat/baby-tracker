# Migration des données 0.20 → v1.0

- **Statut** : proposé, en relecture
- **Date** : 2026-12-09
- **Carte** : B-007 (l'outil et la bascule réelle : B-117)
- **S'appuie sur** : `docs/v1/base-de-donnees.md` (schéma v1, section « Depuis la 0.20 »), `docs/v1/api.md` (comptes, connexion, saisies), `docs/v1/architecture.md` (coexistence sur le VPS, dépôt public), `docs/v1/logs.md` (rien de personnel dans les logs), et le code de la 0.20 : `server/schema.sql`, `server/src/migrations.js` (version 8), `server/src/households.js`, `web/src/lib/medications.js`, `server/src/fixtures/productionData.js`

## En bref

- **Une famille à la fois, quand elle est prête.** La 0.20 continue de tourner sans changement ; chaque famille choisit son soir de bascule, après une annonce.
- **Un outil d'import** lit une copie du fichier SQLite du foyer et écrit dans PostgreSQL, **en une seule transaction** : tout passe ou rien n'est écrit. Il ne modifie jamais la 0.20. Un mode « essai » fait tout, puis annule, et affiche les comptages.
- **Les e-mails** : chaque famille envoie à Thomas l'adresse de chaque parent. L'import crée les comptes avec ces adresses, **non confirmées**, et garde les mots de passe de la 0.20. Le parent se connecte à la v1.0 avec son e-mail et **son mot de passe habituel**, puis confirme son adresse par le lien reçu. Aucun nouvel écran.
- **L'onglet « Maman »** devient la fiche adulte du parent concerné, avec ses fonctions (contractions, médicaments et température). Chaque parent reçoit sa fiche adulte, comme à l'inscription en v1.0.
- **Le congélateur** est déjà rangé par foyer dans la 0.20 (un fichier par foyer, un enfant par foyer) : il passe tel quel.
- **Non repris** : les sessions (on se reconnecte), les rappels par e-mail, les premières fois (gardées de côté, carte P-03), et deux réglages d'affichage. Le détail est plus bas.
- **Retour arrière** : tant que la 0.20 tourne, une famille peut y revenir. Ses comptes et ses données 0.20 n'ont pas bougé.

## Ce que la 0.20 stocke vraiment

Lu dans le code (`server/schema.sql`, version 8 de `migrations.js`) :

- **Un fichier SQLite par foyer** (`households/<slug>/data.db`). Rien n'est partagé entre foyers. Le nom du dossier (`slug`) est choisi par Thomas et peut contenir un nom de famille : il n'est jamais repris ni journalisé.
- **Un seul enfant par foyer** (`child`, une ligne, `id = 1`), avec prénom, date de naissance et sexe (`male` ou `female`).
- **Des parents** (`users`) : identifiant de connexion (`username`), prénom (`display_name`), hachage bcrypt (`bcryptjs`, coût 10), langue, thème. Pas d'e-mail. Un même identifiant ne peut pas exister dans deux foyers.
- **L'onglet « Maman » est commun au foyer.** Tous les parents le voient. `settings.mom_user_id` dit seulement quel parent est « Maman », pour les rappels par e-mail ; il vient de la configuration de l'add-on et peut être vide.
- **Les saisies** (`events`) : un type, un début, une fin, des détails en JSON écrits par le navigateur, `created_by`. Les détails dépendent du type (tableau plus bas).
- **Les médicaments n'ont pas de fiche** : chaque prise porte le nom, la dose, l'unité et l'intervalle. Le champ `who` dit si la prise est pour « baby » ou « mom ». **Une prise sans `who` est à Maman** : ce sont les prises notées avant l'arrivée des médicaments du bébé (`medicationWho` dans `web/src/lib/medications.js`, et la donnée de test `FIXTURE_DOSE`).
- **Les températures** : `who` vaut « baby » ou « mom » ; sans `who`, c'est le bébé (`HistoryPage.jsx`).
- **Le fuseau horaire est fixé dans le code** (`Europe/London`, `freezerDates.js`), et la nuit aussi (19 h → 7 h, `sleep.js`).
- **Les instants** sont des chaînes ISO en UTC (`2026-09-20T08:00:00.000Z`) pour les saisies, et `AAAA-MM-JJ HH:MM:SS` en UTC pour les `created_at` écrits par SQLite.

## Correspondance table par table

### Niveau central

| 0.20 | v1.0 | Transformation |
|---|---|---|
| un fichier de foyer | une ligne `households` | `timezone` = `Europe/London` (celui de la 0.20), sauf si Thomas en donne un autre pour cette famille. `night_start` = 19:00, `night_end` = 07:00 (la nuit de la 0.20). Les parents changent les deux dans leurs réglages. |
| `users.username` | rien | **Disparaît.** La v1.0 se connecte par e-mail. |
| — | `accounts.email` | L'adresse donnée par la famille pour ce parent (voir « Comment chaque parent obtient son e-mail »). `email_verified_at` vide. |
| `users.password_hash` | `accounts.password_hash` | Copié tel quel (`$2a$`/`$2b$`). Converti en Argon2id à la connexion suivante (B-003). Un ancien mot de passe de moins de 12 caractères reste accepté pour se connecter : la règle des 12 caractères ne vaut que pour un nouveau mot de passe. |
| `users.display_name` | `accounts.display_name` | Copié. |
| `users.language` | `accounts.language` | Copié ; vide → `en`, comme la 0.20 (`getUserLanguage`). |
| `users.theme` | `accounts.theme` | Copié ; vide = automatique dans les deux. |
| — | `accounts.units` | `metric` : la 0.20 ne connaît que le métrique. |
| — | `accounts.health_consent_at` | **Vide** : le consentement est demandé à la première connexion (question 2). |
| `users.created_at` | `accounts.created_at` | Copié, lu comme UTC. |
| chaque parent | `memberships` (`role` = `parent`) | Tous les comptes de la 0.20 sont des parents. Chaque adhésion pointe vers la fiche adulte du parent (`person_id`). |
| `sessions` | rien | Non repris : chacun se reconnecte une fois. |
| — | `admins` | Rempli à la main sur le serveur pour le compte de Thomas, après l'import de son foyer, comme prévu en B-003. |

### Personnes et fonctions

| 0.20 | v1.0 | Transformation |
|---|---|---|
| `child` | `persons` (`kind` = `child`) | `name` → `display_name`, `date_of_birth` → `birth_date`, `sex` copié (`female` ou `male`), `growth_reference` vide, première couleur de la palette. Pas de ligne `child` mais des saisies : l'import s'arrête et le signale. |
| chaque parent | `persons` (`kind` = `adult`) | Une fiche par parent, avec son prénom et les fonctions d'un parent créé par inscription en v1.0 (même code, B-106). |
| `settings.mom_user_id` (« Maman ») | la fiche adulte de ce parent | Elle reçoit les saisies de l'onglet « Maman » (voir « Saisies ») et les fonctions `contractions` et `medication_temperature`. **Si le foyer a des données « Maman » mais pas de `mom_user_id`**, l'import s'arrête : Thomas indique quel parent les reprend (option de l'outil), après avoir demandé à la famille. |
| `settings.hide_contractions` = 1 | `contractions` désactivée sur cette fiche | Les contractions restent, cachées, comme dans la 0.20. C'est aussi ce que fait la v1.0 au jour J. |
| — | fonctions de l'enfant | Les essentiels de la v1.0 (tétée et biberon, couches, sommeil, médicaments et température), plus chaque fonction qui a au moins une donnée dans la 0.20 : `outings` (une sortie), `growth` (une mesure), `pumping_freezer` (une poche). `tummy_time` et `night_and_naps` restent comme à la création d'un enfant en v1.0 : la 0.20 n'a pas de tummy time. |

### Saisies

Toutes les saisies vont dans `events`. `created_by` → `entered_by` (le compte du parent, ou vide si ce parent n'est pas repris). `created_at` et `updated_at` sont copiés. Chaque saisie reçoit un nouvel UUID v4. Chaque `details` est vérifié par les classes de `backend/domain`, comme une saisie faite dans l'app ; les seules tolérances sont celles écrites ci-dessous.

| Type 0.20 | Personne en v1.0 | `details` 0.20 → v1.0 |
|---|---|---|
| `breastfeeding` | enfant | `side` + `firstSide` → `firstSide` et `sides` (temps à gauche et à droite) : `left` ou `right` → tout le temps actif (durée moins les pauses) sur ce côté. **`both` : la 0.20 ne sait pas combien de temps de chaque côté** → `sides` vide, `firstSide` gardé (question 3). `pauses` (`from`, `to`) → `pauses`, même contenu. `tags` → `quality`, avec la table de correspondance que B-107 fixera ; `afterFeed` → `afterFeed`. |
| `bottle` | enfant | `volumeMl`, `contents` (`breast_milk`, `formula`) : copiés. |
| `diaper` | enfant | `wet`, `dirty`, `consistency` : copiés. |
| `sleep` | enfant | rien. |
| `outing` | enfant | `location` (texte libre) → `location`. `notes` : non repris (question 4). |
| `temperature` | `who` = `mom` → fiche de Maman ; sinon → enfant | `valueC` (37,8) → `tenthsC` (378), arrondi au dixième. `notes` : non repris (question 4). |
| `medication` | `who` = `baby` → enfant ; **sinon (`mom` ou absent) → fiche de Maman** | `doseAmount`, `doseUnit` copiés. `name` et `intervalHours` servent à trouver la fiche `medications` (ci-dessous) → `medication_id`. |
| `contraction` | fiche de Maman | `intensity` copiée. |

**Minuteurs en cours** (`ended_at` vide) : repris en cours, le parent les arrête dans la v1.0. Si une personne en a plus que la v1.0 n'en permet (deux au plus, une seule tétée), c'est un minuteur oublié : l'import s'arrête et donne le type et la date, et la famille l'arrête dans la 0.20 avant de relancer.

**Instants** : lus comme UTC. Une valeur qui n'est ni un ISO avec `Z` ni le format de SQLite arrête l'import (on ne devine pas).

### Médicaments

La 0.20 n'a pas de fiches ; la v1.0 en a. L'import en crée **une par personne et par nom distinct** :

| `medications` v1.0 | Valeur |
|---|---|
| `person_id` | l'enfant ou la fiche de Maman, selon la règle de `who` ci-dessus |
| `name` | le nom stocké dans la 0.20 (« Paracetamol », ou le texte tapé pour « Autre ») |
| `preset_key` | `paracetamol` ou `ibuprofen` si la v1.0 a ce préréglage ; sinon vide (« Autre »). Diclofenac, Dihydrocodeine et Co-codamol n'ont pas de préréglage v1.0. |
| `dose_amount`, `dose_unit` | ceux de la prise la plus récente de ce nom |
| `interval_minutes` | `intervalHours` × 60 de la prise la plus récente ; vide si absent ou 0 (« à la demande ») |
| `max_doses_per_24h` | vide (la 0.20 n'a pas de maximum) |
| `daily` | faux |
| `archived_at` | rempli (à l'heure de l'import) si la dernière prise date de plus de 30 jours : la fiche est retirée, son historique reste. Sinon, fiche active. |

Les prises gardent leur propre dose et leur unité dans `details`, comme en v1.0. La prochaine dose est recalculée par le serveur à partir de la fiche.

### Croissance

| 0.20 | v1.0 |
|---|---|
| `measured_at` (`AAAA-MM-JJ`) | `measured_on` |
| `weight_kg` | `weight_g` = kg × 1 000, arrondi |
| `height_cm` | `length_mm` = cm × 10, arrondi |
| `head_circumference_cm` | `head_circumference_mm` = cm × 10, arrondi |
| `notes` | `notes` (la v1.0 a ce champ) |
| `created_by` | `entered_by` |

### Congélateur

| 0.20 | v1.0 |
|---|---|
| un fichier par foyer | `household_id` du foyer importé : rien à regrouper |
| `reference`, `quantity_ml`, `frozen_on`, `expires_on`, `notes` | copiés |
| `status` `frozen`, `used`, `expired` | copié. `expired` reste `expired` : la 0.20 ne distingue pas « périmée » de « jetée » (B-003). |
| `used_at` | `status_at` pour une poche utilisée ; vide pour les autres (la 0.20 ne note pas quand une poche a été jetée) |
| `created_by` (peut être vide) | `entered_by` |

Une poche encore `frozen` dont la date est passée reste `frozen` : la v1.0 calcule « périmée » à la lecture.

### Réglages

| 0.20 | v1.0 |
|---|---|
| `hide_contractions` | fonction `contractions` de la fiche de Maman (voir plus haut) |
| `hide_baby_medication` | **non repris.** Dans la 0.20, il replie seulement la section « état des médicaments » du Journal (`HistoryPage.jsx`) ; ce n'est pas une fonction désactivée. |
| `feed_prompt` (« Comment s'est passée la tétée ? ») | **non repris** : la v1.0 propose toujours la qualité à l'arrêt, et la feuille se ferme seule (`design/decisions.md`). |
| langue, thème | sur le compte (voir « Niveau central ») |
| — | `display_preferences` : rien d'importé, valeurs par défaut de la v1.0 |

### Non repris

| 0.20 | Pourquoi | Où il reste |
|---|---|---|
| `milestone_completions` (premières fois) | pas dessinées, pas en v1.0 | dans l'archive de bascule (voir plus bas), pour la carte P-03 |
| `notes` des températures et des sorties | pas de champ en v1.0 (question 4) | dans l'archive de bascule |
| `notification_prefs`, `medication_reminders`, `freezer_alert_runs` | la v1.0 n'a pas de tâche planifiée | nulle part : ce sont des réglages et des traces d'envoi |
| `sessions` | jetons de la 0.20 | nulle part |
| `notification_prefs.email` | adresse de rappel, jamais vérifiée, pas forcément celle que le parent veut pour se connecter | non utilisée : on demande l'adresse à la famille |

## Comment chaque parent obtient son e-mail

**Proposé : Thomas reçoit les adresses, l'import crée des comptes non confirmés, le parent confirme lui-même.** Tout passe par des écrans et des appels qui existent déjà dans `api.md`.

1. **Avant la bascule**, la famille envoie à Thomas, par message, une adresse par parent (« Alice : … ; Bob : … »). Thomas les copie (copier-coller, pas de saisie à la main) dans un petit fichier de correspondance sur le VPS : identifiant 0.20 → adresse. Ce fichier n'entre jamais dans le dépôt et est effacé après l'import.
2. **L'import** crée chaque compte avec cette adresse, `email_verified_at` vide, et le hachage bcrypt de la 0.20. Il n'envoie aucun e-mail.
3. **Le parent** ouvre `serelina.candelaresi.fr`, se connecte avec **son e-mail et son mot de passe de la 0.20**. Comme le mot de passe est juste, l'API répond `EMAIL_NOT_VERIFIED` (`api.md`) et l'app montre l'écran « Confirmez votre adresse » (H7.2 bis), qui envoie le lien.
4. **Le lien** confirme l'adresse et ouvre la session (`POST /auth/verify-email`). L'app demande le consentement santé (question 2), puis le parent arrive sur Aujourd'hui, avec tout son historique.
5. **Mot de passe oublié** ? `POST /auth/password-reset` marche aussi : il confirme l'adresse en même temps (`api.md`).

**Pourquoi c'est sûr** :
- Personne n'entre sans **deux preuves** : le mot de passe de la 0.20 (ou l'accès à la boîte mail pour un mot de passe oublié), puis le lien reçu à l'adresse.
- L'import n'envoie rien : une adresse mal recopiée ne reçoit rien tant que personne ne se connecte avec elle. Le parent qui ne reçoit pas de lien le dit à Thomas, qui corrige.
- Le fichier de correspondance contient des adresses : il reste sur le VPS, hors des logs, et est effacé après l'import.

**Une règle à ajouter à l'inscription (B-103)** : `POST /auth/signup` sur une adresse qui a un compte non confirmé remplace le prénom et le mot de passe (`api.md`). Pour un compte importé, qui a déjà un foyer, il **ne doit pas créer de nouveau foyer** : le compte garde son adhésion. Un parent qui s'inscrit au lieu de se connecter retrouve donc son foyer après avoir confirmé son adresse.

**Écarté** : une connexion par identifiant 0.20 dans la v1.0, suivie d'un écran « ajoutez votre e-mail ». Le parent tape lui-même son adresse, mais il faut deux écrans non dessinés et garder une connexion par identifiant dans l'API v1.0 tant que des familles n'ont pas migré. Plus de code, plus de surface d'attaque, pour quelques familles.

**Un parent qui ne veut pas de compte v1.0** (ou n'a plus d'adresse) : il n'est pas repris. Ses saisies restent, avec `entered_by` vide (« ancien membre »). Il faut au moins un parent par foyer.

## L'outil d'import

### Où il vit et comment il tourne

- Un petit module Kotlin, `serelina/backend/import-0-20/`, qui dépend de `backend/domain` et `backend/persistence`. Il lit SQLite avec le pilote JDBC `sqlite-jdbc`. Il est livré dans l'image du backend, avec son propre point d'entrée.
- Il tourne en **Job k3s ponctuel**, lancé par Thomas sur le VPS. Le Job reçoit :
  - une **copie** du fichier SQLite du foyer, en lecture seule ;
  - le fichier de correspondance des adresses, sous forme de secret Kubernetes créé pour l'occasion puis supprimé ;
  - les options : fuseau, parent « Maman » si besoin, parents non repris, mode essai.
- Il écrit avec le **compte applicatif** de PostgreSQL, soumis aux règles par ligne : il déclare le nouveau foyer dans sa transaction, comme le backend (B-003). Pas besoin du compte propriétaire ni de `BYPASSRLS`.
- **La copie** se fait avec la sauvegarde en ligne de SQLite (`.backup`, ce que fait déjà `backups.js`), qui lit le fichier sans gêner la 0.20. L'outil n'ouvre jamais le fichier de la 0.20 lui-même.
- Quand toutes les familles ont migré, on supprime le module.

### Ce qu'il fait

1. Vérifie que le fichier est à la dernière version de la 0.20 (`PRAGMA user_version = 8`). Sinon, il s'arrête. Toute la prod est à 8 : la 0.20 migre chaque foyer au démarrage.
2. Vérifie les cas qui l'arrêtent : un parent sans adresse qui n'est pas marqué « non repris », une adresse déjà utilisée par un compte v1.0, des données « Maman » sans parent désigné, une saisie invalide pour la v1.0, des minuteurs oubliés, un instant illisible. Il donne la liste avec, pour chaque cas, le type, l'identifiant 0.20 et la raison. Jamais de contenu.
3. Ouvre **une transaction** PostgreSQL, écrit tout dans l'ordre des tableaux ci-dessus, et vérifie les comptages (saisies par type, poches, mesures, fiches de médicament) entre la 0.20 et ce qu'il vient d'écrire.
4. **En mode essai**, il annule la transaction. Sinon, il la valide.
5. Affiche un compte rendu : l'UUID du nouveau foyer et des comptages. Aucun prénom, aucune adresse, aucun identifiant 0.20, aucun nom de médicament, aucun `slug`.

### Rejouable sans risque

- **Un échec ne laisse rien** : la transaction est annulée, on corrige et on relance.
- **Une relance après un succès s'arrête d'elle-même** : les adresses ont déjà un compte (étape 2).
- **Pour refaire un import** (une erreur trouvée après coup), Thomas supprime les comptes importés depuis l'administration (`POST /admin/accounts/{id}/delete`) : avec le dernier parent, le foyer entier part (B-003). Puis il relance. Aucune table en plus pour suivre les imports.

### Logs

Comme le reste de la v1.0 (`logs.md`) : des lignes JSON `import.legacy.*` avec l'UUID du foyer, les comptages, la durée et le résultat. Ni prénom, ni adresse, ni identifiant 0.20, ni nom de dossier, ni contenu de saisie, ni message d'exception brut.

### Tests (dépôt public : rien de réel)

- **Le schéma 0.20 figé** : `server/schema.sql` à la version 8 est copié dans les ressources de test du module, et n'est plus jamais modifié (comme `fixtures/schema-v*.sql` dans la 0.20).
- **Des données fictives** sur le modèle de `server/src/fixtures/productionData.js` : Alice et Bob, des adresses en `@exemple.test`, des hachages bcrypt de mots de passe de test, et tous les cas de ce document :
  - une prise sans `who` (à Maman) et une prise `baby` ;
  - une température sans `who` (à l'enfant) ;
  - une tétée `both` avec des pauses ;
  - un minuteur en cours ;
  - un médicament « Autre » ;
  - une poche de chaque statut ;
  - des premières fois (qui ne doivent pas arriver en v1.0) ;
  - un foyer sans `mom_user_id` avec des données « Maman » (l'import doit s'arrêter).
- **Ce que la CI vérifie**, sur un vrai PostgreSQL :
  - chaque ligne des tableaux de correspondance ;
  - la connexion avec le mot de passe de test, puis la conversion du hachage ;
  - la règle par ligne : le foyer importé est invisible depuis un autre foyer ;
  - un échec au milieu ne laisse aucune ligne ;
  - une relance s'arrête ;
  - le mode essai n'écrit rien ;
  - aucune donnée fictive reconnaissable dans les logs du Job.
- **La répétition à blanc** (B-117) se fait sur le VPS, avec des copies des vrais fichiers, en mode essai. Seuls les comptages sont regardés, et les copies sont effacées ensuite. Rien ne quitte le VPS.

## Calendrier de bascule

| Quand | Quoi |
|---|---|
| Avant la sortie | B-117 : outil écrit et testé sur données fictives ; répétition à blanc sur tous les foyers, en mode essai, sur le VPS. |
| Semaine 1 | **Foyer pilote : celui de Thomas.** Import, deux semaines d'usage réel. La 0.20 reste là en cas de souci. |
| Semaine 3 | **Annonce** dans la 0.20 (la bannière, réglée dans les options sans changer de code) et un message direct à chaque famille. Chaque famille choisit son soir et envoie ses adresses. |
| Jour J d'une famille | Voir ci-dessous. |
| J + 7 | Thomas vérifie que rien n'a été noté dans la 0.20 après la bascule (mode vérification de l'outil, sur une nouvelle copie : nombre de saisies plus récentes que l'heure de bascule, par type). Si oui, il prévient la famille, qui les note dans la v1.0. |
| Toutes les familles migrées, ou date de fin atteinte (question 5) | La 0.20 est arrêtée après une dernière sauvegarde ; `baby.candelaresi.fr` redirige vers `serelina.candelaresi.fr`. |

**Le jour J d'une famille** (une heure convenue, le soir, une vingtaine de minutes) :

1. La famille arrête de noter dans la 0.20 et arrête ses minuteurs.
2. Thomas fait la copie du fichier, lance l'import en mode essai, lit le compte rendu.
3. Il lance l'import pour de bon, puis sauvegarde la copie dans l'archive de bascule.
4. Il efface la copie de travail et le secret des adresses.
5. Il écrit à la famille : « C'est prêt. »
6. Chaque parent se connecte à la v1.0 et confirme son adresse.

**L'archive de bascule** : la copie du fichier SQLite du foyer, prise au moment de l'import, rangée dans les sauvegardes chiffrées (restic) avec une étiquette par famille. Elle garde les premières fois et les notes pour P-03. Elle suit la durée de conservation que la 0.20 annonce déjà pour ses sauvegardes, environ 13 mois (`backups.js`). Si la famille supprime son compte v1.0, Thomas supprime aussi son archive (`restic forget` de son étiquette).

## Retour arrière

- **Pour une famille, tant que la 0.20 tourne** : elle revient sur `baby.candelaresi.fr`. Ses identifiants et ses données 0.20 n'ont pas bougé, puisque l'import ne fait que lire une copie. Thomas supprime ses comptes v1.0 depuis l'administration (le foyer part avec le dernier parent). Ce qui a été noté dans la v1.0 entre-temps ne revient pas dans la 0.20 : la famille peut l'exporter avant (CSV ou JSON, `GET /export`) et le noter à nouveau.
- **Pour toutes les familles** (la v1.0 a un gros problème) : la même chose, famille par famille. C'est l'intérêt de garder la 0.20 jusqu'au bout.
- **Après l'arrêt de la 0.20** : plus de retour possible vers elle. La v1.0 se protège seule : sauvegarde de la nuit et sauvegarde avant chaque migration (B-003).
- **Un import faux, trouvé après coup** : supprimer les comptes importés, corriger, réimporter depuis une nouvelle copie. Les saisies faites entre-temps dans la v1.0 seraient perdues : la famille les exporte d'abord.

## Communication aux familles

### Ce qu'elles voient

- **Une nouvelle adresse** : `serelina.candelaresi.fr`, et une app au nouveau nom, Serelina, avec un nouveau look.
- **On se connecte avec son e-mail**, plus avec un identifiant. Le mot de passe reste le même.
- **À la première connexion** : confirmer son adresse en cliquant sur le lien reçu, puis accepter l'utilisation des données de santé.
- **Tout est là** : l'historique, l'enfant, la croissance, les médicaments (qui deviennent des fiches), le congélateur.
- **L'onglet « Maman »** devient la fiche du parent : on la choisit avec « Changer de personne ».
- **Ce qui disparaît** : les rappels de médicaments par e-mail et les alertes de poches qui périment (la v1.0 n'envoie pas de rappels). Les premières fois ne sont pas encore dans Serelina : elles sont gardées de côté et reviendront. Les notes des températures et des sorties ne sont pas reprises (selon la question 4).
- **Après la bascule, on ne note plus rien dans l'ancienne app** : ce qui y serait noté n'arriverait pas dans Serelina.

### Bannière de la 0.20 (300 caractères au plus, `announcement_fr` et `announcement_en`)

> Baby Tracker devient Serelina ! Vos données vous suivent. Thomas va vous contacter pour choisir le jour du passage. D'ici là, rien ne change.

> Baby Tracker is becoming Serelina! Your data comes with you. Thomas will get in touch to pick your switch-over day. Until then, nothing changes.

### Message à chaque famille (à adapter, en français ou en anglais)

> Bonjour,
>
> Baby Tracker devient **Serelina** : une nouvelle app, plus simple, avec vos données de toujours.
>
> Ce qu'il me faut : **une adresse e-mail par parent**. Elle servira à vous connecter, à la place de votre identifiant. Votre mot de passe reste le même.
>
> Choisissez un soir. Ce soir-là, à l'heure convenue, arrêtez de noter dans Baby Tracker. Je transfère vos données (une vingtaine de minutes) et je vous écris.
>
> Ensuite, allez sur serelina.candelaresi.fr, connectez-vous avec votre e-mail et votre mot de passe habituel, et cliquez sur le lien que vous recevrez.
>
> Tout votre historique sera là. Les rappels par e-mail s'arrêtent, et les premières fois reviendront plus tard (elles sont gardées).
>
> En cas de souci, Baby Tracker reste disponible jusqu'au [date].
>
> Thomas

## Risques

| Risque | Parade |
|---|---|
| Une adresse mal recopiée | Copier-coller depuis le message de la famille ; l'import n'envoie rien ; il faut le mot de passe 0.20 pour déclencher le lien ; le parent qui ne reçoit rien prévient Thomas. |
| Données « Maman » mal rattachées | Les règles de `who` sont celles du code de la 0.20, testées ; l'import s'arrête si « Maman » n'est pas désigné. |
| Une saisie 0.20 refusée par les règles de la v1.0 | Mode essai et répétition à blanc ; liste précise des cas ; correction dans la 0.20 par la famille, ou tolérance écrite dans ce document. |
| Des saisies notées dans la 0.20 après la bascule | Le message le dit ; vérification à J + 7. |
| Une copie de la prod qui fuit | Copies seulement sur le VPS, effacées après l'import ; archive chiffrée ; tests sur données fictives ; rien dans le dépôt ni dans les logs. |
| La 0.20 gênée par l'import | L'import lit une copie faite par la sauvegarde en ligne de SQLite ; il ne touche ni au conteneur, ni au fichier, ni aux options de la 0.20 (sauf la bannière, prévue pour ça). |
| Une famille qui ne migre jamais | Une date de fin annoncée (question 5). |
| Quelqu'un s'inscrit avec l'adresse d'un parent avant sa confirmation | Il remplace le mot de passe mais ne peut pas confirmer sans la boîte mail ; le parent passe par « mot de passe oublié ». Le compte garde son foyer (règle ajoutée à B-103). |

## Questions pour Thomas

1. **Les adresses e-mail : envoyées par la famille à Thomas, comptes créés non confirmés, confirmation par le parent à sa première connexion ?** L'autre voie est une connexion par identifiant 0.20 dans la v1.0, avec un écran « ajoutez votre e-mail ». **Je recommande la première** : aucun écran à dessiner, aucune connexion par identifiant à garder dans l'API.
2. **Le consentement santé des comptes repris** : la 0.20 ne l'a jamais demandé. **Je recommande** de le demander à la première connexion, avec les mêmes cases que l'inscription (un petit écran, à ajouter par B-011). Tant qu'il n'est pas donné, l'API ne sert pas les données du foyer.
3. **Les tétées « les deux côtés »** : la 0.20 ne sait pas combien de temps de chaque côté. **Je recommande** de laisser la répartition vide (`sides` absent, `firstSide` gardé) plutôt que d'inventer un 50/50 ; le graphique des côtés les compte comme « les deux ». B-107 accepte ce cas pour les saisies reprises.
4. **Les notes des températures et des sorties** (texte libre de la 0.20, sans champ en v1.0) : **je recommande** de ne pas les reprendre (elles restent dans l'archive de bascule) plutôt que d'ajouter un champ « note » aux saisies. On le dit aux familles.
5. **Une date de fin de la 0.20**, pour ne pas la garder indéfiniment si une famille ne migre pas. **Je recommande** de l'annoncer dès le message aux familles : trois mois après la sortie de la v1.0, et au moins quatre semaines après la dernière famille migrée.

## Conséquences

- **B-117** : écrit l'outil décrit ici (`serelina/backend/import-0-20/`), ses tests sur données fictives, la répétition à blanc et la procédure du jour J dans `docs/v1/operations.md` (hors détails de notre instance).
- **B-003** (`base-de-donnees.md`, section « Depuis la 0.20 ») : à corriger selon ce document (voir le compte rendu de la carte) : la règle de `who` pour les médicaments, `hide_baby_medication`, une fiche adulte par parent, `health_consent_at` vide = « pas de consentement en cours » et non « retiré ».
- **B-103** : une inscription sur un compte importé non confirmé garde son foyer ; un ancien mot de passe de moins de 12 caractères reste accepté à la connexion ; hachages `$2a$` et `$2b$` acceptés et convertis ; consentement demandé à la première connexion (si la question 2 est acceptée).
- **B-106** : une fonction qui crée la fiche adulte d'un parent, réutilisée par l'import.
- **B-107** : la table `tags` → `quality` ; `sides` vide accepté pour une tétée reprise (question 3).
- **B-108** : les fiches créées par l'import peuvent n'avoir ni intervalle ni maximum, et des noms sans préréglage.
- **B-011** : l'écran de consentement à la première connexion (question 2), et rien d'autre : le parcours réutilise la connexion, H7.2 bis et le mot de passe oublié.
- **B-116** : la règle réseau de PostgreSQL laisse passer le Job d'import, en plus du backend, du Job de migration et du CronJob de sauvegarde ; l'archive de bascule a une étiquette dans le dépôt restic de la v1.0.
- **B-114** : rien de nouveau. La suppression d'un compte par l'admin sert au retour arrière et à la reprise d'un import.
- **P-03** : les premières fois se reprendront depuis l'archive de bascule, tant qu'elle existe (environ 13 mois).
- **La 0.20** : aucun changement de code. Seule la bannière (`announcement_fr`, `announcement_en`) est réglée dans ses options.
