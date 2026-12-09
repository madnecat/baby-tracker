# Logs et observabilité

- **Statut** : proposé, en relecture
- **Date** : 2026-12-09
- **Carte** : B-004
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (section « Disponibilité et logs »), `docs/v1/architecture.md` (k3s, sauvegardes par CronJob) et `docs/v1/base-de-donnees.md` (« Aucune donnée dans les logs de PostgreSQL »)

## En bref

- **Des logs JSON**, une ligne par événement, écrits sur la sortie standard des pods. k3s les garde ; un petit collecteur les copie sur le disque du VPS pour qu'ils survivent aux déploiements (à valider, question 1).
- **Un identifiant de corrélation par requête** (`correlationId`), présent sur chaque ligne et renvoyé au client dans l'en-tête `X-Request-Id`.
- **Rien de personnel dans les logs** : ni donnée de santé, ni texte libre, ni prénom, ni e-mail, ni adresse IP, ni jeton, ni message d'exception. Les comptes n'apparaissent que par leur UUID, qui reste une donnée pseudonyme. Ce n'est pas qu'une règle écrite : un test de la CI le vérifie à chaque PR, y compris pour les logs des bibliothèques.
- **Deux sondes de santé**, `/health/live` et `/health/ready`, et les métriques standard au format Prometheus sur `/metrics`. Les trois sont sur un port interne, que le tunnel Cloudflare ne publie pas.
- **Pas de Prometheus ni de Grafana en v1.0.** L'écran « Serveur » de l'administration et des e-mails d'alerte, comme dans la 0.20, suffisent pour un seul VPS.
- **Deux tables et un rôle PostgreSQL à ajouter à B-003**, pour les écrans d'administration dessinés et pour la sauvegarde (voir « À ajouter à B-003 »).
- **Le design n'est plus à jour** sur ce sujet : il supposait SQLite et des sauvegardes par cron sur la machine. Il sera corrigé par la carte B-011.

## Ce qui change par rapport à la 0.20

| | 0.20 | v1.0 |
|---|---|---|
| Format | texte libre, une quarantaine de `console.log` | JSON structuré (Logback et son encodeur JSON) |
| Suivre une requête | impossible | `correlationId` sur chaque ligne |
| Où les lire | le journal de l'add-on dans Home Assistant | `kubectl logs` en direct, fichiers sur le VPS pour l'historique |
| Durée de conservation | tant que l'add-on ne redémarre pas | 30 jours (question 1) |
| Ce qu'on ne journalise jamais | règle suivie à la main (commentaires dans `backups.js`) | règle vérifiée par un test |
| Santé | aucune sonde | `/health/live`, `/health/ready` |
| Alertes | e-mail à l'admin si la sauvegarde échoue, ou si elle n'a pas tourné depuis 48 h ; e-mail mensuel « tout va bien » | les mêmes, plus « l'app ne répond plus » et « le VPS ne répond plus » |

## Le format

Logback, avec l'encodeur JSON de `logstash-logback-encoder`. Une ligne par événement, sur la sortie standard, rien dans des fichiers depuis le pod.

```json
{"ts":"2026-12-09T21:40:12.348Z","level":"INFO","logger":"http","event":"http.request",
 "correlationId":"5b1e…","method":"POST","route":"/api/households/{householdId}/events",
 "status":201,"durationMs":18,"accountId":"9c0d…","version":"1.0.0"}
```

