# Migration des données 0.20 → v1.0

- **Statut** : proposé, en relecture (revu une première fois le 2026-12-09)
- **Date** : 2026-12-09
- **Carte** : B-007 (l'outil et la bascule réelle : B-117)
- **S'appuie sur** : `docs/v1/base-de-donnees.md` (schéma v1, section « Depuis la 0.20 »), `docs/v1/api.md` (comptes, connexion, saisies), `docs/v1/architecture.md` (coexistence sur le VPS, dépôt public), `docs/v1/logs.md` (rien de personnel dans les logs), et le code de la 0.20 : `server/schema.sql`, `server/src/migrations.js` (version 8), `server/src/households.js`, `web/src/lib/medications.js`, `web/src/lib/sleep.js`, `server/src/fixtures/productionData.js`

## En bref

- **Une famille à la fois, quand elle est prête.** La 0.20 continue de tourner sans changement de code ; chaque famille choisit son soir de bascule, après une annonce.
- **Une commande d'import**, lancée à la main par Thomas sur le VPS, lit une copie du fichier SQLite du foyer et écrit dans PostgreSQL **en une seule transaction** : tout passe ou rien n'est écrit. Un mode « essai » fait tout, puis annule, et affiche les comptages.
- **Les e-mails** : la famille envoie à Thomas l'adresse de chaque parent et son accord écrit. Thomas écrit à chaque adresse (« cette adresse sera le compte de … ; répondez OK ») et n'importe qu'après les réponses. L'import crée les comptes **non confirmés** et garde les mots de passe de la 0.20. Le parent se connecte avec son e-mail et son mot de passe habituel, puis confirme son adresse par le lien reçu.
- **L'onglet « Maman »** devient la fiche adulte du parent concerné, avec ses fonctions (contractions, médicaments et température). Chaque parent repris a sa fiche adulte, comme à l'inscription en v1.0.
- **Le congélateur** est déjà rangé par foyer dans la 0.20 (un fichier par foyer, un enfant par foyer) : il passe tel quel.
- **Juste après l'import, le foyer est verrouillé dans la 0.20** (proposé, question 3) : plus personne ne peut y noter, pour éviter par exemple une double dose de médicament notée dans l'ancienne app. Le verrou se retire en une commande.
- **Non repris** : les sessions, les rappels par e-mail, les premières fois (gardées de côté, carte P-03), les notes des températures et des sorties, et deux réglages d'affichage.
- **Retour arrière** : tant que la 0.20 tourne, une famille peut y revenir ; on retire le verrou et ses données 0.20 sont là.

## Les cartes citées

Chaque code renvoie à une carte du backlog (`backlog.md`). B = backend et cadrage, C = apps, P = après la v1.0.

| Carte | En clair |
|---|---|
| B-003 | base de données et migrations |
| B-007 | plan de migration de la 0.20 |
| B-011 | adapter le design |
| B-103 | comptes et connexion par e-mail |
| B-106 | enfants et fonctions |
| B-107 | saisies et minuteurs |
| B-108 | médicaments |
| B-114 | administration |
| B-116 | déploiement de la v1 sur le VPS |
| B-117 | import réel des données de la 0.20 |
| P-03 | premières fois |

## Ce que la 0.20 stocke vraiment

Lu dans le code (`server/schema.sql`, version 8 de `migrations.js`) :

- **Un fichier SQLite par foyer** (`households/<slug>/data.db`, dans le dossier `data/` monté par Docker Compose). Rien n'est partagé entre foyers. Le nom du dossier (`slug`) est choisi par Thomas et peut contenir un nom de famille : il n'est jamais repris ni journalisé.
- **Un seul enfant par foyer** (`child`, une ligne, `id = 1`), avec prénom, date de naissance et sexe (`male` ou `female`).
- **Des parents** (`users`) : identifiant de connexion (`username`), prénom (`display_name`), hachage bcrypt (`bcryptjs`, coût 10), langue, thème. Pas d'e-mail de connexion. Un même identifiant ne peut pas exister dans deux foyers.
- **Des sessions de 90 jours** (`sessions`) : une app installée sur un téléphone reste connectée longtemps.
- **L'onglet « Maman » est commun au foyer.** Tous les parents le voient. `settings.mom_user_id` dit seulement quel parent est « Maman », pour les rappels par e-mail ; il vient de la configuration de l'add-on et peut être vide.
- **Les saisies** (`events`) : un type, un début, une fin, des détails en JSON écrits par le navigateur, `created_by`. Les détails dépendent du type (tableau plus bas).
- **Les médicaments n'ont pas de fiche** : chaque prise porte le nom, la dose, l'unité et l'intervalle. Dose et unité peuvent être vides (préréglage Co-codamol, médicament « Autre » sans dose). Le champ `who` dit si la prise est pour « baby » ou « mom ». **Une prise sans `who` est à Maman** : ce sont les prises notées avant l'arrivée des médicaments du bébé (`medicationWho` dans `web/src/lib/medications.js`, et la donnée de test `FIXTURE_DOSE`).
- **Les températures** : `who` vaut « baby » ou « mom » ; sans `who`, c'est le bébé (`HistoryPage.jsx`).
- **Le fuseau horaire** : le serveur n'en a qu'un, `Europe/London`, et seulement pour les dates du congélateur (`freezerDates.js`). L'app web, elle, affiche les heures dans le fuseau du téléphone.
- **La nuit n'est pas stockée** : l'app la mesure à partir des sommeils des 14 derniers jours (`deriveNightWindow` dans `sleep.js`), avec 19 h comme valeur de départ.
- **Les instants** sont des chaînes ISO en UTC (`2026-09-20T08:00:00.000Z`) pour les saisies, et `AAAA-MM-JJ HH:MM:SS` en UTC pour les `created_at` écrits par SQLite.

## Correspondance table par table

### Niveau central

| 0.20 | v1.0 | Transformation |
|---|---|---|
| un fichier de foyer | une ligne `households` | `timezone` = `Europe/London` par défaut, ou celui que Thomas donne pour cette famille. `night_start` = 19:00, `night_end` = 07:00 : la valeur par défaut, puisque la 0.20 ne stocke pas de nuit. Les parents changent les deux dans les réglages du foyer. |
| `users.username` | rien | **Disparaît.** La v1.0 se connecte par e-mail. |
| — | `accounts.email` | L'adresse donnée par la famille et confirmée par une réponse (voir « Comment chaque parent obtient son e-mail »). `email_verified_at` vide. |
| `users.password_hash` | `accounts.password_hash` | Copié tel quel (`$2a$`/`$2b$`), lu dans la copie faite **avant** le verrou. Converti en Argon2id à la connexion suivante (B-003, base de données et migrations). Un ancien mot de passe de moins de 12 caractères reste accepté pour se connecter : la règle des 12 caractères ne vaut que pour un nouveau mot de passe. |
| `users.display_name` | `accounts.display_name` | Copié. |
| `users.language` | `accounts.language` | Copié ; vide → `en`, comme la 0.20 (`getUserLanguage`). |
| `users.theme` | `accounts.theme` | Copié ; vide = automatique dans les deux. |
| — | `accounts.units` | `metric` : la 0.20 ne connaît que le métrique. |
| — | `accounts.health_consent_at` | **Vide** : le consentement est demandé à la première connexion (question 2). Vide doit vouloir dire « pas de consentement en cours, accès bloqué », pas « retiré » (corrigé dans `base-de-donnees.md`, même PR). |
| `users.created_at` | `accounts.created_at` | Copié, lu comme UTC. |
| chaque parent repris | `memberships` (`role` = `parent`) | Tous les comptes de la 0.20 sont des parents. Chaque adhésion pointe vers la fiche adulte du parent (`person_id`). |
| `sessions` | rien | Non repris : chacun se reconnecte une fois. |
| — | `admins` | Rempli à la main sur le serveur pour le compte de Thomas, après l'import de son foyer, comme prévu en B-003. |

### Personnes et fonctions

| 0.20 | v1.0 | Transformation |
|---|---|---|
| `child` | `persons` (`kind` = `child`) | `name` → `display_name`, `date_of_birth` → `birth_date`, `sex` copié (`female` ou `male`), `growth_reference` vide, première couleur de la palette. Pas de ligne `child` mais des saisies : l'import s'arrête. |
| chaque parent repris | `persons` (`kind` = `adult`) | Une fiche par parent repris, avec son prénom et les fonctions d'un parent créé par inscription en v1.0 (même code, B-106 « enfants et fonctions »). **Pas de fiche adulte sans compte** en v1.0 : un parent non repris n'a pas de fiche. |
| `settings.mom_user_id` (« Maman ») | la fiche adulte de ce parent | Elle reçoit les saisies de l'onglet « Maman » (voir « Saisies ») et les fonctions `contractions` et `medication_temperature`. **L'import s'arrête** si le foyer a des données « Maman » et que `mom_user_id` est vide, **ou** que ce parent n'est pas repris (pas d'adresse). Thomas demande à la famille quel parent reprend ces données (option de la commande), ou que ce parent donne une adresse. |
| `settings.hide_contractions` = 1 | `contractions` désactivée sur cette fiche | Les contractions restent, cachées, comme dans la 0.20. C'est aussi ce que fait la v1.0 au jour J. |
| — | fonctions de l'enfant | Les essentiels de la v1.0 (tétée et biberon, couches, sommeil, médicaments et température), plus chaque fonction qui a au moins une donnée dans la 0.20 : `outings` (une sortie), `growth` (une mesure), `pumping_freezer` (une poche). `tummy_time` et `night_and_naps` restent comme à la création d'un enfant en v1.0. |

### Saisies

Toutes les saisies vont dans `events`. `created_by` → `entered_by` (le compte du parent, ou vide si ce parent n'est pas repris). `created_at` et `updated_at` sont copiés. Chaque saisie reçoit un nouvel UUID v4. Chaque `details` est vérifié par les classes de `backend/domain`, comme une saisie faite dans l'app ; les seules tolérances sont celles écrites ici.

| Type 0.20 | Personne en v1.0 | `details` 0.20 → v1.0 |
|---|---|---|
| `breastfeeding` | enfant | `side` + `firstSide` → `firstSide` et `sides` (temps à gauche et à droite) : `left` ou `right` → tout le temps actif (durée moins les pauses) sur ce côté. **`both` : la 0.20 ne sait pas combien de temps de chaque côté** → `sides` vide, `firstSide` gardé (question 4). `pauses` (`from`, `to`) → `pauses`, même contenu. `tags` → `quality`, avec la table de correspondance que B-107 (saisies et minuteurs) fixera ; `afterFeed` → `afterFeed`. |
| `bottle` | enfant | `volumeMl`, `contents` (`breast_milk`, `formula`) : copiés. |
| `diaper` | enfant | `wet`, `dirty`, `consistency` : copiés. |
| `sleep` | enfant | rien. |
| `outing` | enfant | `location` (texte libre) → `location`. `notes` : non repris (question 5). |
| `temperature` | `who` = `mom` → fiche de Maman ; sinon → enfant | `valueC` (37,8) → `tenthsC` (378), arrondi au dixième. `notes` : non repris (question 5). |
| `medication` | `who` = `baby` → enfant ; **sinon (`mom` ou absent) → fiche de Maman** | `doseAmount`, `doseUnit` copiés, **vides acceptés** (la 0.20 en a). `name` et `intervalHours` servent à trouver la fiche `medications` (ci-dessous) → `medication_id`. |
| `contraction` | fiche de Maman | `intensity` copiée. |

**Aucun minuteur en cours.** Une saisie sans fin (`ended_at` vide) arrête l'import : on ne peut calculer ni les côtés d'une tétée ni la fin d'une pause ouverte. La famille arrête ses minuteurs dans la 0.20 avant la bascule (c'est dans le message), puis Thomas relance.

**Instants** : lus comme UTC. Une valeur qui n'est ni un ISO avec `Z` ni le format de SQLite arrête l'import (on ne devine pas).

### Médicaments

La 0.20 n'a pas de fiches ; la v1.0 en a. L'import en crée **une par personne et par nom distinct** :

| `medications` v1.0 | Valeur |
|---|---|
| `person_id` | l'enfant ou la fiche de Maman, selon la règle de `who` ci-dessus |
| `name` | le nom stocké dans la 0.20 (« Paracetamol », ou le texte tapé pour « Autre ») |
| `preset_key` | **pour un adulte** : `paracetamol` ou `ibuprofen` si la v1.0 a ce préréglage, sinon vide. **Pour un enfant : toujours vide** (« Autre ») : les préréglages de la 0.20 sont des doses d'adulte, et un nom identique ne doit jamais faire hériter un enfant des valeurs d'un préréglage adulte. Diclofenac, Dihydrocodeine et Co-codamol n'ont pas de préréglage v1.0. |
| `dose_amount`, `dose_unit` | ceux de la prise la plus récente de ce nom ; **vides si la 0.20 n'en a pas** (B-108 « médicaments » accepte une fiche sans dose) |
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
| `milestone_completions` (premières fois) | pas dessinées, pas en v1.0 | dans l'archive de bascule (voir plus bas), pour la carte P-03 (premières fois) |
| `notes` des températures et des sorties | pas de champ en v1.0 (question 5) | dans l'archive de bascule |
| `notification_prefs`, `medication_reminders`, `freezer_alert_runs` | la v1.0 n'a pas de tâche planifiée | nulle part : ce sont des réglages et des traces d'envoi |
| `sessions` | jetons de la 0.20 | nulle part |
| `notification_prefs.email` | adresse de rappel, jamais vérifiée, pas forcément celle que le parent veut pour se connecter | non utilisée : on demande l'adresse à la famille |

## Comment chaque parent obtient son e-mail

**Proposé : la famille donne les adresses, chaque adresse confirme qu'elle est la bonne, l'import crée des comptes non confirmés, le parent confirme à sa première connexion.** Côté app, tout passe par des écrans et des appels qui existent déjà dans `api.md`, sauf l'écran de consentement si la question 2 est validée.

1. **La famille écrit à Thomas** : une adresse par parent (« Alice : … ; Bob : … »), et son accord pour le transfert de ses données vers Serelina. Cet accord écrit est la base de l'import. Le consentement de chaque parent est ensuite demandé dans l'app (question 2).
2. **Thomas écrit à chaque adresse**, depuis sa propre messagerie : « Cette adresse sera le compte Serelina de <prénom>, avec les données de votre foyer. Répondez OK. » **Il n'importe qu'après une réponse de chaque adresse.** C'est ce qui lie une adresse à un parent : une faute de frappe, ou deux adresses inversées, se voient ici, avant qu'un compte existe.
3. **Le jour J**, Thomas colle les correspondances (identifiant 0.20 → adresse) dans la commande d'import, sur son entrée standard. Elles ne sont écrites dans aucun fichier, ni dans le dépôt, ni dans les logs.
4. **L'import** crée chaque compte avec cette adresse, `email_verified_at` vide, et le hachage bcrypt de la 0.20. Il n'envoie aucun e-mail.
5. **Le parent** ouvre `serelina.candelaresi.fr`, se connecte avec **son e-mail et son mot de passe de la 0.20**. Le mot de passe est juste, donc l'API répond `EMAIL_NOT_VERIFIED` (`api.md`) et l'app montre l'écran « Confirmez votre adresse » (H7.2 bis), qui envoie le lien.
6. **Le lien** confirme l'adresse et ouvre la session (`POST /auth/verify-email`). L'app demande le consentement santé (question 2), puis le parent arrive sur Aujourd'hui, avec tout son historique.
7. **Mot de passe oublié** ? `POST /auth/password-reset` marche aussi, et confirme l'adresse en même temps.

**Ce qui protège, et ce qui ne protège pas** : le compte appartient à qui contrôle la boîte mail. « Mot de passe oublié » suffit à y entrer, sans le mot de passe de la 0.20. Le lien entre l'adresse et le parent ne repose donc que sur l'étape 2, la réponse de l'adresse elle-même. C'est pourquoi Thomas n'importe jamais sans elle.

**Deux règles à écrire dans l'API (B-103 « comptes et connexion par e-mail », `api.md`)** :
- **Un compte qui a une adhésion n'est jamais purgé.** `api.md` supprime un compte non confirmé quand son lien expire ; les comptes importés sont non confirmés et peuvent le rester des semaines. Sans cette règle, la purge supprimerait le compte, et avec le dernier parent tout le foyer (B-003, base de données et migrations). Seuls les comptes non confirmés **sans adhésion** sont purgés.
- **Une inscription sur un compte importé non confirmé garde son foyer.** `POST /auth/signup` sur une adresse non confirmée remplace le prénom et le mot de passe (`api.md`) ; elle ne doit pas créer de nouveau foyer. Un parent qui s'inscrit au lieu de se connecter retrouve son foyer après avoir confirmé son adresse. Cela peut remplacer le mot de passe de la 0.20 : accepté pour la v1.0, et le message aux familles le dit (« si votre mot de passe ne marche plus : mot de passe oublié »).

**Écarté** : une connexion par identifiant 0.20 dans la v1.0, suivie d'un écran « ajoutez votre e-mail ». Il faudrait deux écrans non dessinés et garder une connexion par identifiant dans l'API tant que des familles n'ont pas migré.

**Un parent qui ne veut pas de compte v1.0** (ou n'a plus d'adresse) : il n'est pas repris. Ses saisies restent, avec `entered_by` vide (« ancien membre »). Il faut au moins un parent par foyer, et le parent « Maman » doit être repris si le foyer a des données « Maman » (voir « Personnes et fonctions »).

## La commande d'import

### Où elle vit et comment elle tourne

- **Le code** : un petit module Kotlin, `serelina/backend/import-0-20/`, qui dépend de `backend/domain` et `backend/persistence`. Il lit SQLite avec le pilote JDBC `sqlite-jdbc`. Il est livré dans l'image du backend, avec son propre point d'entrée. On le supprime quand toutes les familles ont migré.
- **Le lancement** : une commande ponctuelle, sur le VPS, par Thomas :
  1. `kubectl port-forward` vers PostgreSQL, sur `127.0.0.1` du VPS : c'est l'accès que Thomas a déjà pour interroger la base (B-003, base de données et migrations). Aucune règle réseau en plus, aucun port ouvert.
  2. `docker run --rm -i --network host` de l'image du backend, avec le point d'entrée de l'import, la copie du fichier montée en lecture seule, et les correspondances d'adresses collées sur l'entrée standard (terminées par Ctrl-D). Docker est déjà sur le VPS pour la 0.20 ; ce conteneur jetable ne touche pas à ceux de la 0.20.
- **Le compte PostgreSQL** : le compte applicatif, soumis aux règles par ligne. La commande déclare le nouveau foyer dans sa transaction, comme le backend (B-003). Pas besoin du compte propriétaire ni de `BYPASSRLS`. Son mot de passe est lu dans le secret Kubernetes existant au moment de la commande, jamais écrit dans un fichier.

### La copie du fichier

- **Depuis le VPS, pas depuis l'app** : `sqlite3 <dossier de la 0.20>/data/households/<slug>/data.db ".backup /root/bascule/<n>.db"`. La commande `.backup` de SQLite fait une copie cohérente pendant que la 0.20 tourne (mode WAL). `backups.js` fait la même chose, mais depuis l'intérieur de l'app ; on ne peut pas s'en servir de l'extérieur. Installer `sqlite3` sur le VPS s'il manque (`apt install sqlite3`).
- **Où elle va** : un dossier `/root/bascule/`, créé en `700`, la copie en `600`, propriété de root. Le nom du fichier est un numéro (`1.db`, `2.db`), jamais le `slug`.
- **Après l'import** : la copie est mise dans l'archive de bascule (sauvegarde chiffrée, voir plus bas), puis effacée du dossier. Le dossier est vide à la fin de chaque soir.

### Ce qu'elle fait

1. Vérifie que le fichier est à la dernière version de la 0.20 (`PRAGMA user_version = 8`). Sinon, elle s'arrête. Toute la prod est à 8 : la 0.20 migre chaque foyer au démarrage.
2. Vérifie les cas qui l'arrêtent :
   - un parent sans adresse qui n'est pas marqué « non repris » ;
   - une adresse déjà utilisée par un compte v1.0 ;
   - des données « Maman » sans parent désigné, ou avec un parent non repris ;
   - une saisie sans fin (minuteur en cours) ;
   - une saisie invalide pour la v1.0, ou un instant illisible ;
   - un foyer sans enfant mais avec des saisies.

   Pour chaque cas, elle affiche **seulement le type, le numéro de ligne SQLite et la raison**. Jamais d'identifiant de connexion, de prénom ni de contenu.
3. Ouvre **une transaction** PostgreSQL, écrit tout dans l'ordre des tableaux ci-dessus, et vérifie les comptages (saisies par type, poches, mesures, fiches de médicament) entre la 0.20 et ce qu'elle vient d'écrire.
4. **En mode essai**, elle annule la transaction. Sinon, elle la valide.
5. Affiche un compte rendu : l'UUID du nouveau foyer et des comptages. Aucun prénom, aucune adresse, aucun identifiant 0.20, aucun nom de médicament, aucun `slug`.

### Rejouable sans risque

- **Un échec ne laisse rien** : la transaction est annulée, on corrige et on relance.
- **Une relance après un succès s'arrête d'elle-même** : les adresses ont déjà un compte (étape 2).
- **Pour refaire un import** (une erreur trouvée après coup), Thomas supprime les comptes importés depuis l'administration (`POST /admin/accounts/{id}/delete`, B-114, mergée avant le pilote) : avec le dernier parent, le foyer entier part (B-003). Puis il relance. Aucune table en plus pour suivre les imports.

### Logs

Comme le reste de la v1.0 (`logs.md`) : des lignes JSON `import.legacy.*` avec l'UUID du foyer, les comptages, la durée et le résultat ; pour un cas bloquant, le type, le numéro de ligne et la raison. Ni prénom, ni adresse, ni identifiant 0.20, ni nom de dossier, ni contenu de saisie, ni message d'exception brut.

### Tests (dépôt public : rien de réel)

- **Le schéma 0.20 figé** : `server/schema.sql` à la version 8 est copié dans les ressources de test du module, et n'est plus jamais modifié (comme `fixtures/schema-v*.sql` dans la 0.20).
- **Des données fictives** sur le modèle de `server/src/fixtures/productionData.js` : Alice et Bob, des adresses en `@example.test`, des hachages bcrypt de mots de passe de test, et tous les cas de ce document :
  - une prise sans `who` (à Maman), une prise `baby` nommée « Paracetamol » (fiche enfant sans préréglage), une prise sans dose ni unité ;
  - une température sans `who` (à l'enfant) ;
  - une tétée `both` avec des pauses ;
  - un médicament « Autre » ;
  - une poche de chaque statut ;
  - des premières fois (qui ne doivent pas arriver en v1.0) ;
  - les cas qui doivent arrêter l'import : un minuteur en cours, un foyer sans `mom_user_id` avec des données « Maman », un parent « Maman » non repris.
- **Ce que la CI vérifie**, sur un vrai PostgreSQL :
  - chaque ligne des tableaux de correspondance ;
  - la connexion avec le mot de passe de test, puis la conversion du hachage : il est converti dès que le mot de passe est juste, même si la réponse est `EMAIL_NOT_VERIFIED` (le plus simple), et ce cas est testé ;
  - **un lien expiré sur un compte importé ne supprime rien** (ni compte, ni foyer) ;
  - la règle par ligne : le foyer importé est invisible depuis un autre foyer ;
  - un échec au milieu ne laisse aucune ligne ;
  - une relance s'arrête ;
  - le mode essai n'écrit rien ;
  - aucune donnée fictive reconnaissable dans la sortie de la commande.
- **La répétition à blanc** (B-117, import réel des données de la 0.20) se fait sur le VPS, avec des copies des vrais fichiers, en mode essai. Seuls les comptages sont regardés, et les copies sont effacées ensuite. Rien ne quitte le VPS.

## Le verrou de la 0.20 (proposé, question 3)

**Le problème** : les sessions de la 0.20 durent 90 jours, et l'app reste installée sur les téléphones. Après la bascule, un parent peut encore noter une prise de médicament dans la 0.20. L'autre parent, sur Serelina, ne la voit pas, et peut redonner une dose.

**Proposé : verrouiller le foyer dans la 0.20 juste après l'import.** C'est une **exception explicite** à « la 0.20 n'est pas touchée » : aucun changement de code ni de conteneur, seulement deux lignes dans le fichier de ce foyer.

- **Verrouiller**, juste après l'import réussi :
  `sqlite3 <…>/data.db "UPDATE users SET password_hash = 'verrouille-migre-v1'; DELETE FROM sessions;"`
  Toutes les sessions du foyer s'arrêtent ; aucun mot de passe ne marche plus, puisque la valeur n'est pas un hachage bcrypt (bcryptjs répond « faux » à une valeur qui ne fait pas 60 caractères : à vérifier sur une 0.20 locale avant le foyer pilote). Les vrais hachages restent dans l'archive de bascule (la copie a été faite avant).
- **Déverrouiller** (retour arrière) : restaurer la copie depuis l'archive, puis
  `sqlite3 <…>/data.db "ATTACH '/root/bascule/<n>.db' AS a; UPDATE users SET password_hash = (SELECT password_hash FROM a.users WHERE a.users.id = users.id);"`
  Les parents se reconnectent avec leur mot de passe habituel.
- Les autres foyers de la 0.20 ne voient aucune différence.

**Sans verrou** (si Thomas refuse) : le message demande de ne plus rien noter dans la 0.20, et Thomas vérifie **dès le lendemain (J + 1)**, sur une nouvelle copie :
`SELECT type, count(*) FROM events WHERE created_at > 'AAAA-MM-JJ HH:MM:SS' GROUP BY type;` (l'heure de bascule, en UTC, au format de SQLite). S'il y a des lignes, il prévient la famille, qui les note dans Serelina.

## Calendrier de bascule

| Quand | Quoi |
|---|---|
| Avant l'ouverture de la migration | B-117 (import réel des données de la 0.20) : commande écrite et testée sur données fictives ; répétition à blanc sur tous les foyers, en mode essai, sur le VPS. |
| Semaine 1 | **Foyer pilote : celui de Thomas.** Import, verrou, deux semaines d'usage réel. |
| Semaine 3 | **Annonce** dans la 0.20 (la bannière, réglée dans les options sans changer de code) et un message direct à chaque famille. Chaque famille choisit son soir, envoie ses adresses et son accord ; chaque adresse répond OK. |
| Jour J d'une famille | Voir ci-dessous. |
| Date de fin passée : 3 mois après l'ouverture de la migration, et au moins 4 semaines après la dernière famille migrée (question 6) | La 0.20 est arrêtée après une dernière sauvegarde ; `baby.candelaresi.fr` redirige vers `serelina.candelaresi.fr`. |

**Le jour J d'une famille** (une heure convenue, le soir, une vingtaine de minutes) :

1. La famille arrête de noter dans la 0.20 et arrête ses minuteurs.
2. Thomas fait la copie (`.backup`), lance l'import en mode essai, lit le compte rendu.
3. Il lance l'import pour de bon.
4. Il verrouille le foyer dans la 0.20 (question 3).
5. Il range la copie dans l'archive de bascule, puis l'efface de `/root/bascule/`.
6. Il écrit à la famille : « C'est prêt. »
7. Chaque parent se connecte à Serelina et confirme son adresse.

**L'archive de bascule** : la copie du fichier SQLite du foyer, prise juste avant l'import, rangée dans les sauvegardes chiffrées (restic) avec une étiquette par famille. Elle garde les vrais hachages (pour le déverrouillage), les premières fois et les notes (pour P-03). Elle suit la durée de conservation que la 0.20 annonce déjà pour ses sauvegardes, environ 13 mois (`backups.js`). Si la famille supprime son compte Serelina, Thomas supprime aussi son archive (`restic forget` de son étiquette).

## Retour arrière

- **Pour une famille, tant que la 0.20 tourne** : Thomas déverrouille le foyer (voir plus haut). La famille revient sur `baby.candelaresi.fr` avec ses identifiants habituels et ses données d'avant la bascule. Thomas supprime ses comptes Serelina depuis l'administration (B-114 ; le foyer part avec le dernier parent). Ce qui a été noté dans Serelina entre-temps ne revient pas dans la 0.20 : la famille peut l'exporter avant (CSV ou JSON, `GET /export`) et le noter à nouveau.
- **Pour toutes les familles** (Serelina a un gros problème) : la même chose, famille par famille. C'est l'intérêt de garder la 0.20 jusqu'au bout.
- **Après l'arrêt de la 0.20** : plus de retour possible vers elle. Serelina se protège seule : sauvegarde de la nuit et sauvegarde avant chaque migration (B-003, base de données et migrations).
- **Un import faux, trouvé après coup** : supprimer les comptes importés, corriger, réimporter depuis la copie de l'archive. Les saisies faites entre-temps dans Serelina seraient perdues : la famille les exporte d'abord.

## Communication aux familles

### Ce qu'elles voient

- **Une nouvelle adresse** : `serelina.candelaresi.fr`, et une app au nouveau nom, Serelina, avec un nouveau look.
- **On se connecte avec son e-mail**, plus avec un identifiant. Le mot de passe reste le même.
- **À la première connexion** : confirmer son adresse en cliquant sur le lien reçu, puis accepter l'utilisation des données de santé.
- **Tout est là** : l'historique, l'enfant, la croissance, les médicaments (qui deviennent des fiches), le congélateur.
- **L'onglet « Maman »** devient la fiche du parent : on la choisit avec « Changer de personne ».
- **Ce qui disparaît** : les rappels de médicaments par e-mail et les alertes de poches qui périment. Les premières fois ne sont pas encore dans Serelina : elles sont gardées de côté et reviendront. Les notes des températures et des sorties ne sont pas reprises.
- **L'ancienne app ne s'ouvre plus** pour leur foyer après la bascule (avec le verrou) : elles peuvent la désinstaller.

### Bannière de la 0.20 (300 caractères au plus, `announcement_fr` et `announcement_en`)

> Baby Tracker devient Serelina ! Vos données vous suivent. Thomas va vous contacter pour choisir le jour du passage. D'ici là, rien ne change.

> Baby Tracker is becoming Serelina! Your data comes with you. Thomas will get in touch to pick your switch-over day. Until then, nothing changes.

### Message à chaque famille (à adapter, en français ou en anglais)

> Bonjour,
>
> Baby Tracker devient **Serelina** : une nouvelle app, plus simple, avec vos données de toujours.
>
> Ce qu'il me faut : **une adresse e-mail par parent**, et votre accord pour que je transfère vos données. L'adresse servira à vous connecter, à la place de votre identifiant. Je vous écrirai à chaque adresse : répondez simplement OK. Votre mot de passe reste le même.
>
> Choisissez un soir. Ce soir-là, à l'heure convenue, arrêtez les minuteurs en cours et ne notez plus rien dans Baby Tracker. Je transfère vos données (une vingtaine de minutes) et je vous écris. Ensuite, Baby Tracker ne s'ouvrira plus pour votre foyer.
>
> Allez alors sur serelina.candelaresi.fr, connectez-vous avec votre e-mail et votre mot de passe habituel, et cliquez sur le lien que vous recevrez. Si votre mot de passe ne marche plus, utilisez « Mot de passe oublié ».
>
> Tout votre historique sera là. Les rappels par e-mail s'arrêtent, et les premières fois reviendront plus tard (elles sont gardées).
>
> En cas de gros souci, je peux vous remettre sur Baby Tracker jusqu'au [date].
>
> Thomas

## Risques

| Risque | Parade |
|---|---|
| Une adresse fausse ou deux adresses inversées : le compte, fiche « Maman » comprise, irait à quelqu'un d'autre | Chaque adresse répond OK à « cette adresse sera le compte de <prénom> » avant l'import ; correspondances collées, pas tapées. |
| Une saisie notée dans la 0.20 après la bascule (double dose de médicament) | Verrou juste après l'import (question 3) ; sans verrou, vérification à J + 1. |
| La purge des comptes non confirmés supprime un foyer importé | Un compte qui a une adhésion n'est jamais purgé (B-103, comptes et connexion par e-mail) ; test en CI. |
| Données « Maman » mal rattachées | Les règles de `who` sont celles du code de la 0.20, testées ; l'import s'arrête si « Maman » n'est pas désigné ou pas repris. |
| Une saisie 0.20 refusée par les règles de la v1.0 | Mode essai et répétition à blanc ; liste précise des cas ; correction dans la 0.20 par la famille, ou tolérance écrite dans ce document. |
| Une copie de la prod qui fuit | Copies seulement dans `/root/bascule/` (700), effacées le soir même ; archive chiffrée ; tests sur données fictives ; rien dans le dépôt ni dans les logs. |
| La 0.20 gênée | Copie par `.backup` (lecture cohérente) ; seul le verrou écrit dans le fichier du foyer migré ; aucun changement de code, de conteneur ni des autres foyers. |
| Une inscription par-dessus un compte importé remplace le mot de passe 0.20 | Accepté ; le compte garde son foyer ; le message renvoie vers « Mot de passe oublié ». |
| Une famille qui ne migre jamais | Une date de fin annoncée (question 6). |

## Questions pour Thomas

1. **Les adresses** : la famille les envoie avec son accord, chaque adresse répond OK, puis import en comptes non confirmés. **Je recommande** ce parcours, plutôt qu'une connexion par identifiant 0.20 dans Serelina (deux écrans non dessinés).
2. **Le consentement santé des comptes repris** : **je recommande** de le demander à la première connexion, avec les cases de l'inscription (un petit écran, B-011 « adapter le design ») ; sans lui, l'API ne sert pas les données du foyer.
3. **Verrouiller le foyer dans la 0.20 juste après l'import** (exception à « la 0.20 n'est pas touchée » : deux lignes SQL dans le fichier du foyer migré, réversibles). **Je recommande oui** : c'est la seule parade sûre contre une saisie, ou une double dose, notée dans l'ancienne app. Sinon : vérification à J + 1.
4. **Tétées « les deux côtés »** : **je recommande** de laisser la répartition vide plutôt qu'un 50/50 inventé.
5. **Notes des températures et des sorties** : **je recommande** de ne pas les reprendre (elles restent dans l'archive) plutôt que d'ajouter un champ « note ».
6. **Date de fin de la 0.20** : **je recommande** de l'annoncer dès le premier message : trois mois après l'ouverture de la migration (le jour où l'annonce et le message partent vers toutes les familles, voir `plan.md`), et au moins quatre semaines après la dernière famille migrée.

## Conséquences

- **B-117 (import réel des données de la 0.20)** : écrit la commande décrite ici (`serelina/backend/import-0-20/`), ses tests sur données fictives, la répétition à blanc et la procédure du jour J (copie, import, verrou, archive) dans `docs/v1/operations.md`, sans détails de notre instance.
- **B-003 (base de données et migrations)** (`base-de-donnees.md`), **corrigé dans la même PR** : la section « Depuis la 0.20 » selon ce document ; `health_consent_at` vide = « pas de consentement en cours, accès bloqué », et non « retiré » ; la liste des textes libres.
- **`api.md` et B-103 (comptes et connexion par e-mail)** :
  - un compte non confirmé n'est purgé à l'expiration de son lien **que s'il n'a aucune adhésion** ;
  - une inscription sur un compte importé non confirmé garde son foyer (elle peut remplacer le mot de passe : accepté) ;
  - un ancien mot de passe de moins de 12 caractères reste accepté à la connexion ; hachages `$2a$` et `$2b$` acceptés et convertis ;
  - consentement demandé à la première connexion, accès bloqué sans lui (question 2).
- **B-106 (enfants et fonctions)** : une fonction qui crée la fiche adulte d'un parent, réutilisée par l'import ; pas de fiche adulte sans adhésion.
- **B-107 (saisies et minuteurs)** : la table `tags` → `quality` ; `sides` vide accepté pour une tétée reprise (question 4).
- **B-108 (médicaments)** : des fiches sans dose, sans intervalle ni maximum, et des noms sans préréglage ; jamais de préréglage adulte sur une fiche d'enfant.
- **B-011 (adapter le design)** : l'écran de consentement à la première connexion (question 2), et rien d'autre : le parcours réutilise la connexion, H7.2 bis et le mot de passe oublié.
- **B-116 (déploiement de la v1 sur le VPS)** : rien de nouveau pour le réseau (la commande passe par le `port-forward` de Thomas) ; une étiquette par famille dans le dépôt restic de la v1.0 pour l'archive de bascule.
- **B-114 (administration)** : rien de nouveau dans la carte, mais elle passe **avant le pilote (J4, `plan.md`)** : la suppression d'un compte par l'admin sert au retour arrière et à la reprise d'un import.
- **P-03 (premières fois)** : les premières fois se reprendront depuis l'archive de bascule, tant qu'elle existe (environ 13 mois).
- **La 0.20** : aucun changement de code. La bannière (`announcement_fr`, `announcement_en`) est réglée dans ses options ; le verrou (question 3) écrit deux lignes dans le fichier de chaque foyer migré.
