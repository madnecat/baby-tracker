# Migration des données 0.20 → v1.0

- **Statut** : décidé (réponses de Thomas du 2026-12-14)
- **Date** : 2026-12-09, mis à jour le 2026-12-14, puis le 2026-12-22 (outil et scripts écrits, B-117)
- **Carte** : B-007 (l'outil, les scripts et la procédure : B-117 ; la bascule des familles se fait plus tard, quand les apps sont prêtes)
- **S'appuie sur** : `docs/v1/base-de-donnees.md` (schéma v1, section « Depuis la 0.20 »), `docs/v1/api.md` (comptes, connexion, saisies), `docs/v1/architecture.md` (coexistence sur le VPS, dépôt public), `docs/v1/logs.md` (rien de personnel dans les logs), et le code de la 0.20 : `server/schema.sql`, `server/src/migrations.js` (version 8), `server/src/households.js`, `web/src/lib/medications.js`, `web/src/lib/sleep.js`, `server/src/fixtures/productionData.js`

## En bref

- **Une famille à la fois, quand elle est prête.** La 0.20 continue de tourner sans changement de code ; chaque famille choisit son soir de bascule, après une annonce.
- **Une commande d'import**, lancée à la main par Thomas sur le VPS, lit une copie du fichier SQLite du foyer et écrit dans PostgreSQL **en une seule transaction** : tout passe ou rien n'est écrit. Un mode « essai » fait tout, puis annule, et affiche les comptages.
- **Les e-mails** : Thomas a déjà l'accord des familles, y compris pour les données de santé. Il récupère l'adresse de chaque parent et l'import crée des **comptes complets** : adresse confirmée, consentement santé enregistré, mot de passe de la 0.20 gardé. Le parent se connecte directement avec son e-mail et son mot de passe habituel.
- **L'onglet « Maman »** devient la fiche adulte du parent concerné, avec ses fonctions (contractions, médicaments et température). Chaque parent repris a sa fiche adulte, comme à l'inscription en v1.0.
- **Le congélateur** est déjà rangé par foyer dans la 0.20 (un fichier par foyer, un enfant par foyer) : il passe tel quel.
- **La 0.20 n'est pas verrouillée** après l'import. Le message demande aux familles de ne plus y noter, et Thomas vérifie le lendemain qu'aucune saisie n'y a été faite.
- **Non repris** : les sessions, les rappels par e-mail, les premières fois, les notes des températures et des sorties, et deux réglages d'affichage.
- **Retour arrière** : tant que la 0.20 tourne, une famille peut y revenir : ses données 0.20 sont toujours là.
- **Puis on supprime** (Thomas, 22 déc.) : quand une famille confirme que tout y est, son fichier 0.20 est supprimé à la main. Quand les deux familles ont confirmé, la 0.20 est arrêtée et ses sauvegardes sont supprimées. Rien n'est gardé à part.
- **Deux familles seulement** utilisent encore la 0.20 : celle de Thomas et une autre. Tout se fait à la main.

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

## Ce que la 0.20 stocke vraiment

Lu dans le code (`server/schema.sql`, version 8 de `migrations.js`) :

- **Un fichier SQLite par foyer** (`households/<slug>/data.db`, dans le dossier `data/` monté par Docker Compose). Rien n'est partagé entre foyers. Le nom du dossier (`slug`) est choisi par Thomas et peut contenir un nom de famille : il n'est jamais repris dans la v1.0 ni dans ses logs (le journal `sudo` du VPS, lui, garde les commandes de Thomas).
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
| — | `accounts.email` | L'adresse du parent, récupérée par Thomas (voir « Comment chaque parent obtient son e-mail »). `email_verified_at` = l'heure de l'import : le compte est complet dès le départ. |
| `users.password_hash` | `accounts.password_hash` | Copié tel quel (`$2a$`/`$2b$`). Converti en Argon2id à la connexion suivante (B-003, base de données et migrations). Un ancien mot de passe de moins de 12 caractères reste accepté pour se connecter : la règle des 12 caractères ne vaut que pour un nouveau mot de passe. |
| `users.display_name` | `accounts.display_name` | Copié. |
| `users.language` | `accounts.language` | Copié ; vide → `en`, comme la 0.20 (`getUserLanguage`). |
| `users.theme` | `accounts.theme` | Copié ; vide = automatique dans les deux. |
| — | `accounts.units` | `metric` : la 0.20 ne connaît que le métrique. |
| — | `accounts.health_consent_at` | **L'heure de l'import** : Thomas a déjà l'accord écrit de chaque famille pour ses données de santé. Rien n'est redemandé à la première connexion. |
| `users.created_at` | `accounts.created_at` | Copié, lu comme UTC. |
| chaque parent repris | `memberships` (`role` = `parent`) | Tous les comptes de la 0.20 sont des parents. Chaque adhésion pointe vers la fiche adulte du parent (`person_id`). |
| `sessions` | rien | Non repris : chacun se reconnecte une fois. |
| — | `admins` | Rempli à la main sur le serveur pour le compte de Thomas, après l'import de son foyer, comme prévu en B-003. |

### Personnes et fonctions

| 0.20 | v1.0 | Transformation |
|---|---|---|
| `child` | `persons` (`kind` = `child`) | `name` → `display_name`, `date_of_birth` → `birth_date`, `sex` copié (`female` ou `male`), `growth_reference` vide. Une date de naissance dans le futur est une date prévue : l'enfant est « à venir » (`due_date`), sauf s'il a déjà des saisies ou des mesures (l'import s'arrête). Pas de ligne `child` mais des saisies d'enfant ou des mesures : l'import s'arrête ; des données « Maman » seules passent. Un `child` sans date de naissance, ou sans prénom, arrête aussi l'import (contraintes de `V005`, B-106 : un enfant né a un prénom, un enfant a toujours une date). |
| chaque parent repris | `persons` (`kind` = `adult`) | Une fiche par parent repris, avec son prénom et les fonctions d'un parent créé par inscription en v1.0 (même code, B-106 « enfants et fonctions ») ; en B-106, une fiche adulte naît avec `medication_temperature` activée (`insertAdultPerson`). **Pas de fiche adulte sans compte** en v1.0 : un parent non repris n'a pas de fiche. |
| `settings.mom_user_id` (« Maman ») | la fiche adulte de ce parent | Elle reçoit les saisies de l'onglet « Maman » (voir « Saisies ») et la fonction `medication_temperature` ; `contractions` : ligne suivante. **L'import s'arrête** si le foyer a des données « Maman » et que `mom_user_id` est vide, **ou** que ce parent n'est pas repris (pas d'adresse). Thomas demande à la famille quel parent reprend ces données (option de la commande), ou que ce parent donne une adresse. |
| `settings.hide_contractions` = 1, ou enfant déjà né | `contractions` désactivée sur cette fiche | Les contractions restent dans l'historique ; la tuile et la carte ne s'affichent plus. C'est ce que fait la v1.0 au jour J. Activée seulement si l'enfant est à venir (ou absent) et que la 0.20 ne la masquait pas ; un parent peut la réactiver. |
| — | fonctions de l'enfant | Les essentiels de la v1.0 (tétée et biberon, couches, sommeil, médicaments et température), plus chaque fonction qui a au moins une donnée dans la 0.20 : `outings` (une sortie), `growth` (une mesure). Le congélateur du foyer (`households.freezer_enabled`) est activé s'il a au moins une poche. `tummy_time` et `night_and_naps` restent comme à la création d'un enfant en v1.0. |

### Saisies

Toutes les saisies vont dans `events`. `created_by` → `entered_by` (le compte du parent, ou vide si ce parent n'est pas repris). `created_at` et `updated_at` sont copiés. Chaque saisie reçoit un nouvel UUID v4. Chaque `details` est vérifié par les classes de `backend/domain`, comme une saisie faite dans l'app (`Event.imported`) ; les seules tolérances sont celles écrites ici.

| Type 0.20 | Personne en v1.0 | `details` 0.20 → v1.0 |
|---|---|---|
| `breastfeeding` | enfant | `side` + `firstSide` → `firstSide` et `sides` (temps à gauche et à droite) : `left` ou `right` → tout le temps actif (durée moins les pauses) sur ce côté. **`both` : la 0.20 ne sait pas combien de temps de chaque côté** → `sides` vide, `firstSide` gardé (pas de 50/50 inventé). `pauses` (`from`, `to`) → `pauses`, même contenu. `tags` → `quality` (une seule valeur en v1.0, maquette H2.6) : un seul tag est repris tel quel ; plusieurs tags gardent le plus parlant, dans cet ordre : `hard_latch`, `dozed`, `searching`, `efficient` (B-107) ; `afterFeed` → `afterFeed`. Comme dans la 0.20 : une pause illisible est ignorée, deux pauses qui se chevauchent n'en font qu'une, une pause restée ouverte dure jusqu'à la fin de la tétée, une pause qui déborde est tenue dans ses heures, une étiquette inconnue est ignorée. |
| `bottle` | enfant | `volumeMl`, `contents` (`breast_milk`, `formula`, `mixed`) : copiés. Bornes de la v1.0 (B-107) : volume entier de 1 à 1 000 ml (un volume décimal est arrondi), lieu d'une sortie de 100 caractères au plus (coupé), température de 30,0 à 45,0 °C (hors bornes : ligne signalée à la famille). |
| `diaper` | enfant | `wet`, `dirty` : copiés ; `consistency` seulement avec des selles (la 0.20 la garde quand on décoche « selles »). Ni pipi ni selles : l'import s'arrête. |
| `sleep` | enfant | rien. |
| `outing` | enfant | `location` (texte libre) → `location`. `notes` : non repris. |
| `temperature` | `who` = `mom` → fiche de Maman ; sinon → enfant | `valueC` (37,8) → `tenthsC` (378), arrondi au dixième. `notes` : non repris. |
| `medication` | `who` = `baby` → enfant ; **sinon (`mom` ou absent) → fiche de Maman** | `doseAmount`, `doseUnit` copiés, **vides acceptés** (la 0.20 en a) ; une dose de 0 devient vide, trois décimales au plus. `name` et `intervalHours` servent à trouver la fiche `medications` (ci-dessous) → `medication_id`. |
| `contraction` | fiche de Maman | `intensity` copiée. |

**Aucun minuteur en cours.** Une tétée, un sommeil, une sortie ou une contraction sans fin (`ended_at` vide) arrête l'import : on ne peut calculer ni les côtés d'une tétée ni la fin d'une pause ouverte. La famille arrête ses minuteurs dans la 0.20 avant la bascule (c'est dans le message), puis Thomas relance.

**Instants** : lus comme UTC. Une valeur qui n'est ni un ISO avec `Z` ni le format de SQLite arrête l'import (on ne devine pas).

### Médicaments

La 0.20 n'a pas de fiches ; la v1.0 en a. L'import en crée **une par personne et par nom distinct**, sans tenir compte des majuscules, comme la v1.0 l'exige depuis B-108. Un nom suggéré est reconnu en français et en anglais, avec ou sans accent (« Paracétamol » et « paracetamol » : une seule fiche) ; sinon la famille aurait deux fiches du même médicament, chacune ignorant les prises de l'autre :

| `medications` v1.0 | Valeur |
|---|---|
| `person_id` | l'enfant ou la fiche de Maman, selon la règle de `who` ci-dessus |
| `name` | le nom stocké dans la 0.20 (« Paracetamol », ou le texte tapé pour « Autre ») |
| `preset_key` | rempli si le nom est l'un des noms suggérés de la v1.0 (paracétamol, ibuprofène, vitamine D, fer), sinon vide (« Autre »), pour un enfant comme pour un adulte : un nom suggéré ne porte ni dose ni délai (21 déc.), la fiche garde les valeurs de la dernière prise. Diclofenac, Dihydrocodeine et Co-codamol n'ont pas de nom suggéré : ils gardent ce nom anglais, même pour un parent francophone. |
| `dose_amount`, `dose_unit` | ceux de la prise la plus récente de ce nom ; **vides si la 0.20 n'en a pas** (B-108 « médicaments » accepte une fiche sans dose ; sans dose, pas d'unité). Les unités courantes deviennent celles de la v1.0 (« mL » → `ml`, « gouttes » → `drop`, « comprimé » → `tablet`), de même dans chaque prise ; une autre reste telle quelle. |
| `interval_minutes` | `intervalHours` × 60 de la prise la plus récente ; vide si absent ou 0 (« à la demande »), ou hors des bornes de la v1.0 (15 min à 92 jours ; le compte rendu en donne le nombre) |
| `max_doses_per_24h` | vide (la 0.20 n'a pas de maximum) |
| `daily` | faux |
| `archived_at` | rempli (à l'heure de l'import) si la dernière prise date de plus de 30 jours **et** que son délai est passé (une ampoule tous les trois mois reste active) : la fiche est retirée, son historique reste. Sinon, fiche active. |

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

Une mesure de la 0.20 hors des plages de la v1.0 (poids 200 g à 60 kg, taille 15 cm à 1,80 m, tour de tête 15 à 70 cm, B-109) est copiée telle quelle (la base accepte plus large) ; pour la corriger dans l'app, il faudra changer la valeur fautive. Une mesure vide, ou que la base refuserait, arrête l'import.

### Congélateur

| 0.20 | v1.0 |
|---|---|
| un fichier par foyer | `household_id` du foyer importé : rien à regrouper |
| `reference`, `quantity_ml`, `frozen_on`, `expires_on`, `notes` | copiés |
| `status` `frozen`, `used`, `expired` | copié, sauf une poche `expired` dont la date limite n'est pas encore passée : la 0.20 ne périme que les dates passées, elle a donc été jetée → `discarded`, sans date de sortie. |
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
| `milestone_completions` (premières fois) | pas en v1.0 ; pas besoin de les garder (Thomas, 22 déc.) | nulle part, une fois la 0.20 supprimée |
| `notes` des températures et des sorties | pas de champ en v1.0, pas utiles | nulle part, une fois la 0.20 supprimée |
| `notification_prefs`, `medication_reminders`, `freezer_alert_runs` | la v1.0 n'a pas de tâche planifiée | nulle part : ce sont des réglages et des traces d'envoi |
| `sessions` | jetons de la 0.20 | nulle part |
| `notification_prefs.email` | adresse de rappel, jamais vérifiée, pas forcément celle que le parent veut pour se connecter | non utilisée : on demande l'adresse à la famille |

## Comment chaque parent obtient son e-mail

**Décidé : Thomas crée des comptes complets, sans étape pour le parent.** Les familles lui ont déjà donné leur accord, y compris pour les données de santé.

1. **Thomas récupère une adresse par parent** auprès de la famille (« Alice : … ; Bob : … »), et vérifie avec elle qu'aucune n'est inversée : le compte, fiche « Maman » comprise, ira à cette adresse.
2. **Le jour J**, il colle les correspondances (identifiant 0.20 → adresse) dans la commande d'import, sur son entrée standard. Elles ne sont écrites dans aucun fichier, ni dans le dépôt, ni dans les logs.
3. **L'import** crée chaque compte avec cette adresse, `email_verified_at` et `health_consent_at` remplis à l'heure de l'import, et le hachage bcrypt de la 0.20. Il n'envoie aucun e-mail.
4. **Le parent** ouvre Serelina, se connecte avec **son e-mail et son mot de passe de la 0.20**, et arrive sur Aujourd'hui avec tout son historique. Aucun écran en plus.
5. **Mot de passe oublié** ? `POST /auth/password-reset` marche comme pour tout compte.

**Ce qui protège** : le compte appartient à qui contrôle la boîte mail (« Mot de passe oublié » suffit à y entrer). Une adresse fausse donnerait le foyer à quelqu'un d'autre : c'est pourquoi Thomas relit les adresses avec la famille avant l'import.

**Écarté** : une connexion par identifiant 0.20 dans la v1.0, suivie d'un écran « ajoutez votre e-mail » (deux écrans non dessinés) ; des comptes non confirmés, confirmés par un lien à la première connexion (une étape de plus pour les parents, et deux règles de plus dans l'API).

**Un parent qui ne veut pas de compte v1.0** (ou n'a plus d'adresse) : il n'est pas repris. Ses saisies restent, avec `entered_by` vide (« ancien membre »). Il faut au moins un parent par foyer, et le parent « Maman » doit être repris si le foyer a des données « Maman » (voir « Personnes et fonctions »).

## La commande d'import

### Où elle vit et comment elle tourne

- **Le code** : un petit module Kotlin, `serelina/backend/import-0-20/`, qui dépend de `backend/domain` et `backend/persistence`. Il lit SQLite avec le pilote JDBC `sqlite-jdbc`. Il est livré dans l'image du backend, avec son propre point d'entrée. On le supprime quand toutes les familles ont migré.
- **Le lancement** : le script `migrate-020.sh` (`serelina/deploy/k3s/scripts/`), lancé par Thomas sur le VPS. Il démarre un pod temporaire (`jobs/import-020.yaml`), y envoie la copie du foyer (`kubectl exec`), y lance la commande, puis supprime le pod. La copie n'est qu'en mémoire dans ce pod. Le pas à pas : `operations.md`, « Migrer une famille depuis la 0.20 ».
- **Pourquoi pas `docker run` et un `port-forward`**, comme prévu d'abord ici : depuis, la v1.0 tourne dans k3s. Un pod utilise l'image et les secrets déjà en place : aucun mot de passe à sortir de k3s, aucun port ouvert, et l'outil a toujours la version de la base.
- **Le compte PostgreSQL** : le compte applicatif, soumis aux règles par ligne. La commande déclare le nouveau foyer dans sa transaction, comme le backend (B-003). Pas besoin du compte propriétaire ni de `BYPASSRLS`.

### La copie du fichier

- **Depuis le VPS, pas depuis l'app** : `sqlite3 -readonly <dossier de la 0.20>/data/households/<slug>/data.db ".backup /root/bascule/<n>.db"`, lancée par le script. La commande `.backup` de SQLite fait une copie cohérente pendant que la 0.20 tourne (mode WAL). `backups.js` fait la même chose, mais depuis l'intérieur de l'app ; on ne peut pas s'en servir de l'extérieur. Installer `sqlite3` sur le VPS s'il manque (`apt install sqlite3`).
- **Où elle va** : un dossier `/root/bascule/`, créé en `700`, la copie en `600`, propriété de root. Le nom du fichier est un numéro (`1.db`, `2.db`), jamais le `slug`.
- **Ensuite** : la copie est effacée du disque dès qu'elle est dans le pod. Le script efface aussi le dossier en sortant, même après une erreur ou un Ctrl-C. Le vrai fichier de la 0.20 reste en place : c'est lui le retour arrière, jusqu'à la confirmation de la famille.

### Ce qu'elle fait

1. Vérifie que le fichier est à la dernière version de la 0.20 (`PRAGMA user_version = 8`). Sinon, elle s'arrête. Toute la prod est à 8 : la 0.20 migre chaque foyer au démarrage.
2. Vérifie les cas qui l'arrêtent :
   - un parent sans adresse qui n'est pas marqué « non repris » ;
   - une adresse déjà utilisée par un compte v1.0 ;
   - des données « Maman » sans parent désigné, ou avec un parent non repris ;
   - une saisie sans fin (minuteur en cours) ;
   - une saisie invalide pour la v1.0, ou un instant illisible ;
   - un foyer sans enfant mais avec des saisies d'enfant.

   Elle continue après un refus, pour donner toutes les lignes à corriger en une fois.

   Pour chaque cas, elle affiche **seulement le type, le numéro de ligne SQLite et la raison**. Jamais d'identifiant de connexion, de prénom ni de contenu.
3. Ouvre **une transaction** PostgreSQL, écrit tout dans l'ordre des tableaux ci-dessus, et vérifie les comptages (saisies par type, poches, mesures) entre la 0.20 et ce qu'elle vient d'écrire : un écart annule tout. Ce qui est laissé ou raccourci sans arrêter l'import (notes, lieux trop longs, étiquettes en trop, pauses illisibles, intervalles hors bornes) est compté dans le compte rendu.
4. **En mode essai**, elle annule la transaction. Sinon, elle la valide. Un troisième mode, **répétition**, est un essai sans aucune adresse à donner : elles sont fictives, et si « Maman » n'est pas désignée, le premier parent en tient lieu et le compte rendu le signale.
5. Affiche un compte rendu : l'UUID du nouveau foyer et des comptages. Aucun prénom, aucune adresse, aucun identifiant 0.20, aucun nom de médicament, aucun `slug`.

### Rejouable sans risque

- **Un échec ne laisse rien** : la transaction est annulée, on corrige et on relance.
- **Une relance après un succès s'arrête d'elle-même** : les adresses ont déjà un compte (étape 2).
- **Pour refaire un import** (une erreur trouvée après coup), Thomas supprime les comptes importés depuis l'administration (`POST /admin/accounts/{id}/delete`, B-114, mergée avant le pilote) : avec le dernier parent, le foyer entier part (B-003). Puis il relance. Aucune table en plus pour suivre les imports.

### Ce qu'elle affiche

Un compte rendu en français, lu par Thomas à l'écran. Pas de lignes JSON `import.legacy.*` comme prévu d'abord : personne ne les ramasserait. Seulement l'UUID du foyer, des comptages et, pour un cas bloquant, la table, le numéro de ligne et la raison. Ni prénom, ni adresse, ni identifiant 0.20, ni nom de dossier, ni contenu de saisie, ni message d'exception (seulement sa classe et le code SQL) : un test le vérifie.

Le script, lui, montre à Thomas les noms de dossiers (`list`) et les identifiants des parents (`migrate`), puisqu'il doit les associer aux adresses : cette partie ne se colle nulle part.

### Tests (dépôt public : rien de réel)

- **Le schéma 0.20 figé** : `server/schema.sql` à la version 8 est copié dans les ressources de test du module, et n'est plus jamais modifié (comme `fixtures/schema-v*.sql` dans la 0.20).
- **Des données fictives** sur le modèle de `server/src/fixtures/productionData.js` : Alice et Bob, des adresses en `@example.test`, des hachages bcrypt de mots de passe de test, et tous les cas de ce document :
  - une prise sans `who` (à Maman), une prise `baby` nommée « Paracetamol » (fiche enfant, nom suggéré `paracetamol`), une prise sans dose ni unité ;
  - une température sans `who` (à l'enfant) ;
  - une tétée `both` avec des pauses ;
  - un médicament « Autre » ;
  - une poche de chaque statut ;
  - des premières fois (qui ne doivent pas arriver en v1.0) ;
  - les cas qui doivent arrêter l'import : un minuteur en cours, un foyer sans `mom_user_id` avec des données « Maman », un parent « Maman » non repris.
- **Ce que la CI vérifie**, sur un vrai PostgreSQL :
  - chaque ligne des tableaux de correspondance ;
  - les comptes importés sont complets (adresse confirmée, consentement enregistré) : la connexion avec le mot de passe de test ouvre directement une session, et le hachage est converti en Argon2id ;
  - la règle par ligne : le foyer importé est invisible depuis un autre foyer ;
  - un échec au milieu ne laisse aucune ligne ;
  - une relance s'arrête ;
  - le mode essai n'écrit rien ;
  - aucune donnée fictive reconnaissable dans la sortie de la commande.
- **La répétition à blanc** (B-117, import réel des données de la 0.20) se fait sur le VPS, avec des copies des vrais fichiers, en mode essai. Seuls les comptages sont regardés, et les copies sont effacées ensuite. Rien ne quitte le VPS.

## Pas de verrou dans la 0.20

**Décidé : la 0.20 n'est pas touchée**, même pour le foyer migré. Les sessions de la 0.20 durent 90 jours et l'app reste installée sur les téléphones : un parent pourrait encore y noter une prise de médicament que l'autre, sur Serelina, ne verrait pas.

**La parade** : le message demande de ne plus rien noter dans la 0.20 et de la désinstaller. Thomas vérifie **le lendemain (J + 1)** avec `scripts/migrate-020.sh check` (la commande exacte est affichée pendant la bascule). Une empreinte du fichier, prise à la bascule, dit si l'enfant, une saisie, une mesure ou une poche a été ajouté, modifié ou supprimé ; des nombres disent quoi. S'il y a du nouveau, il prévient la famille, qui le note dans Serelina. La même commande se relance juste avant de supprimer le fichier 0.20.

## Calendrier de bascule

| Quand | Quoi |
|---|---|
| Avant l'ouverture de la migration | B-117 (import réel des données de la 0.20) : commande écrite et testée sur données fictives ; répétition à blanc sur tous les foyers, en mode essai, sur le VPS. |
| Semaine 1 | **Foyer pilote : celui de Thomas.** Import, deux semaines d'usage réel. |
| Semaine 3 | **L'autre famille** : Thomas la prévient directement (la bannière de la 0.20 est facultative). Elle choisit son soir et envoie ses adresses. |
| Jour J d'une famille | Voir ci-dessous. |
| Quand une famille confirme que tout est dans Serelina | Son fichier 0.20 est supprimé, à la main. |
| Quand les deux familles ont confirmé | Tout à la fin : la 0.20 est arrêtée, ses données et **ses sauvegardes** sont supprimées, et `baby.candelaresi.fr` redirige vers `serelina.candelaresi.fr`. |

**Le jour J d'une famille** (une heure convenue, le soir, une vingtaine de minutes) :

1. La famille arrête de noter dans la 0.20 et arrête ses minuteurs.
2. Thomas lance `scripts/migrate-020.sh migrate <n>` : copie, adresses collées, essai, et son compte rendu.
3. Il tape « importer » : l'import se fait pour de bon.
4. Il écrit à la famille : « C'est prêt. »
5. Chaque parent se connecte à Serelina avec son e-mail et son mot de passe habituel.
6. Le lendemain, Thomas vérifie qu'aucune saisie n'a été faite dans la 0.20 (voir « Pas de verrou dans la 0.20 »).

**La confirmation** : après quelques jours d'usage, Thomas demande à la famille si tout y est (historique, croissance, médicaments, congélateur). Sans réponse, rien n'est supprimé. Une fois qu'elle a dit oui, il supprime son fichier 0.20 : `operations.md`, « Supprimer le fichier 0.20 d'une famille ».

**Les sauvegardes de la 0.20** (dossier `baby-tracker-backups` du Drive, chiffré) gardent encore une copie de ce fichier : jusqu'à environ 13 mois si on les laisse vieillir (12 copies mensuelles, puis la corbeille du Drive). Ce ménage est fait par la 0.20 elle-même : **si on l'arrête sans supprimer le dossier, les copies restent pour toujours.** D'où sa suppression à la main, en tout dernier. Celles de la v1.0 (`serelina-backups`) sont un autre dossier : on n'y touche pas.

## Retour arrière

- **Pour une famille, tant que son fichier 0.20 n'est pas supprimé** : rien à rouvrir, la 0.20 n'a pas été touchée. La famille revient sur `baby.candelaresi.fr` avec ses identifiants habituels et ses données d'avant la bascule. Thomas supprime ses comptes Serelina depuis l'administration (B-114 ; le foyer part avec le dernier parent). Ce qui a été noté dans Serelina entre-temps ne revient pas dans la 0.20 : la famille peut l'exporter avant (CSV ou JSON, `GET /export`) et le noter à nouveau.
- **Pour toutes les familles** (Serelina a un gros problème) : la même chose, famille par famille.
- **Après la suppression de son fichier 0.20** : plus de retour vers la 0.20, sauf par une sauvegarde de nuit de la 0.20 (`docs/backups.md`), tant qu'elles existent. Serelina se protège seule : sauvegarde de la nuit et sauvegarde avant chaque migration (B-003, base de données et migrations).
- **Un import faux, trouvé après coup** : tant que le fichier 0.20 est là, supprimer les comptes importés, corriger, relancer l'import. Les saisies faites entre-temps dans Serelina seraient perdues : la famille les exporte d'abord.

## Communication aux familles

### Ce qu'elles voient

- **Une nouvelle adresse** : `serelina.candelaresi.fr`, et une app au nouveau nom, Serelina, avec un nouveau look.
- **On se connecte avec son e-mail**, plus avec un identifiant. Le mot de passe reste le même.
- **Rien à faire à la première connexion** : le compte est prêt.
- **Tout est là** : l'historique, l'enfant, la croissance, les médicaments (qui deviennent des fiches), le congélateur.
- **L'onglet « Maman »** devient la fiche du parent : on la choisit avec « Changer de personne ».
- **Ce qui disparaît** : les rappels de médicaments par e-mail et les alertes de poches qui périment. Les premières fois ne sont pas reprises. Les notes des températures et des sorties ne sont pas reprises, ni les avertissements de la 0.20 sur certains médicaments (codéine, dihydrocodéine, diclofénac). Une seule étiquette de qualité par tétée.
- **L'ancienne app reste ouverte** mais ne doit plus servir : elles la désinstallent après la bascule. Une fois qu'elles ont confirmé, leurs données y sont supprimées.

### Bannière de la 0.20 (300 caractères au plus, `announcement_fr` et `announcement_en`)

> Baby Tracker devient Serelina ! Vos données vous suivent. Thomas va vous contacter pour choisir le jour du passage. D'ici là, rien ne change.

> Baby Tracker is becoming Serelina! Your data comes with you. Thomas will get in touch to pick your switch-over day. Until then, nothing changes.

### Message à chaque famille (à adapter, en français ou en anglais)

> Bonjour,
>
> Baby Tracker devient **Serelina** : une nouvelle app, plus simple, avec vos données de toujours.
>
> Ce qu'il me faut : **une adresse e-mail par parent** (elle servira à vous connecter, à la place de votre identifiant ; votre mot de passe reste le même), le téléphone de chacun (Android ou iPhone), et le pays où vous vivez, pour les heures. Ne créez pas de compte vous-mêmes : je m'en occupe.
>
> Choisissez un soir. Ce soir-là, à l'heure convenue, arrêtez les minuteurs en cours et ne notez plus rien dans Baby Tracker. Je transfère vos données (une vingtaine de minutes) et je vous écris. Ensuite, ne notez plus rien dans Baby Tracker et désinstallez-le.
>
> Installez alors l'app avec le lien que je vous enverrai (ou allez sur serelina.candelaresi.fr), connectez-vous avec votre e-mail et votre mot de passe habituel. Si votre mot de passe ne marche pas, utilisez « Mot de passe oublié ».
>
> Votre historique sera là, sauf les notes des températures et des sorties. Les rappels par e-mail s'arrêtent. Les premières fois ne sont pas reprises.
>
> Regardez bien vos données, puis dites-moi si tout y est. Après votre accord, je supprime vos données de Baby Tracker. Jusque-là, en cas de gros souci, je peux vous y remettre.
>
> Thomas

## Risques

| Risque | Parade |
|---|---|
| Une adresse fausse ou deux adresses inversées : le compte, fiche « Maman » comprise, irait à quelqu'un d'autre | Thomas relit les adresses avec la famille avant l'import ; correspondances collées, pas tapées. |
| Une saisie notée dans la 0.20 après la bascule (double dose de médicament) | Le message demande de désinstaller la 0.20 ; vérification à J + 1. |
| Données « Maman » mal rattachées | Les règles de `who` sont celles du code de la 0.20, testées ; l'import s'arrête si « Maman » n'est pas désigné ou pas repris. |
| Une saisie 0.20 refusée par les règles de la v1.0 | Mode essai et répétition à blanc ; liste précise des cas ; correction dans la 0.20 par la famille, ou tolérance écrite dans ce document. |
| Une copie de la prod qui fuit | Copies seulement dans `/root/bascule/` (700) et dans la mémoire du pod, effacées par le script ; tests sur données fictives ; rien dans le dépôt ni dans les logs. |
| La 0.20 gênée | Copie par `.backup` (lecture cohérente) ; rien n'est écrit dans la 0.20 ; aucun changement de code ni de conteneur. |
| Un fichier 0.20 supprimé trop tôt | Seulement après la confirmation de la famille, et après un dernier `check` ; les sauvegardes de nuit de la 0.20 restent jusqu'à son arrêt. |

## Décisions de Thomas (2026-12-14)

1. **Comptes complets dès l'import** : adresse confirmée et consentement santé enregistrés à l'import (Thomas a déjà l'accord des familles). Pas de « répondez OK », pas de lien à cliquer.
2. **Pas de demande de consentement à la première connexion** pour les comptes repris : il est déjà donné.
3. **Pas de verrou dans la 0.20** : vérification à J + 1 à la place.
4. **Tétées « les deux côtés »** : répartition laissée vide.
5. **Notes des températures et des sorties** : non reprises.
6. **Pas de date de fin annoncée** : la 0.20 s'arrête quand les deux familles ont confirmé.
7. **Pas de copie gardée après la bascule** (22 déc.) : fichier 0.20 supprimé après la confirmation de la famille ; sauvegardes de la 0.20 supprimées à son arrêt ; premières fois ni reprises ni gardées.

## Conséquences

- **B-117 (import réel des données de la 0.20)** : FAIT (outil, scripts, procédure ; la bascule des familles viendra avec les apps). La commande décrite ici (`serelina/backend/import-0-20/`), ses tests sur données fictives, la répétition à blanc et la procédure du jour J (copie, import, vérification à J + 1, confirmation, suppression) dans `docs/v1/operations.md`, sans détails de notre instance.
- **B-003 (base de données et migrations)** (`base-de-donnees.md`), **corrigé dans la même PR** : la section « Depuis la 0.20 » selon ce document ; la liste des textes libres.
- **`api.md` et B-103 (comptes et connexion par e-mail)** :
  - un ancien mot de passe de moins de 12 caractères reste accepté à la connexion ; hachages `$2a$` et `$2b$` acceptés et convertis.
- **B-106 (enfants et fonctions)** : une fonction qui crée la fiche adulte d'un parent, réutilisée par l'import ; pas de fiche adulte sans adhésion.
- **B-107 (saisies et minuteurs)** : FAIT. `tags` → `quality` (ordre ci-dessus) ; `sides` vide accepté pour une tétée reprise ; mêmes valeurs que la 0.20 pour la qualité, « après », la consistance, l'intensité et le contenu d'un biberon.
- **B-108 (médicaments)** : FAIT. Fiches sans dose, sans intervalle ni maximum, et noms hors suggestions acceptés ; un nom suggéré ne donne que le nom (21 déc.). Bornes de la v1.0 : intervalle de 15 min à 92 jours (un `intervalHours` hors bornes : fiche « à la demande », signalée dans le compte rendu) ; une seule fiche par nom suggéré ou par nom (l'import en crée déjà une par nom distinct), nom de 100 caractères au plus. Les noms `Paracetamol` et `Ibuprofen` de la 0.20 sont ceux des noms suggérés v1.0.
- **B-011 (adapter le design)** : aucun écran en plus ; quatre points d'affichage des données reprises, dans `design/todo.md` (« vu par B-117 »).
- **B-116 (déploiement de la v1 sur le VPS)** : rien de nouveau pour le réseau (le pod de la bascule porte l'étiquette `serelina/db-client`, comme la migration) ; rien de la 0.20 dans les sauvegardes de la v1.0, à part les données importées.
- **B-114 (administration)** : rien de nouveau dans la carte, mais elle passe **avant le pilote (J4, `plan.md`)** : la suppression d'un compte par l'admin sert au retour arrière et à la reprise d'un import.
- **La 0.20** : aucun changement de code. La bannière (`announcement_fr`, `announcement_en`) est réglée dans ses options ; rien n'est écrit dans ses fichiers.