- **`event`** : un code stable (`http.request`, `auth.login.failed`, `admin.account.blocked`…), qui sert à filtrer et à compter. Le texte `message` est facultatif et n'est jamais construit à partir d'une donnée reçue.
- **`route`** : le modèle de la route Ktor (`/api/households/{householdId}/events`), jamais le chemin réel ni la chaîne de requête, qui peut contenir un jeton (lien de confirmation d'e-mail, de mot de passe oublié, d'invitation). Une requête qui ne correspond à aucune route (404) a `"route":"unmatched"`.
- **`accountId`** : l'UUID v4 du compte connecté. C'est une **donnée pseudonyme**, pas une donnée anonyme : l'administration retrouve un compte à partir de son e-mail. Elle permet de suivre le problème signalé par une famille sans écrire son e-mail. Elle sera mentionnée au registre des traitements et dans la politique de confidentialité.
- **`householdId`** : seulement sur les événements de sécurité (accès refusé, invitations, membres), **pas** sur `http.request`. Sinon les logs donneraient, foyer par foyer, l'heure de chaque saisie (les tétées de nuit, par exemple), c'est-à-dire une donnée de santé déduite, gardée après une suppression de compte.
- **`version`** : la version de l'image, pour savoir quel déploiement a écrit la ligne.

### Niveaux

| Niveau | Quand | Exemple |
|---|---|---|
| `ERROR` | il faut agir : une requête a échoué par notre faute, une dépendance est en panne | exception non prévue (réponse 500), base injoignable, e-mail impossible à envoyer |
| `WARN` | anormal mais géré | connexion bloquée par la limitation de débit, requête refusée pour un foyer qui n'est pas le sien, requête de plus de 2 s |
| `INFO` | la vie normale, une ligne par requête et par événement métier utile | `http.request`, connexion réussie, migration jouée |
| `DEBUG` | jamais en prod | détail des étapes, pour le développement en local |

La variable d'environnement `LOG_LEVEL` règle **seulement le logger de l'app**. Les bibliothèques (Ktor, Exposed, Flyway, le pilote PostgreSQL, HikariCP, Netty) restent figées à `WARN` dans le `logback.xml` de prod : en `DEBUG`, Exposed écrit le SQL avec ses valeurs.

### L'identifiant de corrélation

Un *correlation ID* : un UUID tiré au hasard à chaque requête, qui relie toutes les lignes écrites pendant cette requête. Il ne désigne personne et n'est stocké que dans les logs. Ktor le crée avec son plugin CallId (c'est seulement le nom du plugin), et le plugin CallLogging le place dans le contexte des logs sous le nom `correlationId` (`callIdMdc("correlationId")`). Le code qui passe sur un autre thread (les transactions sur `Dispatchers.IO`) emporte ce contexte avec `MDCContext()`, sinon les lignes de la couche données n'auraient pas de `correlationId` ; un test le vérifie. L'identifiant est renvoyé dans l'en-tête `X-Request-Id`. Un `X-Request-Id` envoyé par le client est ignoré : il pourrait servir à injecter du texte dans les logs. L'en-tête `CF-Ray` de Cloudflare est noté aussi, pour recouper avec le tableau de bord Cloudflare.

Les applications n'affichent pas l'identifiant : aucun écran ne le prévoit. Il sert quand Thomas reproduit un problème lui-même ou lit les en-têtes dans les outils du navigateur.

## Ce qu'on journalise

| Quoi | `event` | Champs en plus du socle | Catégorie |
|---|---|---|---|
| Chaque requête API | `http.request` | méthode, route, statut, durée | normale |
| Erreur non prévue | `http.error` | classes des exceptions et lignes de code, code SQLSTATE s'il y en a un ; **jamais** les messages (voir plus bas) | normale |
| Connexion réussie, échouée, bloquée | `auth.login.ok`, `auth.login.failed`, `auth.login.throttled` | raison (`bad_password`, `unknown_account`, `blocked`, `unverified`) ; l'UUID du compte seulement s'il existe | sécurité |
| Déconnexion, session révoquée, mot de passe changé ou réinitialisé | `auth.*` | — | sécurité |
| Accès refusé à un foyer | `authz.denied` | route, UUID du foyer demandé | sécurité |
| Compte créé, e-mail confirmé, compte supprimé | `account.*` | — | sécurité |
| Invitation créée, acceptée, membre retiré, rôle changé | `household.*` | UUID du foyer, des comptes concernés, rôle | sécurité |
| Action d'administration (bloquer, débloquer, supprimer) | `admin.*` | UUID du compte visé, motif choisi dans une liste | sécurité |
| E-mail envoyé ou en échec | `mail.sent`, `mail.failed` | modèle (`verify`, `reset`, `invite`, `alert`), code d'erreur SMTP ; jamais l'adresse | normale |
| Démarrage, arrêt, prêt / pas prêt | `app.*` | version, raison | normale |
| Migration (Job Flyway) | `db.migration.*` | version de départ, d'arrivée, durée, succès ou échec | normale |
| Sauvegarde (CronJob) | `backup.*` | début, fin, taille, durée, succès ou échec | normale |

