# Contrat d'API v1

- **Statut** : proposé ; décisions de Thomas du 2026-12-09 intégrées, en relecture
- **Date** : 2026-12-09
- **Carte** : B-006
- **S'appuie sur** : les écrans haute fidélité de `design/canvas/HF-*` (et `Tailles-Web` pour l'administration), `docs/v1/base-de-donnees.md` (B-003), `docs/v1/logs.md` (B-004), `design/decisions.md` (toute la logique métier sur le serveur)

## En bref

- **Une API JSON sous `https://api-serelina.candelaresi.fr/v1`**, la même pour l'app web, Android et iOS.
- **Toute la logique sur le serveur** : prochaine dose, prochain sommeil, résumé de la nuit, frises, moyennes des Tendances, planificateur du congélateur, séries de contractions. Les clients affichent ce que le serveur calcule.
- **Un appel par écran, le plus souvent** : Aujourd'hui, le Journal, les Tendances, le congélateur arrivent chacun en une réponse prête à afficher.
- **Un compte appartient à un seul foyer en v1.0** : aucun écran ne permet de passer d'un foyer à l'autre.
- **Les saisies gardent le modèle générique de la 0.20** : une saisie = un type, un début, une fin facultative, des détails par type.
- **Le client choisit l'identifiant d'une saisie** (UUID) : renvoyer la même saisie deux fois (réseau coupé, double appui) ne crée pas de doublon.
- **Des codes d'erreur stables**, comme `server/src/routes/errorCodes.js` dans la 0.20 : les clients traduisent par code.
- **Du temps réel** : quand un parent note quelque chose, l'écran de l'autre se met à jour tout de suite (WebSocket).
- **Ce document est le contrat lisible** ; dans le code, le contrat est le module Kotlin partagé avec les clients (formats et codes d'erreur), comme prévu dans `design/decisions.md`. **Une description OpenAPI est générée à partir du code du serveur**, avec une page pour voir et tester l'API : jamais écrite à la main, donc toujours à jour.
- **Des écarts entre le design et le modèle de B-003** sont listés à la fin : un petit ajout au schéma, et des éléments de design à revoir en B-011.

## Conventions

### Adresse et versions

- Base : `https://api-serelina.candelaresi.fr/v1`. L'app web est sur `serelina.candelaresi.fr` (même site : les cookies marchent, voir `architecture.md`).
- Dans `v1`, on n'ajoute que des champs et des routes ; on ne renomme ni ne supprime rien, **à partir de la première app publiée** (avant, rien ne dépend du contrat : B-119 a retiré deux routes et trois champs). Les clients ignorent les champs qu'ils ne connaissent pas. Un changement incompatible fera une `v2`.

### Format

- JSON, noms de champs en `camelCase`.
- **Instants** en ISO 8601 UTC (`2026-12-02T13:50:00Z`). **Dates sans heure** en `AAAA-MM-JJ`. **Heures de la journée** en `HH:MM` (plage de nuit).
- **Tout est en UTC** dans l'API et dans la base, et **chaque foyer a son fuseau horaire** (`households.timezone`, par exemple `Europe/London`) (décision de Thomas, 2026-12-09). Le serveur découpe les jours avec le fuseau du foyer : le client n'envoie pas le sien.
- **Le client affiche les heures dans le fuseau du foyer**, que l'API renvoie (`GET /me`, `GET /households/{h}`). Ainsi, les heures affichées et les journées calculées par le serveur sont toujours d'accord, même en voyage. Le fuseau est proposé à la création du foyer à partir de celui du téléphone, et se change dans les réglages du foyer.
- Règles des vues découpées en jours :
  - toutes les séries (Journal, Tendances) sont en **jours calendaires** du fuseau du foyer ; « 7 jours » = les 6 jours précédents et aujourd'hui (partiel) ;
  - un jour de changement d'heure dure 23 h ou 25 h : les totaux du jour sont ceux de ce jour réel ;
  - **une nuit appartient à la date du matin** où elle finit (résumé de la nuit, plus long sommeil de nuit du mois) ;
  - la plage de nuit (« 19:00 → 07:00 ») est une heure locale du fuseau du foyer ;
  - si le fuseau du foyer change, le nouveau s'applique à toutes les données, anciennes comprises.
- **L'heure du serveur fait foi** : chaque réponse d'écran contient `serverNow`, et les clients affichent les chronos à partir de lui, pas de l'horloge du téléphone. Une saisie peut être datée jusqu'à 5 minutes dans le futur (horloges décalées), pas plus.
- **Unités** : le serveur stocke et renvoie en unités métriques (ml, g, mm, dixièmes de °C). La conversion en oz, lb, °F se fait à l'affichage, selon la préférence d'unités du compte (une seule : métrique ou impérial, H6.5, voir les écarts). C'est une mise en forme, pas une règle métier.
- **Identifiants** : UUID v4 partout.
- **Textes affichés** : le serveur renvoie des valeurs, jamais des phrases. « éveillée depuis 1 h 35 » arrive sous la forme `{"awakeSinceMinutes": 95}` ; les accords (« éveillée », « éveillé ») et la langue sont l'affaire du client. Le serveur renvoie le sexe de l'enfant pour ça.

### Authentification

- **Une session = un jeton opaque** (128 bits aléatoires ou plus), stocké haché dans `sessions` (B-003), comme dans la 0.20.
- **Web** : le jeton n'existe que dans un cookie `__Host-session` (`HttpOnly`, `Secure`, `SameSite=Lax`, `Path=/`, sans `Domain`), posé par l'API. Il n'apparaît jamais dans un corps de réponse lisible par le JavaScript de la page.
- **Le cookie** dure 90 jours (`Max-Age`), renvoyé avec la nouvelle durée quand la session est prolongée (au plus une fois par heure).
- **Android et iOS** : le client se déclare (`X-Client: android` ou `ios`) ; la connexion renvoie alors le jeton dans le corps, et le client l'envoie dans `Authorization: Bearer <jeton>`, rangé dans le stockage sécurisé du téléphone. Si `Authorization` est présent, le cookie est ignoré.
- **Protection contre les requêtes forgées** : `SameSite` ne suffit pas, car les autres sous-domaines de `candelaresi.fr` (dont `baby.candelaresi.fr`) sont sur le même site. Donc toute requête autre que `GET`, `HEAD` et `OPTIONS`, y compris la connexion et l'inscription, exige l'en-tête `X-Requested-With: serelina`, que seul le web autorisé par CORS peut envoyer. La règle vaut aussi avec un jeton `Bearer` : les apps envoient l'en-tête, comme le web (`tests.md`). CORS n'autorise qu'une origine exacte, `https://serelina.candelaresi.fr`. Aucun `GET` ne modifie quoi que ce soit.
- **Pas d'expiration courte** (on ne veut pas être déconnecté à 3 h du matin) : une session dure tant qu'elle sert, et expire après 90 jours sans usage. C'est vrai aussi pour le compte de Thomas, admin et parent à la fois : les actions d'administration sont protégées par le mot de passe redemandé à chaque action.
- **Bloquer un compte ou changer son mot de passe ferme ses sessions** immédiatement (sauf celle qui change le mot de passe).
- **Les liens envoyés par e-mail et les invitations** portent le jeton dans le fragment de l'adresse (`https://serelina.candelaresi.fr/invitation#token=…`), qui n'est ni envoyé au serveur web ni écrit dans les journaux de Cloudflare. Les liens d'app (Android App Links, iOS Universal Links) le lisent. Le web envoie `Referrer-Policy: no-referrer`.

### Rôles et accès

| Qui | Peut |
|---|---|
| **Parent** | tout dans son foyer |
| **Aidant** | lire Aujourd'hui des **enfants**, noter pour les enfants, arrêter ou corriger un minuteur d'un enfant, supprimer ses propres saisies, lire le congélateur, décongeler des poches et annuler **sa propre** décongélation (décision de Thomas du 2026-12-21 : un aidant ne tire pas de lait, il n'a pas de stock à gérer ; congeler, modifier et jeter sont aux parents). Rien d'autre : ni Journal, ni Tendances, ni Foyer, ni fiches des parents |
| **Administrateur** | les routes `/admin`, en plus de son propre foyer. Jamais les données d'un autre foyer |

- Toutes les données d'un foyer sont sous `/households/{householdId}/…`. Le serveur vérifie l'adhésion (`memberships`) et déclare le foyer à la base pour la transaction (B-003). Un foyer dont on n'est pas membre répond `404`, pas `403` : on ne confirme pas qu'il existe.
- Un aidant qui appelle une route de parent reçoit `403 FORBIDDEN_ROLE`.
- **Une seule règle pour l'aidant** : sur toutes les routes ouvertes aux aidants, il n'accède qu'aux personnes de type enfant. Une fiche adulte lui répond `404`.
- **`{householdId}` dans l'adresse sert seulement à choisir le foyer** : le serveur vérifie toujours que le compte en est membre (`memberships`) avant de le déclarer à la base. Ce n'est pas « le foyer envoyé par le client » au sens de B-003.

### Erreurs

```json
{ "code": "PASSWORD_TOO_SHORT", "message": "Password must be at least 12 characters", "field": "password" }
```

- `code` : stable, en majuscules, la seule chose que le client interprète. `message` : en anglais, pour un développeur, jamais affiché tel quel. `field` : le champ en cause, s'il y en a un.
- Liste complète en fin de document.

### Temps réel

Le temps réel est dans le MVP (décision de Thomas, 2026-12-09) : c'est l'un des grands avantages d'une vraie app sur la 0.20. Un minuteur démarré, une couche notée, une poche décongelée par un parent apparaissent tout de suite chez l'autre parent et chez l'aidant.

- **Une connexion WebSocket par app ouverte** : `GET /v1/households/{h}/live` (même authentification que le reste ; le web l'ouvre avec son cookie, les apps avec leur jeton).
- **Origine vérifiée** : `X-Requested-With` ne protège pas ce `GET`. Avec un cookie, le serveur refuse toute origine autre que `https://serelina.candelaresi.fr`, et une connexion sans en-tête `Origin`. Les apps (jeton `Bearer`) ne sont pas concernées.
- **Connexion fermée** à la déconnexion, au blocage du compte et quand le membre est retiré du foyer. L'app se reconnecte alors avec ses nouveaux droits.
- **Le serveur n'envoie que des avis de changement, jamais de données** : `{"kind": "event", "personId": "…", "id": "…"}`, `{"kind": "freezer"}`, `{"kind": "household"}`, `{"kind": "medication", "personId": "…"}`, `{"kind": "growth", "personId": "…"}` (parents seulement, B-109). Le client recharge l'écran concerné avec les appels habituels. Un seul chemin pour les données, donc rien à recalculer côté client, et un aidant ne reçoit que les avis sur les enfants.
- **Deux pods** : un changement fait sur un pod doit prévenir les téléphones branchés sur l'autre. PostgreSQL le fait déjà (`LISTEN` / `NOTIFY`) : pas de nouveau service à installer.
- **Coupure** : le client se reconnecte tout seul et recharge l'écran affiché, au cas où il aurait manqué un avis.
- **Fait en B-107** : un avis par message texte JSON (`LiveNotice` du contrat). **Le premier message est `{"kind":"ready"}`** : la connexion reçoit les avis à partir de là, et c'est à ce message (pas à l'ouverture) que l'app charge ou recharge son écran, pour ne rien manquer entre les deux. Les refus arrivent avant l'ouverture, en HTTP : `401`, `404` (pas membre), `403 ORIGIN_NOT_ALLOWED` (avec le cookie, une origine autre que le site de Serelina ou absente ; CORS refuse aussi une autre origine), `503 SERVICE_UNAVAILABLE` (la copie de l'API n'écoute pas encore la base : l'app réessaie). Un `GET` qui ne demande pas de WebSocket répond `400`. Fermetures : `1008` quand les droits ont changé (déconnexion, « Me déconnecter de mes autres appareils », changement de mot de passe, membre retiré, compte bloqué) : l'app se reconnecte, et la réponse HTTP dit pourquoi, ou `401` si la session n'existe plus ; `1013` quand des avis ont pu être perdus (la copie de l'API a perdu la base un moment, ou l'app ne lit pas assez vite) : l'app se reconnecte et recharge. Les droits sont aussi revérifiés au moins chaque minute (session expirée). Ping toutes les 30 s. Avis `household` (l'app recharge `GET /me` ou l'écran Foyer) : enfant ajouté, modifié, né ou supprimé, fonction changée, invitation créée ou annulée, membre arrivé, membre retiré ; un aidant ne reçoit pas ceux qui ne regardent que les parents (invitations, membres, fonctions d'une fiche adulte). `medication` (B-108) : fiche ajoutée, modifiée ou retirée, prise notée, corrigée ou supprimée. `growth` (B-109, parents seulement) : mesure de croissance ajoutée, corrigée ou supprimée. `freezer` (B-110, parents et aidant) : poche congelée, modifiée, jetée, décongelée ou remise.
- **Plafond (B-114)** : 20 connexions ouvertes par compte et par copie de l'API ; au-delà, `429 TOO_MANY_ATTEMPTS` avant l'ouverture. Un onglet ou un téléphone en ouvre une.
- **App en arrière-plan** : pas de temps réel ni de notification (la v1.0 n'a pas de notifications). L'app recharge en revenant au premier plan.

## Les appels, par domaine

Abréviations : `{h}` = `householdId`, `{p}` = `personId`. **P** = parents seulement, **P+A** = parents et aidants (pour les enfants), **—** = sans être connecté.

### Compte et connexion

| Appel | Accès | Rôle |
|---|---|---|
| `POST /auth/signup` | — | `displayName`, `email`, `password`, `language`, `healthConsent: true`, `termsAccepted: true`, `invitationToken` (facultatif, **B-105**), `consentVersion` (facultatif, **P-30** : la version des textes acceptés, une date `AAAA-MM-JJ`, gardée avec le compte et rendue par l'export ; absente avant l'app 0.38.0). Envoie le lien de confirmation (24 h). Répond toujours `202`, pour ne pas révéler quelles adresses sont inscrites : si l'adresse a un compte **confirmé**, elle reçoit un e-mail « vous avez déjà un compte » ; si elle a un compte **non confirmé**, la nouvelle inscription remplace le prénom et le mot de passe et annule les anciens liens (personne ne peut bloquer une adresse en l'inscrivant sans la confirmer). Un e-mail de confirmation par minute et par adresse au plus, que le compte existe ou non, et 20 inscriptions ou renvois par adresse IP et par heure (`TOO_MANY_ATTEMPTS`, B-103). **Le foyer n'est pas créé ici** mais à la confirmation (B-103, voir la ligne suivante). |
| `POST /auth/verify-email` | — | `token`, `timezone` (fuseau IANA du téléphone ou du navigateur, ajouté par B-103), `password` (celui de l'inscription, ajouté par P-16 : le lien prouve la boîte, pas qui a choisi le mot de passe). L'app l'envoie seule si elle l'a encore en mémoire, sinon elle le demande. Absent : `VALIDATION_FAILED` sur `password` ; faux : `INVALID_CREDENTIALS`, compté comme une connexion ratée ; dans les deux cas le lien sert encore. Confirme l'adresse, **crée le foyer** (avec ce fuseau) et la fiche adulte du parent, accepte l'invitation éventuelle (B-105), **ouvre la session** (le lien ouvre directement l'app, H7.2 bis). Réponse : comme `POST /auth/login`. |
| `POST /auth/verify-email/resend` | — | `email`. Répond toujours `202`. Une fois par minute au plus. |
| `POST /auth/login` | — | `email`, `password`. Répond `{token, me}` : `me` est la réponse de `GET /me`, `token` n'est là que pour une app (`X-Client`), le web reçoit le cookie. Limitation des tentatives (`login_attempts`) : 10 mots de passe faux par adresse IP en 15 minutes (en IPv6, par préfixe /64), comme la 0.20, sans blocage par compte. `EMAIL_NOT_VERIFIED` et `ACCOUNT_BLOCKED` ne sortent qu'après un mot de passe correct. |
| `POST /auth/logout` | connecté | Ferme cette session. |
| `POST /auth/logout-others` | connecté | Ferme toutes les autres sessions du compte (« Me déconnecter de mes autres appareils »). |
| `POST /auth/password-reset` | — | `email`. Répond toujours `202` ; envoie le lien (1 h, usage unique) si le compte existe. Un e-mail par minute au plus par adresse (pas de bombardement d'une boîte) : une demande de plus dans la minute répond aussi `202`, sans e-mail. Seule la limite par adresse IP (20 e-mails par heure) répond `TOO_MANY_ATTEMPTS`. Même travail que le compte existe ou non (un jeton est tiré et haché dans les deux cas). |
| `POST /auth/password-reset/inspect` | — | `token`. Répond l'adresse (« Pour parent@example.test », H7.13), ou `TOKEN_INVALID` (H7.15), sans utiliser le lien. Le jeton passe dans le corps, jamais dans l'adresse. 20 liens faux par adresse IP en 15 minutes au plus (avec `confirm`). |
| `POST /auth/password-reset/confirm` | — | `token`, `newPassword`, `timezone`. Change le mot de passe, ferme toutes les sessions du compte, marque l'adresse comme confirmée (le lien l'a prouvée ; si elle ne l'était pas, le foyer est créé avec `timezone`, comme à la confirmation), **ouvre une session** pour cet appareil (H7.14). Un compte bloqué : `ACCOUNT_BLOCKED`. |
| `GET /me` | connecté | Le compte : `displayName`, `email`, `language`, `units`, `theme`, `healthConsentAt`, `isAdmin`, et son foyer (`id`, `timezone`, `role`) avec **les personnes que ce compte peut voir** (seulement les enfants pour un aidant). C'est le premier appel de l'app, et celui qui donne la liste de « Changer de personne ». Une fiche adulte porte l'`accountId` du parent à qui elle est (« vous » si c'est le compte connecté) ; la fiche d'un parent retiré reste avec ses saisies mais sans `accountId`, et « Changer de personne » (H5.7) ne la montre pas (B-105). |
| `PATCH /me` | connecté | `displayName`, `language` (`fr`, `en`), `units` (`metric` ou `imperial`), `theme` (`light`, `dark`, ou `auto` pour suivre le téléphone : `theme` est alors absent des réponses). Un champ absent ne change pas. Répond comme `GET /me`. Fait en B-113. |
| `POST /me/password` | connecté | `currentPassword`, `newPassword` (décision de Thomas du 2026-12-14 : le mot de passe actuel puis le nouveau, avec un bouton « Afficher »). Ferme les autres sessions. 5 mots de passe actuels faux par compte en 15 minutes au plus. Fait en B-103. |
| `POST /me/delete` | connecté | `password` (faux : `CURRENT_PASSWORD_WRONG` ; même compteur que `POST /me/password`). Suppression immédiate et définitive. Si c'était le dernier parent du foyer, tout le foyer part avec (B-003). Le retrait du consentement santé passe par ici, après l'export (B-003). Répond `204`, efface le cookie. Fait en B-113 (détail plus bas). |

« Modifier l'adresse » sur l'écran de confirmation (H7.2 bis) ramène au formulaire : une nouvelle inscription avec la bonne adresse. Le compte non confirmé de l'ancienne adresse est supprimé quand son lien expire (à la prochaine inscription, sans tâche planifiée ; il n'a pas encore de foyer).

**Fait en B-103 (comptes et connexion par e-mail)** : inscription, confirmation, renvoi du lien, connexion, déconnexion, « Me déconnecter de mes autres appareils », `GET /me`, `POST /me/password`. **Fait en B-104 (mot de passe oublié)** : les trois routes `password-reset`. **Fait en B-105** : `invitationToken` et l'acceptation d'invitation (section suivante). **Fait en B-114** : le blocage par l'admin (« Administration »). Un mot de passe de plus de 1 024 caractères est refusé avec `VALIDATION_FAILED`. Les comptes repris de la 0.20 ne sont pas concernés : ils sont créés confirmés, avec leur consentement santé (`migration-0.20.md`).

**Fait en B-113** (réglages du compte, suppression) : quand le prénom change, la fiche adulte du parent le suit, et l'autre parent est prévenu en temps réel. Ce que `POST /me/delete` efface :

| Situation | Ce qui part | Ce qui reste |
|---|---|---|
| Il reste un parent | le compte, ses sessions, ses préférences, ses invitations en attente (annulées), **toutes ses fiches adultes avec leurs contractions, médicaments et températures** (décisions de Thomas du 2026-12-21) | le foyer ; ses saisies pour les autres personnes, sans auteur (« ancien membre ») |
| C'était le dernier parent | le compte et tout le foyer | rien. Chaque aidant garde son compte et retrouve un foyer vide à lui, au même fuseau, comme un membre retiré |
| Un aidant | le compte, ses sessions, ses préférences | le foyer, ses saisies sans auteur |

« Toutes ses fiches » : aussi celle laissée dans un foyer qu'il a quitté, et celle d'avant s'il a été retiré puis réinvité (`persons.account_id`, migration V007). Ces foyers ne reçoivent pas d'avis en temps réel : ils voient le changement au prochain chargement. Les sauvegardes gardent les données supprimées jusqu'à leur propre expiration (`base-de-donnees.md`).


### Foyer, membres, invitations

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}` | P | Fuseau, plage de nuit (`nightStart`, `nightEnd`, `HH:MM`), personnes (enfants et fiches adultes, comme dans `GET /me`, avec l'`accountId` d'une fiche de parent ; chacune avec ses fonctions à la carte activées, `features`, B-106), membres (`accountId`, `displayName`, `role`, `joinedAt` pour « membre depuis le 14 oct. », `entryCount` : nombre de saisies de la table `events`, « 126 saisies », H5.5), invitations en attente (`id`, `role`, `createdAt`, `expiresAt`). Fait en B-105. |
| `PATCH /households/{h}` | P | `timezone` (fuseau IANA), `nightStart`, `nightEnd` (`HH:MM`, pas de 30 min ; les deux heures diffèrent, une plage de jour est permise). Un champ absent ne change pas. Le fuseau vaut pour toutes les données, anciennes comprises. Répond comme `GET /households/{h}`. Fait en B-113. |
| `DELETE /households/{h}/members/{accountId}` | P | Retire le membre (un parent peut se retirer lui-même). Ses saisies et sa fiche adulte restent (`entered_by`). Refusé pour le dernier parent (`LAST_PARENT`). **Le rôle d'un membre ne change jamais** (décision de Thomas du 2026-12-22, B-119 ; le `PATCH` de B-105 est retiré) : une erreur se corrige en retirant la personne puis en la réinvitant, sauf pour le seul parent du foyer. Si elle a noté quelque chose dans son nouveau foyer entre-temps (même une poche jetée ou un médicament retiré), l'invitation répond `ALREADY_IN_HOUSEHOLD` : réinviter tout de suite. **La personne retirée retrouve un foyer vide à elle**, au fuseau du foyer qu'elle quitte (décision de Thomas du 2026-12-20) : l'app a toujours un foyer à afficher. Répond `204`. Fait en B-105. |
| `POST /households/{h}/invitations` | P | `role`. Répond `201` : `id`, `url` (`https://serelina.candelaresi.fr/invitation#token=…`, à mettre dans le QR code ou à partager ; le jeton n'est montré qu'ici), `role`, `expiresAt` (7 jours). H5.2 et H7.6 montrent le QR code dès l'ouverture, sous les pastilles du rôle : l'app crée l'invitation à l'affichage, et quand le rôle change, annule la précédente (`DELETE`) avant d'en créer une autre ; sinon H5.1 listerait une invitation en attente par appui. Fait en B-105. |
| `DELETE /households/{h}/invitations/{id}` | P | Annule une invitation en attente (`204`). Une invitation déjà utilisée, annulée ou expirée : `404`. Fait en B-105. |
| `POST /invitations/inspect` | — | `token`. Répond `inviterName` (le prénom de qui invite, absent si son compte a été supprimé), `childrenNames` (pour « le foyer de Léa »), `role` et `expiresAt` (« Lien valable 7 jours », H7.8). Toute invitation utilisée, annulée, expirée ou inconnue répond le même `INVITATION_INVALID`. 20 liens faux par adresse IP en 15 minutes (avec `accept`), comme `password-reset/inspect`. Le prénom de l'enfant est donc visible par qui a le lien : c'est ce que montre l'écran. Fait en B-105. |
| `POST /invitations/accept` | connecté | `token`. Ajoute le compte au foyer avec le rôle de l'invitation (un parent reçoit sa fiche adulte). Usage unique, garanti par la base (B-003). Un compte n'a qu'un foyer en v1.0 : si son foyer actuel est vide (seulement sa fiche adulte : aucun enfant, autre membre, saisie, médicament, mesure ni poche ; une invitation qu'il a envoyée ne compte pas), il est supprimé avec ses invitations en attente, dont le lien ne marche plus (décision de Thomas du 2026-12-20) ; sinon, `ALREADY_IN_HOUSEHOLD`. Déjà membre : `ALREADY_MEMBER`. Répond comme `GET /me`. Fait en B-105. |

**Créer son compte depuis une invitation** (H7.8, B-105) : `POST /auth/signup` avec `invitationToken`. Le compte garde le hachage du lien (`accounts.pending_invitation_hash`, migration V004) ; c'est la **confirmation de l'adresse** (`verify-email`) qui fait rejoindre le foyer avec le rôle annoncé, au lieu d'en créer un. Si l'invitation n'est plus valable à ce moment-là (annulée, expirée, utilisée), le compte reçoit son propre foyer, comme une inscription ordinaire : l'app le voit dans `me.household.role` et `me.household.id`. Si la même adresse, encore non confirmée, est inscrite plusieurs fois, l'invitation n'est gardée que si toutes ces inscriptions portent la même ; `password-reset/confirm` confirme l'adresse sans utiliser l'invitation (P-16, remplace la règle du 2026-12-20). Dans ces deux cas, le compte reçoit son propre foyer. Une autre invitation s'accepte une fois connecté (`POST /invitations/accept`).

### Personnes et fonctions à la carte

| Appel | Accès | Rôle |
|---|---|---|
| `POST /households/{h}/persons` | P | Un enfant : `displayName` (facultatif si à venir), `birthDate` **ou** `dueDate` (jamais les deux), `sex` (`unspecified` par défaut), `growthReference` (facultatif). Les fonctions essentielles sont activées d'office, pour un enfant né comme à venir (`breastfeeding`, `bottle`, `diapers`, `sleep`, `medication_temperature` : tétée, biberon, couches, sommeil, médicaments et température). Répond `201` et l'enfant. Fait en B-106. |
| `PATCH /households/{h}/persons/{p}` | P | `displayName`, `birthDate` (enfant né), `dueDate` (enfant à venir), `sex`, `growthReference` (voir les écarts). Un champ absent ne change pas ; `displayName: ""` efface le prénom d'un enfant à venir ; `growthReference` est gardée si le sexe change (« demandée une seule fois », H4.7). Une fiche adulte répond `404`. Fait en B-106. |
| `POST /households/{h}/persons/{p}/birth` | P | Le jour J (H7.10) : `birthDate` (la date seule), `displayName` (obligatoire s'il n'y en a pas encore), `sex` (facultatif). Enregistre la naissance (la date prévue est gardée ; elle ne sert à rien en v1.0), active les essentiels de l'enfant **sauf ceux déjà choisis avant** (un « pas de tétée » décidé pendant la grossesse est gardé), et masque « Grossesse et contractions » des fiches adultes s'il ne reste plus d'enfant à venir (l'historique reste). Déjà né : `ALREADY_BORN`. Fait en B-106. |
| `DELETE /households/{h}/persons/{p}` | P | Supprime un enfant et toutes ses saisies (confirmation côté client, B-003). Une fiche adulte ne se supprime pas ici (`404`). Fait en B-106. |
| `PUT /households/{h}/persons/{p}/features/{feature}` | P | `enabled`. Désactiver cache sans effacer. Un enfant : toutes les fonctions sauf `contractions` ; une fiche adulte : `medication_temperature` et `contractions` (sinon `400`, champ `feature`). Fonction inconnue : `404`. Répond la personne. Fait en B-106. |
| `GET /households/{h}/display-preferences` | P+A | Ce que ce compte affiche : personne affichée, cartes d'Aujourd'hui (ordre automatique ou fixe, masquées), graphiques des Tendances, suggestions écartées. Fait en B-112. |
| `PATCH /households/{h}/display-preferences` | P+A | Les mêmes champs ; un champ absent ne change pas, un champ présent remplace le sien en entier. Répond toutes les préférences. `PUT` en B-112, `PATCH` depuis C-205. |

**Fait en B-112** (préférences d'affichage) : `displayedPersonId` (une personne du foyer ; un enfant pour l'aidant, sinon `400`), `todayCards` (`mode` : `auto` ou `fixed`, `order` et `hidden` : seulement les cartes de « Modifier les cartes », `nightSummary`, `nextSleep`, `last24h`, `lastTimes`, `upcoming` ; les autres restent à leur place et ne se masquent pas, `400`), `trendCharts` (valables pour toutes les personnes du compte ; si aucun ne sert à une personne, ses graphiques par défaut, décision de Thomas du 21 déc. ; absent = les graphiques par défaut : sommeil, nuit et siestes, repas, couches, selon les fonctions activées, H4.1 ; une personne qui n'en a aucun, comme une fiche adulte, voit ce qu'elle a, la température ; `growth` se place et se range comme les autres, H4.5), `dismissedSuggestions` (`night_and_naps`). `trendCharts` vide : ceux par défaut. Chaque compte a les siennes, rangées par foyer (`display_preferences`, V002) ; elles ne changent rien pour les autres membres.

**Enfants et fonctions** (B-106) : chaque personne de `GET /me`, `GET /households/{h}` et des réponses ci-dessus a la même forme : `id`, `kind`, `displayName` (absent pour un enfant à venir sans prénom ; le libellé affiché est à dessiner, B-011), `sex`, `birthDate`, `dueDate`, `accountId` (fiche adulte), `growthReference`, et `features`, les fonctions activées (un aidant voit celles des enfants, pour le +). Les dates d'un enfant se jugent dans le fuseau du foyer : une naissance jamais dans le futur ; une date prévue choisie (création, modification) entre 6 semaines avant et 10 mois après aujourd'hui (une date déjà enregistrée n'est pas rejugée : un bébé en retard se renomme toujours). Un prénom n'a jamais de caractère de contrôle. Une fiche adulte naît avec `medication_temperature` activée (décision de Thomas du 2026-12-20) ; `contractions` s'active à la main (« Fonctions d'un parent »), à proposer quand un enfant à venir est ajouté. Le prénom d'un enfant à venir sans prénom n'apparaît pas dans `childrenNames` de l'invitation.

### Aujourd'hui

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/persons/{p}/today` | P+A | **Tout l'écran en une réponse**, cartes déjà triées. Fait en B-112. |

Réponse :

- `serverNow`, et `mode` : `day` ou `night` (pendant la plage de nuit, H1.5).
- `cards` : la liste ordonnée des cartes à afficher. Chaque carte a un `kind` et ses valeurs :
  - `timers` : les minuteurs en cours (deux au plus), avec la saisie et l'heure de début ;
  - `fever` : dernière mesure, son heure, dernière dose de médicament (seulement s'il y a une mesure récente, règle en B-112) ;
  - `birth` : un enfant « à venir » (H7.10) ;
  - `nightSummary` : sommeil total, réveils, plus long sommeil, compteurs (le matin, après la plage de nuit ; absent tant que rien n'a jamais été noté) ;
  - `nextSleep` : heure estimée et temps d'éveil (logique de la 0.20, portée sur le serveur) ; `state` `awake`, `asleep`, `overdue` ou `unknown` (pas assez de sommeils : « Une estimation apparaît après quelques sommeils notés », H1.7) ;
  - `last24h` : les segments de la frise par type, les compteurs, les deux dernières saisies (trois sur une fiche adulte) ;
  - `lastTimes` : dernière tétée (et son côté), dernier biberon, dernière couche, dernier réveil (`wokeAt`), médicaments une fois par jour pas encore donnés (« Vitamine D · à donner ») ;
  - `upcoming` : prochaines doses possibles, sur la fiche d'un enfant (sur une fiche adulte, la carte `medications` les montre déjà, H1.14) ;
  - `freezerExpiring` : les poches au congélateur qui périment dans 7 jours ou moins (`daysLeft` ≤ 7, comme `summary.expiringSoonCount`), chacune avec `reference`, `quantityMl`, `expiresOn` et `daysLeft` : H1.13 écrit « n°4 (90 ml) jeudi » ; seulement s'il y a au moins une poche ;
  - `suggestion` : une fonction à proposer, une seule fois (H1.6) ;
  - `contractionsLastHour` (avec `seriesGaps`, les écarts de la série en cours : « écart 11 → 5 min », C-211), `medications` : sur la fiche d'un adulte (H8.1, H1.14) ;
  - `firstDay`, `noChild` : les états vides.
- `night` : en mode nuit, le dernier repas (tétée ou biberon, le plus récent, décision de Thomas du 21 déc.), le côté suggéré (après une tétée), la nuit en une ligne.
- `quickEntry` : pour le +, les saisies activées pour cette personne et leur valeur probable : côté suggéré, volume du dernier biberon, temps d'éveil, dose due, dernière température, quantité de la dernière poche, numéro de la prochaine poche.

L'ordre automatique suit la plage de nuit ; minuteur et fièvre sont toujours en tête. Pour un aidant, la réponse ne contient que les cartes de son mode (H5.8, qui fait foi sur H1.11 : prochain sommeil, dernières fois, frise des 24 h) et la carte Congélateur (`bagCount`, `totalMl` : « 7 poches · 820 ml »), seulement s'il y a une poche au congélateur, ou une décongélation qu'il peut encore annuler (`bagCount` vaut alors 0 s'il a pris la dernière poche ; B-119). Elle reste là pendant la plage de nuit : c'est la seule entrée de l'aidant, et il décongèle nuit et jour (décision de Thomas du 22 déc.).

**Fait en B-112** : `cards` est la **liste ordonnée des codes** des cartes présentes ; chaque carte présente a son champ du même nom (`timers`, `fever`, `nightSummary`…), plus simple à lire en Kotlin qu'une liste d'objets à `kind` (écart avec la liste ci-dessus, même contenu). **Mode nuit** (décision de Thomas du 21 déc.) : pendant la plage de nuit, pour un enfant né, l'écran ne montre que le bloc de nuit (`night`) et les minuteurs en cours ; `cards` ne contient que `timers` (et `firstDay` pour un enfant sans aucune saisie, et `freezer` pour un aidant), les autres cartes reviennent à la fin de la plage. `moment` (`morning`, `day`, `night`) règle l'ordre automatique : le matin (moins de 5 h après la fin de la plage de nuit) le résumé de la nuit vient en tête ; la nuit, les dernières fois. Ordre fixe : les rappels (contractions, médicaments, congélateur) restent juste après la tête, puis l'ordre choisi, puis les autres. **Fièvre** : une température notée depuis moins de 6 h, **sans seuil** (aucun verdict médical, `design/decisions.md`), avec la dernière prise de médicament des 24 h. **Résumé de la nuit** : la dernière nuit finie (plage du foyer, la nuit appartient au matin), sommeil coupé aux bornes, réveils = sommeils − 1. **Prochain sommeil** : la logique de la 0.20 (`sleep.js`, `sleepGuidance.js`) portée sans refonte dans `domain/sleep`, vérifiée sur 45 cas figés produits par la 0.20 (`serelina/tools/sleep-golden`) ; jamais de compte à rebours négatif (`overdue`). **Dernières 24 h** : la frise glissante, 2 dernières saisies (3 sur une fiche adulte), et `medicationNames` : le nom des médicaments donnés dans ces saisies, même retirés depuis (C-205). **Côté suggéré** : règle de la 0.20 (un côté → l'autre ; les deux → l'autre que le premier), plus de suggestion 12 h après la fin de la tétée. **À venir** : la prochaine prise possible de chaque médicament à délai. **Suggestion** « Nuit et siestes » : enfant né, sommeil activé, phase 2 ou plus, pas encore écartée (`dismissedSuggestions`) ; « Activer » = `PUT …/features/night_and_naps`. **Aidant** : une fiche adulte répond `404` ; ni fièvre adulte, ni suggestion, ni résumé de la nuit, ni « À venir », ni numéro de poche dans `quickEntry` ; la frise des 24 h, oui (H5.8). **Fiche adulte** (H1.14) : `medications` (chaque fiche avec son `state` : « possible à 19:50 », « pris à 13:50 ») et `last24h`, sans `upcoming` en double. Tout est recalculé à chaque lecture, à partir des saisies des 23 derniers jours.

**D'où vient chaque texte d'Aujourd'hui** : H1.1 « hier 19 h → 7 h · 9 h 10 de sommeil · 3 réveils · plus long : 4 h 05 · 5 repas · 2 couches · 1 médicament » : `nightSummary` (`from`, `to`, `sleepMinutes`, `wakings`, `longestSleepMinutes`, `feeds`, `diapers`, `medications`) ; « vers 9 h 15 · éveillée depuis 40 min » : `nextSleep.point` et `lastWakeAt` (« réveillée à 13:50 » en H5.8 : le même `lastWakeAt`) ; « Tétée droite · il y a 40 min », « Couche il y a 1 h 10 », « Vitamine D à donner » : `lastTimes` (`breastfeeding` et `breastfeedingSide`, `diaper`, `medicationsDue`), « il y a » compté par l'app depuis `serverNow`. H1.2 « 8 repas · 6 couches · 13 h 20 sommeil » et « 12:40 · Couche pipi » : `last24h` (`feeds`, `diapers`, `sleepMinutes`, `latest`), la frise : `last24h.from` → `serverNow` et `segments` ; « Paracétamol possible à 19:50 » : `upcoming`. H1.3 « 38,1 °C · il y a 2 h · paracétamol à 13:50 » : `fever` (`tenthsC`, `measuredAt`, `lastDose`) ; la phrase de repère et son numéro sont des textes de l'app. H1.5 « Dernière tétée il y a 2 h 40 · gauche · 14 min », « Prochaine : droite suggérée », « Cette nuit 2 réveils · 5 h de sommeil » : `night` (`lastFeed`, `lastFeedSide`, `suggestedSide`, `tonight`). H1.6 « (19 h → 7 h) » : `suggestion.nightStart`, `nightEnd`. H1.11 et H5.8 « 7 poches · 820 ml » : `freezer` (`bagCount`, `totalMl`). H1.13 « n°4 (90 ml) jeudi » : `freezerExpiring`. H1.14 « Paracétamol possible à 19:50 · pris à 13:50 · 1 g » : `medications` (`state.nextPossibleAt`, `state.lastGivenAt`, la dose de la fiche : une prise notée avec une autre dose n'a pas la sienne ici, seulement dans le Journal) ; « 2 médicaments · 1 température » : `last24h.medications`, `temperatures`.

### Saisies et minuteurs

| Appel | Accès | Rôle |
|---|---|---|
| `PUT /households/{h}/events/{eventId}` | P+A | **Crée** une saisie avec l'identifiant choisi par le client. Si cet identifiant existe déjà dans le foyer, répond `200` avec l'état actuel de la saisie, sans rien changer (renvoi après une coupure réseau, double appui) ; conflit seulement si la personne ou le type diffère. Corps : `personId`, `type`, `startedAt`, `endedAt` (vide = minuteur en cours), `medicationId`, `details`. |
| `POST /households/{h}/events/{eventId}/timer` | P+A | Une action sur un minuteur en cours : `{"action": "pause" \| "resume" \| "switchSide" \| "stop", "at": "…", "side": "left" \| "right"}`. Le serveur en déduit les pauses et le temps de chaque côté : deux téléphones qui agissent sur le même minuteur ne s'écrasent pas. |
| `PATCH /households/{h}/events/{eventId}` | P+A | Change les heures ou des champs de `details` (les champs envoyés remplacent les anciens, les autres restent) : qualité après une tétée (H2.6), intensité d'une contraction (H8.3), correction des heures sur la frise (H2.11). |
| `DELETE /households/{h}/events/{eventId}` | P+A | Supprime. Un aidant ne supprime que ses propres saisies. « Annuler » côté client renvoie la même saisie avec `PUT` : un renvoi après suppression recrée donc la saisie, et c'est voulu. |

Règles vérifiées par le serveur (B-107) : type activé pour la personne, deux minuteurs au plus par personne et une seule tétée en cours par personne, fin après le début, pas plus de 5 minutes dans le futur, `details` valides pour le type (liste dans B-003). Une prise de médicament prend la dose et l'unité de la fiche, sauf si la feuille les a changées (H2.14) ; elles sont copiées dans la saisie pour que l'historique ne change pas si la fiche change.

**Fait en B-107** (précisions de l'écriture) :

- **Réponse** : la saisie (`id`, `personId`, `type`, `startedAt`, `endedAt`, `medicationId`, `details`, `enteredBy` = « qui a saisi », vide pour un ancien membre, `createdAt`, `updatedAt`) ; `201` à la création, `200` pour un renvoi, `PATCH` et action de minuteur. `DELETE` : `204`, puis `404` (déjà supprimée).
- **Types qui durent** (minuteur possible) : `breastfeeding`, `sleep`, `outing`, `tummy_time`, `contraction`. Les autres sont instantanés : `endedAt` absent ou égal à `startedAt`. Un minuteur peut démarrer dans le passé (H2.9), pas dans le futur.
- **Deux minuteurs au plus par personne, et jamais deux du même type** (`TIMER_LIMIT_REACHED`) : la règle « une seule tétée » étendue à tous les types.
- **Tétée** : un minuteur demande `details.firstSide` (le côté choisi, H2.3). Pendant qu'il tourne, `details` porte son état, écrit par le serveur seulement : `currentSide`, `sideSince` (depuis quand ce côté compte ; vide en pause), `sides` (`left`, `right` : secondes déjà comptées), `pauses` (`from`, `to` ; 20 au plus). Le chrono de l'app (`Ref-Minuteur`) : `sides.left` + `sides.right` + (maintenant − `sideSince`) si `sideSince` est présent, figé en pause ; le temps de chaque côté (G / D) : `sides` de ce côté, + l'écoulé pour le côté en cours. À l'arrêt, `currentSide` et `sideSince` disparaissent. `PATCH` de `firstSide` juste après le départ (rien encore compté) change aussi le côté en cours (« un appui sur Droite corrige », H2.3). Notée après coup ou corrigée (`PATCH`) : `sides` facultatif, jamais plus que la durée moins les pauses.
- **Actions** : `pause`, `resume` et `switchSide` sont propres à la tétée ; les autres minuteurs ne font que `stop` (« Réveil », H2.10). `at` absent = maintenant ; une heure plus ancienne que le dernier changement (autre téléphone) compte comme ce changement ; une pause déjà faite ne fait rien. `side`, avec `switchSide`, dit le côté voulu : déjà en cours, rien ne change, donc un écran en retard ne repart pas du mauvais côté. Absent : l'autre côté (C-205).
- **`PATCH`** : dans `details`, `null` retire un champ. Une fin donnée à un minuteur en cours l'arrête. L'état d'un minuteur (`currentSide`, `sideSince`, `pauses`, et `sides` tant qu'il tourne) ne se change pas ainsi (`VALIDATION_FAILED`).
- **Aidant** : seulement les enfants (une fiche adulte répond `404`) ; il change ses propres saisies, un minuteur en cours d'un enfant (l'arrêter, corriger les heures) et un minuteur arrêté depuis moins de 15 minutes (dire la qualité d'une tétée qu'il vient d'arrêter, H2.6) ; pas une saisie finie depuis longtemps par un parent : `403 FORBIDDEN_ROLE`. Il ne supprime que ses propres saisies. Un renvoi (`PUT`) d'un identifiant d'une saisie qu'il n'a pas faite répond `409 EVENT_ID_CONFLICT`, sans la montrer.
- **Médicament** : `medicationId` d'une fiche de la même personne (sinon `VALIDATION_FAILED` sur `medicationId`), même archivée. La réponse porte aussi l'état de la fiche (`medication`, B-108).
- **Temps réel** : chaque changement envoie l'avis `{"kind":"event","personId","id"}`.

### Journal

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/persons/{p}/journal/day` | P | Fait en B-112. `date`, `type` (filtre facultatif). Les frises par type (trois au plus) et la bande des sorties, la liste (avec l'imbrication pendant une sortie, `↳`), qui a saisi, et le résumé du filtre (« 8 h 15 de sommeil, 4 sommeils »). |
| `GET /households/{h}/persons/{p}/journal/period` | P | Fait en B-112. `view` (`week` ou `month`), `start`, `types` ou `measure`. Semaine : les sept colonnes, les pastilles regroupées, le résumé. Mois : une valeur par jour, le résumé, l'écart avec le mois précédent, le plus long sommeil de nuit. |
| `GET /households/{h}/persons/{p}/contractions` | P | `series` (facultatif). Les séries (nouvelle série après 1 h sans contraction, C4), la dernière heure et les deux dernières heures, la dernière contraction, la série demandée (ou la plus récente) en détail : contractions, écarts début à début, durées, intensités, résumé (H8.1, H8.4, H8.5, H8.6). Fait en B-111. |

**Fait en B-111** (contractions) : une contraction est une saisie `contraction` (B-107) : le grand bouton la démarre (`PUT …/events/{id}` sans `endedAt`), « Terminée » l'arrête (`POST …/timer`, `stop`), l'écran propose ensuite l'intensité facultative (`PATCH`, `details.intensity` : `mild`, `moderate`, `strong`), « Annuler (appui par erreur) » la supprime (`DELETE`) ; l'avis du temps réel est celui des saisies (`event`, parents seulement pour une fiche adulte). `GET …/contractions` calcule le reste, à chaque lecture (rien n'est enregistré : corriger ou supprimer une contraction peut couper une série en deux ou en réunir deux) :

- **Accès** : parents seulement (un écran du Journal ; l'aidant reçoit `403`), fiche adulte seulement (une fiche d'enfant ou inconnue : `404`). Lisible même si « Grossesse et contractions » est retirée : après la naissance, l'historique reste.
- **Série** : une nouvelle série commence quand **60 minutes ou plus** séparent la fin de la dernière contraction (la plus tardive des fins si des heures corrigées se chevauchent) du début de la suivante ; à 59 min, même série. Une série est `ongoing` (« Série en cours ») si une contraction tourne ou si la dernière a fini il y a moins d'une heure. Son `id` est celui de sa première contraction (il change si celle-ci est supprimée) ; `?series=` accepte l'identifiant de **n'importe laquelle** de ses contractions (l'app peut garder celui qu'elle a), `404` s'il n'est dans aucune série de cette personne (contraction supprimée entre-temps : relire sans `series`), `400` s'il est mal formé.
- **Réponse** : `serverNow` ; `lastHour` et `lastTwoHours` (`minutes`, `count`, `meanGapSeconds`, `meanDurationSeconds` : les contractions de la **série la plus récente** **commencées** dans la fenêtre, y compris une notée jusqu'à 5 min en avance ; l'écart moyen entre deux débuts de la fenêtre, la durée moyenne des finies ; écart voulu avec la 0.20, qui comptait toutes les contractions touchant la fenêtre) pour la carte « Dernière heure » (H8.1) et les onglets 1 h / 2 h (H8.4) ; `last` (« Dernière il y a 4 min · 1 min 03 · forte ») ; `series`, de la plus récente à la plus ancienne (`id`, `startedAt`, `endedAt` absent si une contraction tourne, `ongoing`, `count`, `gaps` et `durations` : `firstSeconds`, `lastSeconds`, `minSeconds`, `maxSeconds`, `meanSeconds`, pour « écart 11 → 5 min » et « écart 8 à 20 min », H8.6) ; `selected` (le résumé et toutes les contractions de la série, de la plus ancienne à la plus récente : `id`, `startedAt`, `endedAt`, `durationSeconds`, `gapSeconds` depuis le début de la précédente de la série, `intensity`) pour H8.4 et le graphique H8.5. Une contraction en cours n'a ni fin ni durée ; son `gapSeconds` donne « 5 min 20 depuis le début de la précédente » (H8.2), absent si elle ouvre une nouvelle série. Une contraction oubliée en cours garde sa série ouverte (`ongoing`) jusqu'à ce qu'on l'arrête ou l'annule ; arrêtée tard, sa longue durée peut réunir des séries : l'écran montre alors son chrono et ouvre la série entière (C-211). Durées en secondes **tronquées** (la moyenne aussi : elle reste entre la plus courte et la plus longue).
- **D'où vient chaque texte** : H8.1 « 10 contractions · 5 min 30 écart moyen · 1 min durée moyenne » : `lastHour` ; « Depuis 02:15 · 18 contractions » : la première de `series` si elle est `ongoing` (`startedAt`, `count`) ; « Dernière il y a 4 min · 1 min 03 · forte » : `last`, « il y a » compté depuis `endedAt` et `serverNow`. H8.4 : onglets 1 h et 2 h, `lastHour` et `lastTwoHours` (nombres et moyennes) ; « Depuis 02:15 », `selected` ; la frise et la liste (« 04:17 1 min 03 · écart 5 min ») viennent des contractions de `selected` commencées dans la fenêtre. L'onglet 1 h tient toujours dans une seule série (deux séries sont séparées d'au moins 60 min de calme) ; l'onglet 2 h peut en toucher deux : `lastTwoHours` ne compte alors que la plus récente, comme les blocs de `selected` (l'heure de calme entre deux séries ne fausse pas l'écart moyen). H8.5 : `selected.contractions` (écart, durée, intensité de chaque point) ; « Écart passé de 11 à 5 min · durée de 40 s à 1 min » : `gaps.firstSeconds` → `lastSeconds`, `durations.firstSeconds` → `lastSeconds` du résumé. H8.6 : `series` (« Hier · 21:15 → 22:30 » : `startedAt`, `endedAt`, le jour dans le fuseau du foyer). H8.7 (écran verrouillé, local) : `last` et `lastHour` de la dernière réponse, relue après chaque appui.
- **Totalement neutre** (`design/decisions.md`, C1) : des nombres, aucun seuil, aucun mot de jugement. Pas calculés : « plus rapprochées depuis 30 min » (H8.1 à H8.3 ; la planche basse fidélité le range parmi les faits, mais aucune règle n'est tranchée : quels écarts comparer, avec quelle tolérance, et une tolérance est un seuil) et « irrégulières » / « arrêtées » (H8.6, des jugements). Notés pour B-011 (`design/todo.md`).
- La carte « Dernière heure » d'Aujourd'hui (`contractionsLastHour` de `…/today`) vient du même calcul : la dernière heure, « Depuis 02:15 · 18 contractions » et la dernière contraction (B-112), et `seriesGaps` (C-211), de la même forme que `gaps`, absent s'il n'y a pas deux contractions dans la série ou si elle est finie. L'écran verrouillé (H8.7) est la carte C-212.

**Fait en B-112** (fonctions coupées, toutes ces lectures) : « désactiver cache sans effacer » vaut partout : les saisies d'une fonction coupée ne sortent ni dans Aujourd'hui (minuteurs, frise, compteurs, dernières saisies, dernières fois) ni dans le Journal ni dans les Tendances ; elles reviennent si on la réactive. Demander au Journal un `type`, des `types` ou une `measure` d'une fonction coupée répond `400` (comme `chart` répond `404` aux Tendances) ; `types` vide aussi. Un client ignore un code de `cards` qu'il ne connaît pas (on pourra ajouter des cartes en v1 sans casser les apps). Les préférences d'affichage se changent en `PATCH` (C-205) : une app plus ancienne n'efface pas un champ qu'elle ne connaît pas.

**Fait en B-112** (Journal) : jours du calendrier du fuseau du foyer (un jour du passage à l'heure d'été dure 23 h). `type` et `types` : `sleep`, `feeds`, `diapers`, `tummy_time`, `medication` (médicaments et température), `outings`, `contractions`, seulement ceux des fonctions activées ; les frises (couloirs) ne montrent que trois groupes au plus. La semaine va du lundi au dimanche (`start` : n'importe quel jour de la semaine voulue, aujourd'hui par défaut), sommeil et repas par défaut ; les saisies instantanées proches (moins de 20 min) se réunissent en une pastille. Le mois : `measure` (`sleep`, `feeds`, `diapers`), une valeur par jour, la moyenne, celle du mois précédent et le plus long sommeil de nuit. Parents seulement (`403` pour l'aidant, qui n'a pas d'onglet Journal). `medicationNames` (C-207) : le nom des médicaments des prises listées, même retirés depuis, comme dans `…/today`. **D'où vient chaque texte** : H3.1, la liste (`entries`, avec `event.enteredBy` pour l'avatar et `duringOuting` pour « ↳ ») ; H3.2 « 8 h 15 de sommeil aujourd'hui · 4 sommeils » : `summary` (`sleepMinutes`, `sleepCount` ; repas : `feeds`, `breastfeeding`, `bottle` ; couches : `diapers`, `wet`, `dirty` ; médicaments : `medications`, `temperatures`) ; H3.3 « 13 h 20 sommeil / jour · 8 repas / jour · 6 couches / jour » : la moyenne (`average`) des trois `series` de la semaine (`sleepMinutes`, `feeds`, `diapers`), toujours les trois, quels que soient les types affichés ; H3.4 « 13 h 20 de sommeil par jour » : `series[0].average`, « + 40 min par rapport à octobre » : l'écart avec `previousAverage`, calculé par l'app, sans verdict ; « plus long sommeil de nuit : 6 h 10, le 18 » : `longestNight`, seulement pour `measure=sleep` : le plus long sommeil qui touche la plage de nuit du foyer, compté en entier, de son vrai début au vrai réveil (commencé à la fin de la plage ou après, c'est une sieste) ; deux sommeils séparés de moins de 10 min n'en font qu'un, pause comprise (comme la 0.20 ; même calcul pour `longestNightSleepMinutes` des Tendances et pour `longestSleepMinutes` du résumé de la nuit d'Aujourd'hui, où une pause de moins de 10 min ne compte pas non plus dans `wakings`).

### Tendances et croissance

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/persons/{p}/trends` | P | `period` (`7d`, `30d`, `3m`), `chart` (facultatif). Sans `chart` : les graphiques affichés par ce compte, prêts à dessiner (une valeur par jour, la moyenne, les chiffres de la carte), seulement pour les fonctions activées. Avec `chart` : ce graphique en grand et ses trois chiffres (H4.4). `chart` : `sleep`, `feeds`, `diapers`, `night_and_naps`, `bottle_volumes`, `wake_windows`, `breast_sides`, `temperature` (48 h, avec les prises de médicament), `tummy_time`. Fait en B-112. |
| `GET /households/{h}/persons/{p}/growth` | P | Les mesures (de la plus ancienne à la plus récente) et les courbes OMS de référence (3, 15, 50, 85, 97) pour l'âge et la référence de l'enfant. Les tables OMS sont sur le serveur. Fait en B-109. |
| `POST /households/{h}/persons/{p}/growth` | P | `measuredOn`, `weightG`, `lengthMm`, `headCircumferenceMm`, `notes`. Répond `201` et la mesure. Fait en B-109. |
| `PUT`, `DELETE /households/{h}/persons/{p}/growth/{id}` | P | Corriger (le formulaire complet), supprimer une mesure (`204`, définitivement). Fait en B-109. |

**Fait en B-112** (Tendances) : périodes glissantes en jours du fuseau du foyer, aujourd'hui compris (`7d` par défaut). Chaque graphique : `series` (une valeur par jour de `dates`, `null` avant la première saisie ou pour un jour à venir), `figures` (les trois chiffres de la carte) ; la moyenne ne compte que les jours finis depuis la première saisie (aujourd'hui, pas fini, n'y entre pas). Le sommeil d'un jour est coupé à minuit ; la nuit appartient au matin où elle finit. (C-208) Le troisième chiffre de `sleep` est `longestNightSleepMinutes`, comme pour `night_and_naps` ; `breast_sides` donne aussi `feedsWithoutSides`, les tétées sans temps par côté, qui ne comptent pas dans la répartition ; graphiques d'office, pour un compte qui n'a rien choisi : `sleep`, `night_and_naps`, `feeds`, `diapers`, `growth`, ceux dont la fonction est activée. `available` : les graphiques possibles avec les fonctions activées (le catalogue de H4.5, `growth` compris : la carte « Croissance (OMS) » garde sa place dans `charts`, sans série ni chiffre, et se remplit par `…/growth`) ; `chart` inconnu ou `period` inconnue : `400` ; graphique d'une fonction coupée : `404`. `suggestion` : la même que celle d'Aujourd'hui (H4.3) ; « Activer » (`PUT …/features/night_and_naps`) fait apparaître le graphique pour un compte qui garde les graphiques par défaut ; un compte qui a choisi les siens (`trendCharts`) doit aussi l'y ajouter (`PATCH …/display-preferences`), sinon H1.6 « Ajoute le graphique » ne se vérifie pas. Parents seulement (`403`).

**Fait en B-109** : parents seulement (Tendances), enfants seulement (une fiche adulte répond `404`). La réponse de `GET` : `birthDate` (absente pour un enfant à venir : ni mesure ni courbe), `reference` (`female` ou `male` : le sexe de l'enfant, ou `growthReference` s'il est « non précisé » ; **absente tant qu'elle n'est pas choisie** : l'app pose la question de H4.7 et l'enregistre par `PATCH …/persons/{p}`, et il n'y a pas de courbes d'ici là), `percentiles` (`[3, 15, 50, 85, 97]`), `curves` (`weight`, `length`, `headCircumference` : un point par mois de la naissance à l'âge de l'enfant plus un mois, chacun avec la valeur de chaque centile, en grammes ou millimètres ; la taille s'arrête à 24 mois, comme les tables de l'OMS reprises de la 0.20) et `measurements` (`id`, `measuredOn`, `ageDays` pour placer le point : en mois, `ageDays / 30,4375`, le mois moyen des tables de l'OMS ; 0 au plus tôt si la naissance a été corrigée après coup, la mesure restant corrigeable ; les trois valeurs, `notes`, `enteredBy`). Une courbe s'arrête à la fin de sa table : après 24 mois, `length` n'a plus de nouveaux points, après 60 mois aucune courbe ; une mesure reste acceptée, l'app n'en montre alors que les points. La carte « Croissance (OMS) » de la liste des Tendances (H4.5) ouvre H4.6 et se remplit par ce `GET`, pas par `…/trends`. **Jamais le centile d'une mesure** ni de verdict (`design/decisions.md`). Une mesure : au moins une valeur, poids de 200 g à 60 kg, taille de 15 cm à 1,80 m, tour de tête de 15 à 70 cm, jour entre la naissance et aujourd'hui (fuseau du foyer), note de 500 caractères au plus (donnée de santé, jamais dans les logs). Ajouter : `FEATURE_DISABLED` si « Croissance » n'est pas activée pour l'enfant. `PUT` plutôt que `PATCH` (comme les médicaments) : la feuille de mesure envoie toujours le formulaire complet ; un champ absent est vidé (une feuille qui ne montre pas la note la renvoie telle quelle). Corriger les valeurs d'une mesure ne rejuge pas son jour (seul un jour changé doit être entre la naissance et aujourd'hui). **Risque accepté** : `POST` n'est pas idempotent (identifiant tiré par le serveur) ; un double envoi crée deux mesures, visibles et supprimables. Avis du temps réel `growth` (avec `personId`, parents seulement).

### Médicaments

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/persons/{p}/medications` | P+A | Les fiches actives (de la plus ancienne à la plus récente), chacune avec sa règle (`intervalMinutes`, `daily`, `maxDosesPer24h`) et son état `state` : `canGiveNow`, `nextPossibleAt` (peut être passé : « possible depuis 14:00 »), `dosesLast24h`, `givenToday` (quotidien seulement), `lastGivenAt`. Un aidant : enfants seulement (fiche adulte : `404`). |
| `GET /medication-presets` | connecté | Les noms suggérés (`paracetamol`, `ibuprofen`, `vitamin_d`, `iron`), les mêmes pour un enfant et pour un adulte : **le nom seulement** (`key`, l'app le traduit). Aucune dose, aucun écart entre deux prises, aucun maximum : la famille les tape toujours (décision de Thomas, 21 déc. : l'app ne donne aucun conseil de prise). `country` accepté (`FR`, `GB`…), même liste partout en v1.0. |
| `POST /households/{h}/persons/{p}/medications` | P | `presetKey` (un nom suggéré : il donne le nom, rien d'autre) ou `name` (« Autre… », 100 caractères au plus), `doseAmount`, `doseUnit`, `intervalMinutes` (15 min à 92 jours : une ampoule trimestrielle reste une règle) ou `daily` (« à la demande » : ni l'un ni l'autre), `maxDosesPer24h` (1 à 24, absent = sans maximum, sans objet pour `daily`). Rien n'est pré-rempli à part le nom : tout le reste vient du parent. `FEATURE_DISABLED` si « Médicaments et température » est retirée pour cette personne. **Une seule fiche par nom suggéré, ou par nom pour « Autre… »** (sans tenir compte des majuscules) : sinon l'intervalle et le maximum ne verraient pas les prises de l'autre. Déjà active : `409 MEDICATION_ALREADY_EXISTS` ; retirée : elle revient avec ses prises et les valeurs envoyées (`200`, même identifiant, H2.17 « on peut le rajouter »). Sinon `201` et la nouvelle fiche. |
| `PUT /households/{h}/medications/{id}` | P | Modifier la fiche (H2.16) : le formulaire complet la remplace (un champ absent est vidé) ; `presetKey` (ignoré s'il est envoyé) et le nom suggéré ne changent pas ; un nom déjà pris par une autre fiche active : `MEDICATION_ALREADY_EXISTS`. Répond la fiche et son nouvel état. `PUT` plutôt que `PATCH` (B-108) : l'écran H2.16 envoie toujours le formulaire complet. |
| `DELETE /households/{h}/medications/{id}` | P | Retirer (archive ; les prises restent, H2.17). `204`, puis `404`. |

Donner une dose = créer une saisie `medication` (`PUT /events/{id}`) ; la réponse contient le nouvel état du médicament. Dans la feuille d'une dose (H2.14), « −10 min » met à jour tout de suite la ligne « prochaine dose possible » : c'est l'heure choisie plus l'intervalle de la fiche, une simple mise en forme ; l'état qui fait foi est celui que renvoie le serveur après l'enregistrement, maximum sur 24 h compris. **Le serveur ne refuse jamais une dose « trop tôt »** : c'est un repère indicatif, pas un avis médical, et la prescription peut différer. Il le signale seulement (`canGiveNow: false`).

**Fait en B-108** : la réponse d'une prise (`PUT` et `PATCH` d'une saisie `medication`, renvoi compris) porte `medication`, la fiche et son état. Prochaine dose = la plus tardive de : dernière prise + intervalle ; si le maximum N sur 24 h est atteint, la N-ième prise la plus récente + 24 h (il n'en restera alors que N − 1 dans la fenêtre) ; pour `daily` déjà donné aujourd'hui (jour du fuseau du foyer), minuit du lendemain. Unité : texte court ; l'app envoie `ml`, `mg`, `g`, `drop` ou `tablet` pour celles qu'elle propose (et les traduit), une fiche reprise de la 0.20 peut en avoir une autre, affichée telle quelle. Le nom suggéré est stocké en anglais (`Paracetamol`) : l'app affiche le nom traduit d'après `presetKey`. `state.recentDoseTimes` donne les heures des prises des dernières 24 h : l'app recalcule l'aperçu d'une feuille (« −10 min », intervalle changé) avec le maximum compris. Deux prises à la même heure comptent deux fois. Avis du temps réel `medication` (avec `personId`) quand une fiche ou une prise change. Dans la feuille d'une dose (H2.14), l'unité choisie est celle de la prise ; la fiche ne change pas.

### Congélateur (au niveau du foyer)

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/freezer` | P+A | Résumé (poches, total, prochaine péremption, poches qui périment dans 7 jours), poches congelées triées par date limite avec les jours restants, historique récent, numéro de la prochaine poche, quantité de la dernière. « Périmée » est calculé à la lecture à partir de la date limite ; l'API n'écrit jamais le statut `expired` (il ne vient que des poches reprises de la 0.20). Fait en B-110. |
| `POST /households/{h}/freezer/bags` | P | `quantityMl` (1 à 500), `frozenOn`, `reference` et `expiresOn` (facultatifs : le serveur propose aujourd'hui, le numéro suivant et 4 mois), `notes`. Répond `201` et la poche. Fait en B-110. |
| `PATCH /households/{h}/freezer/bags/{id}` | P | Tout se modifie (H5.10) ; un champ absent ne change pas, `notes: ""` efface la note. Fait en B-110. |
| `POST /households/{h}/freezer/bags/{id}/discard` | P | Jeter (H5.10). Fait en B-110. |
| `GET /households/{h}/freezer/thaw-plan` | P+A | `?targetMl=` (1 à 2000). Jusqu'à trois options de poches entières, la suggérée en premier (même calcul que la 0.20). Fait en B-110. |
| `POST /households/{h}/freezer/thaw` | P+A | `bagIds`. Passe les poches en « utilisées », tout ou rien. Fait en B-110. |
| `POST /households/{h}/freezer/unthaw` | P+A | `bagIds`. Annule une décongélation (erreur de clic, H5.12), tout ou rien, dans l'heure. Un parent annule toute décongélation, un aidant seulement les poches qu'il a décongelées (`403 FORBIDDEN_ROLE`). Fait en B-110. |

**Fait en B-110** : le congélateur est au niveau du foyer. **Droits** (décision de Thomas du 2026-12-21) : l'aidant lit, décongèle et annule sa propre décongélation ; congeler, modifier, jeter, et annuler la décongélation d'un autre sont réservés aux parents (`403 FORBIDDEN_ROLE`). Qui a décongelé ou jeté une poche est noté (`freezer_bags.status_by`, V006). **Toujours actif, sans interrupteur** (décision de Thomas du 2026-12-22, B-119 ; `PUT …/freezer/enabled`, `enabled` et `freezerEnabled` de B-110 sont retirés). Règles reprises de la 0.20 (`freezerService.js`) : le numéro suivant est le plus grand jamais donné plus un (un numéro ne revient pas de lui-même) ; un numéro tapé est au plus 10 au-dessus du plus grand et n'a jamais été donné à une autre poche, même décongelée, jetée ou périmée (`FREEZER_REFERENCE_TAKEN`) ; jour de congélation au plus aujourd'hui (fuseau du foyer) ; date limite proposée à 4 mois (31 oct. → 28 févr.), jamais avant la congélation, jamais déjà passée quand on la choisit ; changer le jour de congélation sans date limite la recalcule ; note de 200 caractères au plus (donnée de santé, jamais dans les logs). Modifier, jeter, décongeler : seulement une poche encore au congélateur et pas périmée (`FREEZER_BAG_NOT_FROZEN`), sinon c'est de l'historique. Décongeler est tout ou rien : une suggestion devenue fausse (l'autre parent vient de décongeler une poche) n'est jamais appliquée à moitié. Annuler (`unthaw`) : une heure après la décongélation au plus, et jamais après la fin du jour de la date limite (`FREEZER_UNDO_UNAVAILABLE`) ; chaque poche décongelée porte `undoableUntil` tant que c'est possible. Une poche : `id`, `reference`, `quantityMl`, `frozenOn`, `expiresOn`, `status` (`frozen`, `used`, `expired`, `discarded`), `statusAt`, `daysLeft` (au congélateur seulement ; 0 = dernier jour), `undoableUntil`, `notes`, `enteredBy`. L'historique : 30 poches au plus, la plus récente d'abord (une poche périmée compte au lendemain de sa date). Suggestions (`thaw-plan`) : le planificateur de la 0.20 porté tel quel (`ThawPlanner`, ses tests aussi ; à coût égal, départage par numéro) ; `enough: false` quand le stock ne suffit pas (la seule option est alors toutes les poches) ; `overshootMl` est négatif dans ce cas ; `leavesUrgent` : les poches qui périment dans 3 jours et que l'option laisse. Avis du temps réel `freezer` (parents et aidant) à chaque changement. **« Poches qui périment »** (carte d'Aujourd'hui, B-112) : `summary.expiringSoonCount`, ou `Freezer.expiringSoon()` côté serveur (7 jours ou moins). Pas de `quickEntry` ici : le + se pré-remplit avec `nextReference` et `lastQuantityMl` (B-112 les reprendra dans `…/today`).

**Risque accepté** (comme la croissance, B-109) : aucune écriture du congélateur n'est idempotente. Un `POST …/bags` renvoyé après une coupure crée une deuxième poche (visible, à jeter) ; un `thaw` ou un `unthaw` renvoyé répond `409` alors que le premier envoi a réussi : après un `409`, l'app relit `GET …/freezer` avant d'afficher une erreur. Le mode hors ligne (P-12) pourra faire choisir l'identifiant par l'app.

**Pour les écrans** (relecture design de B-110, 21 déc. ; les maquettes à reprendre sont dans `design/todo.md`, B-011 (adapter le design)) :

- **Toujours là** (B-119) : la vue Congélateur du Foyer (H5.9) et la tuile « Congeler une poche » du + pour un parent, même sans poche. L'aidant entre par sa carte d'Aujourd'hui, quand elle est là. Dans sa vue, pas de « Congeler une poche », pas de « Modifier » ni de « Jeter » (H5.10) ; « Annuler » seulement sur les poches qu'il vient de décongeler.
- **Dates** : `expiresOn` est le dernier jour où la poche se donne (`daysLeft` 0) ; « périmée » commence le lendemain. Le jour de congélation est au plus aujourd'hui, la date limite choisie au plus tôt aujourd'hui et jamais avant la congélation : les roues de l'app ont les mêmes bornes (fuseau du foyer). Dans H2.20, l'app calcule elle-même la date limite proposée pour l'afficher avant l'envoi (4 mois, le dernier jour du mois si le jour n'existe pas : 31 oct. → 28 ou 29 févr.) ; la réponse du serveur fait foi.
- **Numéro** : `POST …/bags` ne rend que la poche. Pour « Congeler une autre poche » (H2.21), le numéro suivant est le plus grand de `nextReference` et du numéro de la poche créée plus un, ou l'app relit `GET …/freezer` (l'avis `freezer` arrive de toute façon). Un numéro ne sert qu'une fois (comme la 0.20) : en reprendre un à la main répond `FREEZER_REFERENCE_TAKEN`, même si sa poche est dans l'historique.
- **Quantité** : sans `lastQuantityMl` (aucune poche encore), l'app choisit la valeur de départ de H2.20.
- **Historique** : `statusAt` donne la date de « utilisée le… » et de « jetée le… » ; une poche jetée reprise de la 0.20 n'en a pas (la 0.20 ne la notait pas) ; une poche périmée se date par `expiresOn`. `enteredBy` (qui l'a congelée) n'est montré par aucune maquette.
- **Annuler** : possible tant qu'une poche porte `undoableUntil`, donc aussi depuis l'historique, pas seulement depuis H5.12. Un aidant ne le reçoit que pour ses propres décongélations (C-209).
- **Décongeler** ne crée pas de saisie « biberon » : la poche passe seulement « utilisée ».
- **Suggestions** (H5.11) : `leavesUrgent` compte les poches qui périment dans 3 jours ou moins, pas 7 comme la carte d'Aujourd'hui ; « utilise les poches qui périment » se calcule par l'app depuis `bags` et `daysLeft`. `enough: false` (il manque `-overshootMl` ml) et le congélateur vide (aucune option) sont deux cas à afficher. La taille du biberon (`targetMl`) va de 1 à 2000 ml ; l'API ne propose pas de valeur de départ.

### Données

| Appel | Accès | Rôle |
|---|---|---|
| `GET /households/{h}/export` | P | `format` (`csv` ou `json`, obligatoire). Tout le foyer, à tout moment (H6.8, H6.11). Répond un fichier à télécharger, `serelina-<jour>.json` ou `serelina-<jour>.zip`. Fait en B-113. |

**Fait en B-113** (export) :
- **Contenu** : le compte qui exporte, le foyer, les membres, les personnes, toutes les saisies, les fiches de médicaments, les mesures, les poches. Ce que les écrans cachent y est aussi (fonction coupée, fiche retirée, poche jetée). N'y sont pas : l'adresse e-mail des autres membres, les invitations, les préférences d'affichage.
- **JSON** (`HouseholdExport`, `formatVersion` 1) : les formats de l'API (UTC, métrique).
- **CSV** : un ZIP de huit tableaux (`account`, `household`, `members`, `persons`, `events`, `medications`, `growth`, `freezer`), heures au fuseau du foyer (et en UTC pour les saisies). Séparateur `;` et virgule décimale pour un compte en français, `,` et point en anglais. Titres et valeurs sont les codes de l'API (le serveur ne traduit pas). Un texte qui commence comme une formule reçoit une apostrophe, pour qu'un tableur ne l'exécute pas. Seulement dans le JSON : le détail des pauses d'une tétée, l'état d'un minuteur en cours, les dates de création et de modification d'une saisie. Le nom d'un médicament suggéré est en anglais ; `presetKey` le désigne.
- **Charge** : 10 exports par compte en 15 minutes (`TOO_MANY_ATTEMPTS`), un à la fois sur le serveur. Les saisies sont lues et compressées au fil de l'eau : mesuré avec 60 000 saisies, 80 exports par rafales de dix : l'API plafonne à 552 Mio (limite du pod : 640).

### Annonce

| Appel | Accès | Rôle |
|---|---|---|
| `GET /announcement?language=fr` | — | L'annonce en cours, s'il y en a une : `id`, `text` dans la langue demandée, `endsAt`. |

**Fait en B-114** : `language` absente = anglais, inconnue = `400` ; un texte qui manque dans une langue est remplacé par l'autre (comme la 0.20). C'est du texte simple, jamais du HTML. `id` change à chaque publication : l'app retient celui qu'on a fermé. L'app la lit à l'ouverture et au retour au premier plan ; elle ne passe pas par le temps réel.

### Administration

Réservé aux comptes de `admins`. Les actions sur un compte demandent le mot de passe de l'admin et s'inscrivent dans `admin_actions` (B-003).

| Appel | Rôle |
|---|---|
| `GET /admin/overview` | Foyers (et nouveaux ce mois), comptes (dont aidants), foyers actifs sur 7 jours, taille de la base. |
| `GET /admin/households` | Une ligne par foyer : membres, enfants, nombre de saisies, dernière activité. Aucun nom, aucun prénom (W1). |
| `POST /admin/accounts/search` | `email` exact (pas de liste de tous les comptes) : identifiant, foyer et rôle, s'il en est le seul parent (`lastParent` : le supprimer supprime aussi le foyer), création, dernier usage, statut (`active`, `unverified`, `blocked`), `isAdmin`. |
| `POST /admin/accounts/{id}/block`, `…/unblock` | `adminPassword`, `reason` (`abus`, `demande_rgpd` ou `autre` ; aucun pour un déblocage). Bloquer ferme les sessions du compte. |
| `POST /admin/accounts/{id}/delete` | `adminPassword`, `reason`. La même suppression que `POST /me/delete` : si c'est le dernier parent, le foyer part avec lui. |
| `GET /admin/actions` | Le journal des actions (H10.19). |
| `GET`, `PUT`, `DELETE /admin/announcement` | Voir, publier (remplace la précédente) ou retirer l'annonce : texte par langue, début, fin (pas de type). |
| `GET /admin/server` | Version de l'API, dernière sauvegarde et son état, taille, espace disque libre (`backup_runs`), comptes non confirmés et liens expirés. |

**Fait en B-114** :
- **Recherche en `POST`** (le contrat disait `GET …?email=`) : une adresse e-mail dans une URL finirait dans les logs des intermédiaires (Cloudflare, navigateur). Elle va dans le corps, comme les jetons.
- **Mot de passe** : redemandé pour bloquer, débloquer et supprimer. Pas pour l'annonce : elle ne touche aucun compte et se retire aussitôt. Un mot de passe faux compte dans la même limite que le changement de mot de passe.
- **Compte administrateur** : ni bloqué ni supprimé d'ici (`ADMIN_ACCOUNT_PROTECTED`). On lui retire d'abord ce rôle, sur le serveur (`operations.md`).
- **Bloquer** ferme les sessions et le temps réel, et annule les invitations en attente créées par ce compte. Bloquer deux fois répond `204` sans nouvelle ligne au journal. L'app ouverte reçoit `401` et revient à la connexion ; `ACCOUNT_BLOCKED` n'apparaît qu'ensuite, après le bon mot de passe. Un compte bloqué avant d'avoir confirmé son adresse le reste : son lien ne marche plus, une nouvelle inscription n'y change rien.
- **Chiffres** : « comptes » = adresse confirmée ; « ce mois » commence le 1er à 0 h UTC ; « dernière activité » d'un foyer = sa création, sa dernière saisie ou le dernier usage de l'app par un membre.
- **`lastUsedAt`** vient des sessions ouvertes : absent si le compte est déconnecté partout ou bloqué. Il est noté une fois par heure au plus : à afficher à l'heure ou au jour près, comme la « dernière activité ».
- **`GET /admin/announcement`** (ajouté) : montre aussi une annonce programmée ou terminée (`visible`). 500 caractères au plus par langue, dates entre 2020 et 2100.
- **`GET /admin/server`** : `lastBackup` et `lastSuccessfulBackup`, pour voir depuis quand ça échoue ; absents sans sauvegarde. Après un échec, la taille se lit dans la dernière réussie. L'espace libre est celui relevé pendant la sauvegarde.
- **Journal** : les 200 dernières actions.

Les sondes `/health/live` et `/health/ready` ne font pas partie de l'API : elles sont sur le port interne (B-004).

## Écran par écran

| Écran (`design/canvas/HF-*`) | Appels |
|---|---|
| H7.1 Bienvenue, H10.16 web non connecté | `GET /announcement` |
| H7.2 Le compte, H10.21 | `POST /auth/signup` |
| H7.2 bis Confirmer l'adresse | `POST /auth/verify-email/resend` ; le lien : `POST /auth/verify-email`, puis `PATCH /me` si l'appareil est dans un pays en unités impériales (P-20) |
| H7.3 Et maintenant ? | rien (choix local) |
| H7.3 bis à quinquies, H1.8 Sans enfant | `GET /me`, `GET /households/{h}` |
| H7.3 sexies Le + sans enfant | `GET …/persons/{p}/today` (fiche adulte : `quickEntry`) |
| H7.4, H7.4 bis L'enfant, H5.4 Ajouter un enfant | `POST /households/{h}/persons` |
| H7.5 Fonctions à la carte, H6.3 | `GET /households/{h}`, `PUT …/features/{feature}` (le congélateur n'en fait pas partie : il est au foyer, toujours actif) |
| H7.6 Inviter, H5.2 | `POST /households/{h}/invitations` |
| H7.7 Premier Aujourd'hui, H1.7 | `GET …/today` |
| H7.8 Invitation reçue | `POST /invitations/inspect`, puis `POST /auth/signup` (avec `invitationToken`) ou `POST /invitations/accept` |
| H7.9 Connexion | `POST /auth/login` |
| H7.10 Le jour J | `POST …/persons/{p}/birth` |
| H7.11, H7.12 Mot de passe oublié | `POST /auth/password-reset` |
| H7.13 à H7.15 Nouveau mot de passe, lien expiré | `POST /auth/password-reset/inspect`, `POST /auth/password-reset/confirm` |
| H1.1 à H1.7, H1.13 Aujourd'hui | `GET …/today` (H1.13 : carte `freezerExpiring`) |
| H1.9, H1.10 Modifier les cartes | `GET`, `PATCH …/display-preferences` |
| H1.11, H5.8 Mode aidant | `GET /me` (les enfants), `GET …/today` (réponse de l'aidant, avec la carte `freezer`), `GET …/freezer` |
| H1.12, H5.7 Changer de personne | `GET /me`, `PATCH …/display-preferences` |
| H1.14 Aujourd'hui d'un parent | `GET …/today` sur la fiche adulte |
| H2.1, H2.2 Le + | `quickEntry` de `GET …/today` ; tuile « Congeler une poche » pour un parent, toujours |
| H2.3 à H2.5, H2.10 Minuteurs | `PUT /events/{id}` (début), `POST /events/{id}/timer` (pause, côté, arrêt) ; l'écran verrouillé est local au téléphone |
| H2.6 Après une tétée | `PATCH /events/{id}` (`quality`, `afterFeed`) |
| H2.7 à H2.9, H2.18 Couche, biberon, sommeil, température | `PUT /events/{id}` |
| H2.11, H3.6 Corriger en glissant | `PATCH /events/{id}` |
| H2.12, H3.7 Ajouter un oubli | `PUT /events/{id}` |
| H2.13 Médicaments | `GET …/medications` ; « Donner » : `PUT /events/{id}` |
| H2.14 Une dose | `GET …/medications`, `PUT /events/{id}` |
| H2.15 à H2.17 Fiche médicament | `GET /medication-presets`, `POST`, `PUT`, `DELETE …/medications` |
| H2.19 Les mesures passées | `GET …/trends?chart=temperature` |
| H2.20, H2.21 Congeler une poche | `quickEntry` de `…/today` (`freezerNextReference`, `freezerLastQuantityMl`, parents seulement, aussi sur une fiche adulte) ou `GET …/freezer` (`nextReference`, `lastQuantityMl`), `POST …/freezer/bags` |
| H3.1, H3.2 Journal, jour | `GET …/journal/day` |
| H3.3 Semaine | `GET …/journal/period?view=week` |
| H3.4 Mois | `GET …/journal/period?view=month` |
| H3.5 Une entrée | données de `journal/day` ; `PATCH`, `DELETE /events/{id}` |
| H4.1 à H4.3, H4.5 Tendances | `GET …/trends`, `PATCH …/display-preferences` |
| H4.4 Un graphique en grand | `GET …/trends?chart=…` |
| H4.6, H4.7 Croissance | `GET`, `POST …/growth`, `PUT`, `DELETE …/growth/{id}` ; référence : `PATCH …/persons/{p}` |
| H5.1 Le foyer | `GET /households/{h}`, `DELETE …/invitations/{id}` |
| H5.3 Profil d'un enfant | `PATCH …/persons/{p}` |
| H5.5, H5.6, H5.13 Un membre | `GET /households/{h}`, `DELETE …/members/{accountId}` |
| H5.9 à H5.12, H5.20 à H5.25 Congélateur | `GET …/freezer`, `GET …/thaw-plan`, `PATCH`, `…/discard`, `…/thaw`, `…/unthaw` |
| H6.1, H6.2 Réglages | `GET /me`, `GET /households/{h}` (plage de nuit, parents), `POST /auth/logout-others`, `POST /auth/logout` |
| H6.4 Plage de nuit | `GET`, `PATCH /households/{h}` (parents) |
| H6.5, H6.6 Unités, apparence, langue | `PATCH /me` |
| H6.7 Mot de passe | `POST /me/password` |
| H6.8 Données | `GET /me` (`healthConsentAt`), `GET /households/{h}/export` (parents) ; retirer le consentement : H6.11 |
| H6.9, H6.10 Aide, à propos | rien (e-mail pré-rempli, textes de l'app) |
| H6.11 Supprimer le compte | `GET /households/{h}` (reste-t-il un autre parent ? parents), `GET …/export` (parents), `POST /me/delete` |
| H8.1 à H8.3 Contractions | `GET …/today` (fiche adulte), `PUT /events/{id}`, `POST …/timer` (fin), `PATCH` (intensité), `DELETE` (annuler) |
| H8.4 à H8.6 Vue et Journal des contractions | `GET …/contractions` |
| H10.15 Web | les mêmes appels que la tablette |
| H10.17 Administration, vue d'ensemble | `GET /admin/overview`, `GET /admin/households` |
| H10.18 Serveur et annonce | `GET /admin/server`, `GET`, `PUT`, `DELETE /admin/announcement` (l'aperçu est fait par l'app) |
| H10.19 Comptes | `POST /admin/accounts/search`, `POST /admin/accounts/{id}/block`, `…/unblock`, `…/delete`, `GET /admin/actions` |
| Bannière d'annonce | `GET /announcement` |

## Codes d'erreur

| Code | HTTP | Quand |
|---|---|---|
| `VALIDATION_FAILED` | 400 | un champ manque ou n'a pas le bon format (`field` dit lequel) |
| `UNAUTHENTICATED` | 401 | pas de session, ou session expirée |
| `FORBIDDEN_ROLE` | 403 | un aidant appelle une route de parent, ou un non-admin une route `/admin` |
| `NOT_FOUND` | 404 | n'existe pas, ou foyer dont on n'est pas membre |
| `INVALID_CREDENTIALS` | 401 | e-mail ou mot de passe faux (sans dire lequel) |
| `EMAIL_NOT_VERIFIED` | 403 | connexion avant d'avoir confirmé l'adresse |
| `ACCOUNT_BLOCKED` | 403 | compte bloqué par l'administration |
| `TOO_MANY_ATTEMPTS` | 429 | limitation des tentatives : connexion, e-mail de confirmation (inscription ou renvoi, un par minute et par adresse), mot de passe actuel faux au changement de mot de passe ou à la suppression du compte (un seul compteur, partagé avec les actions d'administration) ; plus de 10 exports par compte en 15 minutes ; plus de 20 connexions de temps réel par compte |
| `PASSWORD_TOO_SHORT` | 400 | moins de 12 caractères |
| `CURRENT_PASSWORD_WRONG` | 400 | changement de mot de passe, suppression du compte |
| `CONSENT_REQUIRED` | 400 | inscription sans les deux cases cochées |
| `TOKEN_INVALID` | 410 | lien de confirmation ou de mot de passe expiré ou déjà utilisé |
| `INVITATION_INVALID` | 410 | invitation inconnue, expirée, utilisée ou annulée (même réponse dans tous les cas) |
| `ALREADY_MEMBER` | 409 | invitation vers un foyer dont on est déjà membre |
| `ALREADY_IN_HOUSEHOLD` | 409 | invitation acceptée par un compte dont le foyer n'est pas vide (un foyer par compte en v1.0) |
| `LAST_PARENT` | 409 | retirer le dernier parent |
| `FEATURE_DISABLED` | 409 | saisie d'un type désactivé pour la personne |
| `TIMER_LIMIT_REACHED` | 409 | troisième minuteur pour la même personne, ou deuxième tétée en cours |
| `TIMER_NOT_RUNNING` | 409 | action de minuteur sur une saisie terminée |
| `EVENT_TIMES_INVALID` | 400 | fin avant le début, saisie à plus de 5 minutes dans le futur |
| `EVENT_ID_CONFLICT` | 409 | `PUT` d'un identifiant existant pour une autre personne ou un autre type |
| `FREEZER_REFERENCE_TAKEN` | 409 | numéro déjà donné à une autre poche du foyer (un numéro ne sert qu'une fois, comme la 0.20) |
| `FREEZER_BAG_NOT_FROZEN` | 409 | décongeler, modifier ou jeter une poche qui n'est plus au congélateur (ou périmée) |
| `FREEZER_UNDO_UNAVAILABLE` | 409 | annuler une décongélation : poche pas décongelée, plus d'une heure après, ou date limite passée (ajouté par B-110) |
| `ADMIN_PASSWORD_WRONG` | 400 | bloquer, débloquer ou supprimer un compte |
| `ADMIN_ACCOUNT_PROTECTED` | 409 | bloquer ou supprimer un compte administrateur (ajouté par B-114) |
| `CLIENT_HEADER_MISSING` | 403 | requête autre que `GET`, `HEAD` ou `OPTIONS` sans `X-Requested-With: serelina` (ajouté par B-101, squelette du backend) |
| `METHOD_NOT_ALLOWED` | 405 | méthode HTTP non prévue sur une adresse qui existe (B-101) |
| `REQUEST_TOO_LARGE` | 413 | corps de requête de plus de 256 Kio (ajouté par P-16) |
| `INTERNAL_ERROR` | 500 | erreur non prévue ; le détail n'est que dans les logs, retrouvé par `X-Request-Id` (B-101) |
| `SERVICE_UNAVAILABLE` | 503 | serveur pas prêt : base injoignable ou arrêt en cours (B-101) |
| `ALREADY_BORN` | 409 | jour J d'un enfant déjà né (B-106) |
| `ORIGIN_NOT_ALLOWED` | 403 | temps réel ouvert avec le cookie sans en-tête `Origin` du site de Serelina (B-107) |
| `MEDICATION_ALREADY_EXISTS` | 409 | la personne a déjà une fiche active pour ce nom suggéré ou ce nom (B-108) : la modifier plutôt |

Dans le code, la liste est `ErrorCode` (`serelina/shared/api-contract`) ; `ErrorCodeTest` échoue si un code est renommé, supprimé ou change de statut.

## Écarts entre le design et le modèle

En reliant chaque écran à ses appels, quelques écarts sont apparus.

**Dessinés, mais absents du modèle de B-003** (revus avec Thomas le 2026-12-09 ; `base-de-donnees.md` est à jour) :

1. **Le nom du foyer** (« Foyer de Thomas », « Le foyer de Léa », H7.3 quinquies, H5.1) : **pas de nom stocké** (décision de Thomas). Chaque compte a un seul foyer, il n'y a donc rien à distinguer. Le titre « Le foyer de Léa » se compose à l'affichage à partir des prénoms des enfants (« Le foyer de Thomas » tant qu'il n'y a pas d'enfant). B-011 retire la ligne « Nom du foyer » de H7.3 quinquies.
2. **La référence OMS d'un enfant de sexe « non précisé »** : l'écran existe (H4.7, « Quelle référence ? », demandé une seule fois dans Croissance), mais la fiche de l'enfant (H5.3) n'a pas de ligne pour la changer ensuite. **Retenu** (Thomas, 2026-12-09) : ajouter `persons.growth_reference` (`female`, `male` ou vide), rempli par H4.7 ; B-011 ajoute à la fiche H5.3 une ligne « Courbes OMS : filles · garçons », visible seulement quand le sexe est « non précisé ».
3. **Le type d'annonce** (info, maintenance, nouvelle version, H10.18) : la 0.20 n'a qu'une annonce, un texte en français et en anglais, sans type. **Retenu** : pas de type en v1.0 ; B-011 retire le sélecteur de l'écran d'annonce.
4. **Les unités** : le serveur stocke tout en métrique et le client convertit, c'est acquis. Il faut seulement garder le choix d'affichage du compte, pour qu'il suive sur tous ses appareils : `accounts.units` (`metric` ou `imperial`) existe déjà. L'écran H6.5 propose trois choix séparés (volume, poids, température). **Retenu** : un seul choix, métrique ou impérial ; B-011 simplifie l'écran. Rien à ajouter au schéma.

**À revoir dans le design** (pour B-011, aucun appel prévu en v1.0) :

- **L'heure de naissance** (« Date et heure », H7.10) : seule la date compte, pour l'âge comme pour les courbes OMS (confirmé par Thomas). B-011 retire l'heure de l'écran.
- **La ligne « Photo · aucune » du profil d'un enfant** (`HF-Foyer`, écran H5.3) : à supprimer. **Jamais de photo d'enfant dans Serelina** (règle de Thomas, 2026-12-09).
- **Rendez-vous, premières fois, diversification** : « Vaccin 4 mois » dans « À venir » (H1.2, H1.9), les cercles du mois (H3.4), la diversification dans les fonctions (H6.3). Ils peuvent rester dessinés, mais ils ne sont pas dans la v1.0 (P-01 à P-03) : l'API v1.0 ne les sert pas, et B-011 les marque « après la v1.0 » sur les écrans.
- **L'administration suppose SQLite** (l'API, elle, suit le modèle PostgreSQL ; B-011 aligne les écrans sur les appels `/admin` ci-dessus) : « Base 1,8 Go · 128 fichiers SQLite », taille et version par foyer, « Foyer #0042 » et « Compte #0187 » (des numéros courts que le modèle n'a pas), « une base par foyer » dans Données (H6.8), « cron sur la machine » (H10.18).

## Conséquences

- **B-003** : écrit dans `base-de-donnees.md` (section « Ajouts du 2026-12-09 (B-006) ») : `persons.growth_reference`, un foyer par compte, pas de nom de foyer.
- **B-101 (squelette)** : le module partagé (formats, codes d'erreur), l'authentification par cookie ou jeton, le format d'erreur, la connexion temps réel et `LISTEN` / `NOTIFY`, la génération OpenAPI et sa page.
- **B-103 à B-114** : chaque carte implémente sa partie de ce contrat ; B-112 écrit les règles des cartes d'Aujourd'hui et des Tendances, et porte la logique de sommeil de la 0.20 sur le serveur.
- **B-011 (adapter le design)** : la liste « À revoir dans le design » ci-dessus.

## Décisions de Thomas (2026-12-09)

1. **Une seule API, les mêmes contrats pour tous les clients.**
2. **Temps réel dans le MVP** (WebSocket, avis de changement).
3. **Jamais de photo d'enfant.**
4. **OpenAPI généré à partir du code** (B-101), jamais écrit à la main.
5. **Pas d'heure de naissance, seulement la date.**
6. **Dates en UTC, et un fuseau par foyer** : le serveur découpe les jours avec le fuseau du foyer, le client affiche dans ce fuseau.
7. **Prochain sommeil et suggestion : la logique de la 0.20 portée sur le serveur**, telle quelle, même imparfaite (B-112).
8. **Pas de nom de foyer, pas de type d'annonce, une seule préférence d'unités** (métrique ou impérial) ; **référence OMS** gardée dans la fiche de l'enfant.
9. **Ce qui n'est pas dans la v1.0 peut rester dessiné** (rendez-vous, premières fois, diversification), sans appel dans l'API v1.0.
