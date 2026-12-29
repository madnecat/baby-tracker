# Logs et observabilité

- **Statut** : proposé ; décisions de Thomas du 2026-12-09 intégrées, en relecture
- **Date** : 2026-12-09
- **Carte** : B-004
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (section « Disponibilité et logs »), `docs/v1/architecture.md` (k3s, sauvegardes par CronJob) et `docs/v1/base-de-donnees.md` (« Aucune donnée dans les logs de PostgreSQL »)

## En bref

La v1.0 est un MVP : le minimum pour comprendre une panne, sans rien installer de plus.

- **Des logs JSON**, une ligne par événement, sur la sortie standard des pods, lus avec `kubectl logs`. Pas d'historique : ils disparaissent quand le pod est remplacé.
- **Sur chaque ligne**, un `correlationId` (qui relie les lignes d'une même requête) et l'UUID du compte.
- **Rien de personnel dans les logs** : ni donnée de santé, ni texte libre, ni prénom, ni e-mail, ni adresse IP, ni jeton, ni message d'exception.
- **Deux sondes de santé**, `/health/live` et `/health/ready`, dont k3s a besoin pour déployer sans coupure.
- **Une seule alerte** : un e-mail quand la sauvegarde de la nuit échoue.
- **Après la v1.0** : historique des logs (P-05), surveillance externe (P-06), métriques et outils de diagnostic (P-07), skills Claude Code pour l'exploitation (P-04).
- **Trois ajouts au schéma** (journal des actions admin, état des sauvegardes, compte PostgreSQL de sauvegarde), écrits dans `base-de-donnees.md`.

## Ce qui change par rapport à la 0.20

| | 0.20 | v1.0 |
|---|---|---|
| Format | texte libre, une quarantaine de `console.log` | JSON structuré (Logback et son encodeur JSON) |
| Suivre une requête | impossible | `correlationId` sur chaque ligne |
| Où les lire | aujourd'hui `docker compose logs`, sur le VPS (Docker Compose depuis le passage du 2026-11-29) ; avant, le journal de l'add-on dans Home Assistant | `kubectl logs`, sur le VPS |
| Durée de conservation | 5 fichiers de 10 Mo, tant que le conteneur n'est pas recréé | tant que le pod existe : jusqu'au déploiement suivant, un mois au plus sans déploiement (`renew-logs.sh`) |
| Santé | aucune sonde | `/health/live`, `/health/ready` |
| Alertes | e-mail si la sauvegarde échoue, ou n'a pas tourné depuis 48 h ; e-mail mensuel « tout va bien » | seulement « la sauvegarde a échoué » ; le reste après la v1.0 (P-06) |

## Le format

Logback, avec l'encodeur JSON de `logstash-logback-encoder`. Une ligne par événement, sur la sortie standard.

```json
{"ts":"2026-12-09T21:40:12.348Z","level":"INFO","event":"http.request",
 "correlationId":"5b1e…","method":"POST","route":"/v1/households/{householdId}/events",
 "status":201,"durationMs":18,"accountId":"9c0d…","version":"1.0.0"}
```

- **`event`** : un code stable (`http.request`, `auth.login.failed`, `admin.account.blocked`…), pour filtrer.
- **`correlationId`** : un UUID tiré au hasard à chaque requête, qui relie toutes les lignes écrites pendant cette requête. Il ne désigne personne. Ktor le crée avec son plugin CallId et le renvoie au client dans l'en-tête `X-Request-Id`. Un `X-Request-Id` envoyé par le client est ignoré.
- **`accountId`** : l'UUID du compte connecté, sur chaque ligne (décision de Thomas, 2026-12-09). C'est une donnée pseudonyme : l'admin retrouve le compte à partir de l'e-mail, et le foyer à partir du compte. À mentionner dans la politique de confidentialité.
- **`householdId`** : seulement sur les événements de sécurité (accès refusé, invitations, membres). Sur chaque requête, il donnerait l'heure de chaque saisie d'un foyer (les tétées de nuit, par exemple), donc une donnée de santé déduite.
- **`route`** : le modèle de la route (`/v1/households/{householdId}/events`), jamais le chemin réel ni la chaîne de requête, qui peut contenir un jeton (lien de confirmation, de mot de passe oublié, d'invitation). Une adresse inconnue (404) donne `"route":"unmatched"`.
- **`version`** : la version de l'image.

### Niveaux

| Niveau | Quand |
|---|---|
| `ERROR` | il faut agir : erreur 500, base injoignable, e-mail impossible à envoyer |
| `WARN` | anormal mais géré : connexion bloquée par la limitation, accès refusé à un foyer |
| `INFO` | la vie normale : une ligne par requête, connexions, migrations |
| `DEBUG` | jamais en prod |

`LOG_LEVEL` règle seulement le logger de l'app. Les bibliothèques (Ktor, Exposed, Flyway, le pilote PostgreSQL) restent à `WARN` dans le `logback.xml` de prod : en `DEBUG`, Exposed écrit le SQL avec ses valeurs.

## Ce qu'on journalise

| Quoi | `event` | Champs en plus |
|---|---|---|
| Chaque requête API | `http.request` | méthode, route, statut, durée |
| Erreur non prévue | `http.error` | classes des exceptions et lignes de code, code SQLSTATE ; jamais les messages |
| Connexion réussie, échouée, bloquée ; déconnexion ; mot de passe changé | `auth.login.succeeded`, `auth.login.failed`, `auth.logout`, `auth.logout.others`, `auth.password.changed` (B-103), `auth.password.reset` (B-104) | raison (`bad_password`, `unknown_account`, `blocked`, `unverified`, `too_many_attempts`) ; nombre de sessions fermées (`sessionsEnded`) |
| Accès refusé à un foyer | `authz.denied` (WARN, B-105) | route (sur la ligne `http.request` de la même requête), UUID du foyer demandé (`householdId`, absent si l'adresse n'en contient pas un valable) |
| Compte créé, confirmé, supprimé | `account.created`, `account.verified` (B-103), `account.deleted` (B-113) | — |
| Foyer supprimé avec son dernier parent, foyer exporté | `household.deleted`, `household.exported` (B-113) | UUID du foyer (`householdId`) ; jamais le contenu |
| Invitation, membre retiré | `household.invitation.created`, `household.invitation.revoked`, `household.joined`, `household.member.removed` (B-105) | UUID du foyer (`householdId`) et du compte visé (`targetAccountId`, en plus de `accountId`), rôle (`role`) |
| Enfant supprimé (avec toutes ses saisies) | `household.child.deleted` (B-106) | UUID du foyer (`householdId`) ; jamais le prénom ni les dates |
| Écoute du temps réel tombée (elle recommence seule) | `live.listener.failed` (B-107), en ERROR | la trace (classes et lignes), rien d'autre |
| Revérification des droits d'une connexion du temps réel en échec (base injoignable ; l'app est débranchée en `1013`) | `live.recheck.failed` (B-107), en ERROR | la trace, rien d'autre |
| Action d'administration | `admin.account.blocked`, `admin.account.unblocked`, `admin.account.deleted`, `admin.announcement.published`, `admin.announcement.withdrawn` (B-114) | UUID du compte visé (`targetAccountId`), motif ; jamais l'adresse cherchée ni le texte de l'annonce |
| E-mail envoyé ou en échec | `mail.sent`, `mail.failed` (ERROR) | modèle (`verify`, `reset`, `exists` : les trois seuls e-mails de la v1.0, B-115 ; les invitations passent par un lien ou un QR code), raison (`queue_full`, `shutdown`), langue, durée ; jamais l'adresse, le prénom ni le lien |
| Démarrage, arrêt | `app.*` | version |
| Migration (Job Flyway) | `db.migration.*` | versions, durée, résultat |
| Sauvegarde (CronJob) | `backup.*` | durée, taille, résultat |

Les saisies (tétée, couche, dose) n'ont pas d'événement à elles : la ligne `http.request` suffit, et elle ne dit que la route.

## Ce qu'on ne journalise jamais

- **Les données de santé**, y compris les textes libres (nom d'un médicament « Autre… », note d'une poche, note d'une mesure de croissance, lieu d'une sortie) et le contenu de `details`.
- **Les prénoms, dates de naissance, e-mails, mots de passe.**
- **Les jetons** : cookie de session, `Authorization`, jetons d'e-mail et d'invitation.
- **Les adresses IP.**
- **Les corps de requête, les chaînes de requête, les en-têtes.**
- **Les messages d'exception.** Ils peuvent contenir une donnée : PostgreSQL écrit « Key (email)=(jeanne@…) already exists », une erreur JSON recopie le corps reçu. Donc :
  - un convertisseur de trace maison (`ThrowableHandlingConverter` de Logback) n'écrit que les classes et les lignes de code, pour toute la chaîne des exceptions ;
  - le pilote PostgreSQL ne recopie pas le détail des erreurs (`logServerErrorDetail=false`) ;
  - l'API valide ses entrées avant le SQL (un UUID mal formé est refusé par la route, pas par PostgreSQL).

Pour s'y tenir, le code n'écrit pas de log libre : il passe par une petite fonction qui n'accepte qu'un code `event` et des champs d'une liste fermée. Le format par défaut du plugin CallLogging de Ktor, qui écrit le chemin complet, est remplacé par la ligne `http.request`.

## Les logs de PostgreSQL

| Réglage | Valeur | Pourquoi |
|---|---|---|
| `log_statement` | `none` | aucune requête écrite |
| `log_min_error_statement` | `panic` | la requête qui a échoué n'est pas recopiée avec l'erreur |
| `log_error_verbosity` | `terse` | pas de `DETAIL`, qui contient les valeurs |
| `log_min_duration_statement` | `-1` | pas de requêtes lentes avec leurs valeurs |
| `log_connections`, `log_disconnections` | `on` | qui se connecte, y compris Thomas |

## Où lire les logs

En SSH sur le VPS :

- `kubectl logs -n serelina -l app=serelina-api -f --prefix` pour les deux pods de l'API ;
- `kubectl logs -n serelina job/<nom>` pour une migration ou une sauvegarde ;
- `--previous` après un redémarrage de conteneur ;
- en JSON avec `jq` : `kubectl logs … | jq 'select(.correlationId=="5b1e…")'`.

k3s garde 5 fichiers de 10 Mo par conteneur. Ils survivent au redémarrage d'un conteneur, pas au remplacement du pod : un déploiement efface les logs d'avant (accepté pour la v1.0, collecteur en P-05). k3s ne les efface jamais selon leur âge : sur le VPS, `scripts/renew-logs.sh` remplace chaque mois les conteneurs de l'API, du tunnel et du site, pour tenir les « 90 jours au plus » de la politique de confidentialité (P-30). Ceux de la base tournent seuls en quelques jours. Ils ne sont pas sauvegardés.

## Santé

Sur un port interne (`8081`), que ni l'ingress ni le tunnel Cloudflare ne publient :

| Sonde | Répond 200 quand | Utilisée par |
|---|---|---|
| `/health/live` | le processus répond (sans vérifier la base : si PostgreSQL tombe, redémarrer les pods ne servirait à rien) | k3s redémarre le pod s'il ne répond plus |
| `/health/ready` | la base répond, le schéma est à la version attendue (B-003), le pod n'est pas en train de s'arrêter | k3s n'envoie du trafic qu'aux pods prêts : déploiement sans coupure |

## L'administration

Les écrans dessinés (`design/canvas/Tailles-Web.dc.html`) ne lisent pas les logs, mais la base :

- **« Serveur » (42.4)** : version de l'API ; dernière sauvegarde, sa taille et l'espace disque libre, depuis `backup_runs` ; comptes non confirmés, par un comptage.
- **« Comptes » (42.5)** : le journal des actions, depuis `admin_actions`.

Ces deux tables et le compte PostgreSQL de sauvegarde sont décrits dans `base-de-donnees.md` (ajouts du 2026-12-09). Le texte de l'écran 42.4 (« cron sur la machine ») et les numéros courts de l'écran 42.5 (« Compte #0187 ») datent de l'hypothèse SQLite : B-011 les revoit.

## Alerte

Une seule en v1.0 : **un e-mail à l'adresse admin quand la sauvegarde de la nuit échoue**, envoyé par le CronJob de sauvegarde lui-même, comme `backups.js` dans la 0.20. Si l'app ou le VPS tombe, Thomas le voit en utilisant l'app ou par un message d'un parent. La surveillance externe vient après la v1.0 (P-06).

## Décisions de Thomas (2026-12-09)

1. **Pas d'historique des logs en v1.0** : ce que k3s garde suffit. Collecteur après la v1.0 (P-05).
2. **L'UUID du compte sur chaque ligne** ; celui du foyer seulement sur les événements de sécurité.
3. **Pas de surveillance externe en v1.0** ; seule l'alerte d'échec de sauvegarde reste. Healthchecks.io après la v1.0 (P-06).
4. **Les ajouts au schéma sont écrits dans `base-de-donnees.md`** (B-003), dans la même PR.
5. **v1.0 minimale** : métriques Prometheus, test « canari » automatique, `pg_stat_statements` et réglages fins des sondes passent après la v1.0 (P-07).

## Conséquences

- **B-101 (squelette)** : Logback JSON et le convertisseur de trace, `correlationId`, la fonction de log à liste fermée, `/health/live` et `/health/ready`.
- **B-116 (déploiement)** : les sondes dans les manifestes, les réglages de PostgreSQL, l'e-mail d'échec de la sauvegarde. **Fait** : `operations.md` (sauvegarde : `backup.started`, `backup.succeeded`, `backup.failed` avec l'étape, `backup.restore.*`).
- **B-011 (adapter le design)** : les écrans 42.4 et 42.5, et les cartes B-101 et B-116 qui parlent encore de Docker Compose.