Les saisies elles-mêmes (une tétée, une couche, une dose) n'ont pas d'événement à elles : la ligne `http.request` suffit, et elle ne dit que la route.

### Les messages d'exception

Le message d'une exception peut contenir une donnée. Le pilote PostgreSQL recopie le détail envoyé par le serveur (« Key (email)=(jeanne@…) already exists »), une erreur de lecture JSON recopie le morceau de corps qu'elle n'a pas compris, et PostgreSQL lui-même écrit `invalid input syntax for type uuid: "<valeur>"`. Une trace de pile ordinaire contient tous ces messages, sur chaque `Caused by:`. Donc :

- **Un convertisseur de trace maison** (`ThrowableHandlingConverter` de Logback) n'écrit que les classes des exceptions et les lignes de code, sans aucun message, pour toute la chaîne.
- **Le pilote PostgreSQL ne recopie pas le détail** : `logServerErrorDetail=false` dans l'URL de connexion.
- **Les entrées sont validées et typées par l'API avant d'arriver au SQL** (un UUID mal formé est refusé par la route, pas par PostgreSQL).
- Le client reçoit le code d'erreur du contrat d'API, jamais un message d'exception.

### Les logs des bibliothèques

Le code de l'app passe par la fonction à liste fermée (plus bas), mais les bibliothèques écrivent aussi :

- **CallLogging de Ktor** écrit par défaut `200 OK: GET - /chemin?requête`, donc les jetons de la chaîne de requête. Son format est remplacé par la ligne `http.request` décrite plus haut.
- **Les exceptions non gérées** sont rattrapées par le gestionnaire d'erreurs de l'app (plugin StatusPages), qui écrit `http.error`, au lieu du message par défaut de Ktor qui contient l'adresse demandée.
- **Exposed, Flyway, le pilote PostgreSQL** : figés à `WARN` (voir « Niveaux »), et couverts par le test canari.

## Ce qu'on ne journalise jamais

- **Les données de santé**, y compris les deux textes libres (nom d'un médicament « Autre… », note d'une poche) et le contenu de `details`.
- **Les prénoms, dates de naissance, e-mails** (même partiellement masqués), **mots de passe**.
- **Les jetons** : cookie de session, en-tête `Authorization`, jetons d'e-mail et d'invitation, clés.
- **Les adresses IP.** La limitation de débit les traite déjà en HMAC dans la base (B-003). Cloudflare garde de son côté ses propres journaux d'accès.
- **Les corps de requête et de réponse, les chaînes de requête, les en-têtes** (même `User-Agent`), **les messages d'exception**.

### Comment on le garantit

1. **Pas de log libre dans le code.** On journalise par une petite fonction de `backend/app` qui n'accepte qu'un code `event` et des champs d'une liste fermée (`route`, `status`, `accountId`…). Un test d'architecture interdit d'utiliser directement SLF4J, Logback ou kotlin-logging ailleurs.
2. **Un test « canari » en CI.** Les tests d'API tournent sur un vrai PostgreSQL (Testcontainers), avec le `logback.xml` de prod. Ils remplissent un foyer fictif avec des valeurs reconnaissables (`CANARI-prenom`, `canari@exemple.test`, une note `CANARI-note`, un jeton connu) et parcourent tous les parcours, erreurs comprises : un e-mail canari en double, un UUID mal formé contenant `CANARI`, un JSON cassé, un lien de confirmation avec jeton. Le test échoue si l'une de ces valeurs apparaît dans les logs capturés.
3. **PostgreSQL réglé pour ne rien recopier** (voir plus bas).

## Les logs de PostgreSQL

Réglages, dans la configuration du pod PostgreSQL :

| Réglage | Valeur | Pourquoi |
|---|---|---|
| `log_statement` | `none` | aucune requête écrite |
| `log_min_error_statement` | `panic` | la requête qui a échoué n'est pas recopiée avec l'erreur, ni ses paramètres |
| `log_error_verbosity` | `terse` | supprime le `DETAIL` du journal du serveur, qui contient les valeurs (« Key (email)=(…) ») |
| `log_min_duration_statement` | `-1` | pas de requêtes lentes avec leurs valeurs |
| `log_connections`, `log_disconnections` | `on` | qui se connecte, y compris l'identifiant de Thomas |

Limite à connaître : `terse` n'enlève pas le message principal, qui peut contenir une valeur (« invalid input syntax for type uuid: "…" »). La promesse est donc « aucun détail ni paramètre dans le journal de PostgreSQL », et ce qui reste est empêché en amont : l'API valide ses entrées avant le SQL.

Pour trouver les requêtes lentes sans écrire de valeur, l'extension `pg_stat_statements` garde les requêtes normalisées (`$1`, `$2` à la place des valeurs) avec leurs durées. Elle est réglée avec `pg_stat_statements.track_utility = off` : sinon la commande qui déclare le foyer de la transaction (le `SET LOCAL` de B-003) pourrait y être gardée avec l'UUID du foyer en clair. On l'interroge à la main, à travers `kubectl port-forward`.

## Où lire les logs, et combien de temps ils restent

Les logs ne sont lisibles que sur le VPS, en SSH. Rien n'est envoyé hors du VPS.

- **En direct** : `kubectl logs -n serelina -l app=serelina-api -f --prefix`, ou `stern` (un outil qui suit tous les pods d'un coup). Pour un Job : `kubectl logs -n serelina job/<nom>`. Après un redémarrage de conteneur : `--previous`.
- **Ce que k3s garde seul** : par conteneur, 5 fichiers de 10 Mo au plus (réglages `containerLogMaxSize` et `containerLogMaxFiles` du kubelet). Ils survivent au redémarrage d'un conteneur, **pas à la suppression du pod**, et chaque déploiement remplace les pods.
- **L'historique** (question 1), deux options :
  - **A · Rien de plus** : on s'en tient à ce que k3s garde. Simple, mais les logs d'avant un déploiement sont perdus, alors que c'est souvent juste après un déploiement qu'on en a besoin.
  - **B · Un collecteur, Vector (proposé)** : un pod par nœud, ~30 Mo de RAM, qui copie toutes les lignes du namespace `serelina` dans un fichier par jour, `/var/log/serelina/AAAA-MM-JJ.jsonl`. Vector ne supprime pas les vieux fichiers : une ligne de cron sur le VPS (`find /var/log/serelina -mtime +30 -delete`) les efface après **30 jours**. On les lit avec `jq` : `jq 'select(.correlationId=="5b1e…")' 2026-12-09.jsonl`. Pour les événements de sécurité : `jq 'select(.event|startswith("auth.") or startswith("admin."))'`.
- **Les logs ne sont pas sauvegardés** avec restic : perdre l'historique des logs n'est pas grave, et ils n'ont rien à faire dans une copie hors du VPS. Après une suppression de compte, l'UUID du compte reste au plus 30 jours dans les logs, puis disparaît.

## Santé

Sur un port interne (`8081`), servi par le même processus mais que ni l'ingress ni le tunnel Cloudflare ne publient. Le routage Ktor vérifie le port (`localPort`) : les mêmes adresses sur le port public répondent 404.

| Sonde | Répond 200 quand | Utilisée par |
|---|---|---|
| `/health/live` | le processus répond. Ne vérifie pas la base : si PostgreSQL tombe, redémarrer les pods ne servirait à rien | `livenessProbe` de k3s : redémarre le pod s'il ne répond plus |
| `/health/ready` | la base répond à `SELECT 1` en moins de 1 s, le schéma est à la version attendue (B-003), et le pod n'est pas en train de s'arrêter | `readinessProbe` : le pod ne reçoit du trafic que s'il est prêt (déploiement sans coupure) |

- `failureThreshold: 3` sur la sonde *ready* : un ralentissement passager de la base ne retire pas les deux pods à la fois (sinon Cloudflare répondrait une erreur 502 au lieu d'une erreur propre de l'API).
- À l'arrêt : une courte pause (`preStop`, 5 s) le temps que k3s retire le pod du trafic, puis le pod finit les requêtes en cours (jusqu'à 20 s) et s'arrête.

## Métriques

Micrometer, au format Prometheus, sur `8081/metrics`. Personne ne les collecte en v1.0 : elles servent à un `curl` en cas de doute, et seront prêtes si un Prometheus arrive un jour. On ne garde que ce que les bibliothèques fournissent déjà :

- **HTTP** (plugin Micrometer de Ktor) : nombre de requêtes et durées, par route et par statut. Réglé avec `distinctNotRegisteredRoutes = false` : les adresses qui ne correspondent à aucune route sont regroupées, sinon chaque adresse inventée (ou contenant un jeton) créerait une série.
- **JVM** : mémoire, ramasse-miettes, threads. **Pool de connexions** (HikariCP) : connexions utilisées, attente.
- **Pas de compteurs métier** (connexions, e-mails) en v1.0 : avec deux pods remis à zéro à chaque déploiement et personne pour les collecter, ils ne seraient lus par personne. Les événements `auth.*` et `mail.*` des logs suffisent.
- **Aucune série par compte ni par foyer.**

## L'écran « Serveur » de l'administration

Il est dessiné (`design/canvas/Tailles-Web.dc.html`, écran 42.4) et en lecture seule. Aucune de ses valeurs ne vient des métriques :

| Ligne de l'écran | D'où vient la valeur |
|---|---|
| Version de l'API | la version de l'image |
| Dernière sauvegarde, et si elle est OK | la dernière ligne de `backup_runs` (nouvelle table, voir plus bas) |
| Taille des sauvegardes | idem, écrite par le CronJob à la fin de la sauvegarde |
| Espace disque libre | idem : le CronJob note l'espace libre du volume chaque nuit. Les pods de l'API ne voient pas le disque du VPS |
| Comptes non confirmés | un comptage dans `accounts` et `email_tokens` |

L'écran 42.5 (comptes) montre un **journal des actions** : bloquer, supprimer, avec la date, le compte et le motif. Il lit la nouvelle table `admin_actions`, et non les logs : les logs ne sont pas faits pour être affichés dans l'app, et ils disparaissent au bout de 30 jours.

Le texte de l'écran 42.4 (« les sauvegardes tournent par cron sur la machine, hors API ») et les numéros courts de l'écran 42.5 (« Compte #0187 », que le modèle de B-003 n'a pas) datent de l'hypothèse SQLite : ils seront revus par la carte B-011.

## Alertes

Comme dans la 0.20, par e-mail à l'adresse admin, et seulement quand il faut agir. Healthchecks.io (offre gratuite) sert de « battement de cœur » : c'est un service passif, qui attend des appels vides et envoie un e-mail quand ils cessent. Il ne reçoit aucune donnée.

| Alerte | Comment |
|---|---|
| Sauvegarde en échec | le CronJob de sauvegarde envoie l'e-mail lui-même, à la première erreur d'une série (comme `backups.js` aujourd'hui). Il a donc les identifiants SMTP dans ses secrets |
| Pas de sauvegarde réussie depuis 48 h | le CronJob appelle un premier check Healthchecks après chaque réussite ; sans appel pendant 48 h, e-mail |
| L'app ne répond plus, ou le VPS est tombé | un petit CronJob k3s, toutes les 5 minutes, appelle l'adresse publique de l'app (donc à travers Cloudflare) ; si elle répond, il appelle un second check Healthchecks. Sans appel pendant 10 minutes, e-mail. Si le VPS entier tombe, plus rien n'appelle : l'alerte part quand même |
| Tout va bien, une fois par mois | l'e-mail mensuel de la 0.20, gardé, envoyé par le CronJob de sauvegarde : s'il ne vient pas, c'est que les alertes elles-mêmes sont cassées |

Pas d'alerte sur le taux d'erreurs ou la mémoire en v1.0 : avec quelques familles, une erreur se voit dans les logs ou par un message d'un parent.

## À ajouter à B-003

- **Un rôle PostgreSQL de sauvegarde.** Avec `FORCE ROW LEVEL SECURITY` (B-003), `pg_dump` échoue sans un rôle qui contourne les règles d'isolation. Il faut donc de toute façon un rôle `serelina_backup` : lecture seule, `BYPASSRLS`, utilisé seulement par le CronJob de sauvegarde et par la sauvegarde d'avant migration. Il reçoit aussi le droit d'ajouter des lignes à `backup_runs`, et rien d'autre en écriture.
- **Deux tables**, pour les écrans d'administration qui sont dessinés mais n'avaient pas de place dans le modèle :

| Table | Colonnes principales | Notes |
|---|---|---|
| `admin_actions` | `id`, `admin_account_id`, `action` (`block`, `unblock`, `delete`), `target_account_id`, `reason` (liste fermée : `abus`, `demande_rgpd`, `autre` ; vide pour un déblocage), `created_at` | Seulement les actions sur les comptes, comme sur l'écran 42.5. Pas de clé étrangère vers `accounts` pour le compte visé : la ligne doit rester après la suppression du compte. Aucun e-mail ni texte libre. |
| `backup_runs` | `id`, `kind` (`nightly`, `pre_migration`), `started_at`, `finished_at`, `status`, `size_bytes`, `disk_free_percent` | Écrite par le rôle de sauvegarde, une ligne par sauvegarde, y compris celle d'avant migration. |

Ces deux tables restent minuscules (quelques lignes par jour au plus) : elles ne sont pas purgées en v1.0. L'API n'a pas de tâche planifiée pour le faire, et ce n'est pas nécessaire.

## Questions pour Thomas

1. **Historique des logs** : option B, un collecteur (Vector) qui garde 30 jours de logs sur le VPS (proposé), ou option A, seulement ce que k3s garde, perdu à chaque déploiement ?
2. **UUID du compte dans les logs** : sur chaque ligne de requête (proposé, pour pouvoir suivre le problème d'une famille), l'UUID du foyer seulement sur les événements de sécurité ; ou aucun identifiant ?
3. **Alertes externes** : d'accord pour Healthchecks.io (gratuit, ne reçoit aucune donnée), ou tout faire depuis le VPS, au risque que les alertes tombent avec lui ?
4. **Les ajouts à B-003** (rôle de sauvegarde, deux tables) : on les écrit dans `base-de-donnees.md` dans cette même PR (proposé), ou dans une PR séparée ?

## Conséquences

- **B-003** : le rôle `serelina_backup`, les tables `admin_actions` et `backup_runs`.
- **B-101 (squelette)** : Logback JSON et le convertisseur de trace, le `correlationId` (plugin CallId) et le contexte des logs, la fonction de log à liste fermée, le test d'architecture, `/health/live`, `/health/ready`, `/metrics` sur le port interne, le test canari sur PostgreSQL.
- **B-116 (déploiement)** : les sondes dans les manifestes, Vector et la purge à 30 jours si l'option B est retenue, les réglages de PostgreSQL, les alertes et le CronJob de surveillance.
- **B-011 (adapter le design)** : l'écran 42.4 (sauvegardes par CronJob k3s, plus par cron sur la machine), les numéros de compte de l'écran 42.5, et les cartes B-101 et B-116 qui parlent encore de Docker Compose.
