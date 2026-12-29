# E-mails transactionnels (B-115, B-118)

Ce que la v1.0 envoie par e-mail, comment, et ce que les cartes suivantes doivent en faire.
Code : `serelina/backend/app/src/main/kotlin/fr/candelaresi/serelina/app/mail/`.

## Les trois e-mails

| Modèle | Quand | Lien | Durée du lien | Carte qui l'envoie |
|---|---|---|---|---|
| `verify` · « Confirmez votre adresse e-mail » | après l'inscription, ou quand le parent redemande le lien | `<webOrigin>/verify-email#token=…` | 24 heures | B-103 (comptes et connexion par e-mail) |
| `reset` · « Choisissez un nouveau mot de passe » | après « Mot de passe oublié ? » (écran de connexion H7.9, ou écran du mot de passe dans les Réglages H6.7), seulement si l'adresse a un compte | `<webOrigin>/reset-password#token=…` | 1 heure | B-104 (mot de passe oublié) |
| `exists` · « Vous avez déjà un compte Serelina » | inscription sur une adresse qui a déjà un compte **confirmé** (`api.md`, `POST /auth/signup`) ; ajouté par Thomas le 14 décembre | `<webOrigin>/forgot-password` (sans jeton) | — | B-103 (comptes et connexion par e-mail) |

- **En français et en anglais**, selon `accounts.language` (une valeur inconnue donne l'anglais).
- **Deux versions dans chaque e-mail** (B-118) : le texte brut, et le même message en HTML aux couleurs de Serelina. La messagerie affiche celle qu'elle sait lire.
- Chaque e-mail dit quoi faire, combien de temps marche le lien, et quoi faire si on n'a rien demandé. Le texte du mot de passe oublié annonce que les autres appareils seront déconnectés (B-104).
- **Même vocabulaire que les écrans** (`design/canvas/HF-Onboarding.dc.html`, `HF-Onboarding-3.dc.html`) : « terminer la création de votre compte » (H7.2 bis), « choisir un nouveau mot de passe », « valable 1 heure et ne sert qu'une fois », « par sécurité, vos autres appareils … déconnectés » (H7.12 à H7.14). Vouvoiement, sans accord au masculin ou au féminin (le parent n'a pas de genre dans l'app). Signature « Serelina » dans la version texte, sans capitales (seul le logotype en a).
- **Les comptes repris de la 0.20** ne reçoivent aucun e-mail de confirmation : ils sont créés confirmés (`migration-0.20.md`).
- **Pourquoi `exists`** : l'inscription répond toujours `202`, pour ne pas révéler à un inconnu qu'une adresse est inscrite. Sans cet e-mail, le parent qui a oublié son compte attendrait un e-mail qui n'arrive jamais. C'est la pratique recommandée par l'OWASP.
- Aucun autre e-mail : ni rappel, ni invitation (lien ou QR code, B-105), ni alerte de poche. La seule autre alerte, « la sauvegarde a échoué », part du script de sauvegarde, pas de l'API (B-116).
- Les durées viennent de `EmailLinkValidity` (`backend/domain`) : l'e-mail et la date d'expiration du jeton lisent la même valeur.

## La version HTML (B-118)

Maquette : `design/canvas/HF-Emails.dc.html` (H11), validée par Thomas le 27 décembre.

- **Trois fichiers** : `EmailBody.kt` (les textes, dans `EmailBodies`, raccourcis là où le bouton remplace « ouvrez ce lien »), `EmailHtml` (la mise en page, la même pour les trois), `SmtpEmailSender` (assemble texte, HTML et bandeau). Changer un texte, c'est le changer dans `EmailTemplates` **et** dans `EmailBodies`.
- **Une seule image, le bandeau**, jointe à l'e-mail (`cid:`) : rien n'est téléchargé, donc aucun pisteur de notre part. Chez le fournisseur SMTP, le suivi des ouvertures et des clics doit rester désactivé : réécrits, les liens n'ouvriraient plus l'app. Bloquée, elle laisse place au mot « Serelina ». Elle vient de `design/assets/svg/serelina-bandeau-email.svg` (le logo horizontal sur fond sombre du design system), exportée en 960 × 188 dans `backend/app/src/main/resources/mail/banner.png`.
- **Tableaux et styles en ligne** : certaines messageries ignorent `<style>`, qui ne porte que le mode sombre et la largeur du bouton sur ordinateur.
- **Mode sombre** : nos couleurs dans les messageries qui lisent `prefers-color-scheme` (Mail sur iPhone et Mac). Gmail et Outlook peuvent recalculer les couleurs eux-mêmes ; le bandeau garde les siennes, son fond fait partie de l'image.
- **Le prénom est échappé** : il vient du parent et ne peut pas ajouter une balise. S'il ressemble à une phrase ou à un lien, l'e-mail dit seulement « Bonjour, » (P-16).
- **Le lien reste écrit en entier** sous le bouton, pour l'ouvrir sur un autre appareil.

## Comment ils partent

- **En arrière-plan** (`TransactionalEmails`) : la route répond tout de suite. Cela supprime l'écart de temps dû au SMTP entre une adresse connue et une inconnue ; le reste de la route doit faire le même travail dans les deux cas (B-103, B-104). Un serveur SMTP lent ne bloque aucune requête.
- **Deux envois à la fois au plus**, **100 en attente au plus** (au-delà : refusé, `mail.failed` raison `queue_full`). Délais SMTP de 15 secondes par opération réseau.
- **Pas de nouvel essai** : un envoi raté est loggé `mail.failed` en ERROR ; le parent redemande le lien depuis l'app. Le jeton n'est écrit ni sur disque ni dans une file durable : seul son hachage est en base.
- **À l'arrêt** : les envois en cours ou en attente ont 5 secondes pour partir ; les autres sont loggés `mail.failed` (raison `shutdown`) et abandonnés. Budget total : 20 s pour Ktor, puis 5 s : 25 s, sous les 30 s de `stop_grace_period` (docker compose) ; à garder sous ce délai au déploiement (B-116).
- **Logs** : `mail.sent` et `mail.failed`, avec le modèle, la langue, la durée et la raison. Jamais l'adresse, le prénom, le lien ni le message du serveur SMTP (`logs.md`).
- **Le jeton est après le `#`** : cette partie du lien n'est jamais envoyée à un serveur (ni le nôtre, ni Cloudflare), donc elle n'apparaît dans aucun log d'accès. La page lit le jeton et l'envoie à l'API. `EmailToken` fabrique le jeton (32 octets au hasard, base64url : 43 caractères), son hachage SHA-256 (pour `email_tokens.token_hash`) et vérifie le format (base64url, 22 caractères au moins).
- **SMTP** : Jakarta Mail (Angus). `TLS` (465) ou `STARTTLS` obligatoire (587), certificat vérifié, jamais d'identifiant en clair. `NONE` n'est permis que sans identifiant, pour Mailpit en local. Expéditeur « Serelina », en-têtes `Auto-Submitted: auto-generated` et `Content-Language`. Le nom annoncé au serveur (`EHLO`) et la fin du `Message-ID` sont le domaine d'expédition, jamais le nom de la machine.
- **Adresses en ASCII** : Jakarta Mail refuse une adresse avec accents (`élise@…`). B-103 doit valider les adresses avec la même règle, pour ne pas créer un compte qui ne pourra jamais être confirmé.

## En local et dans les tests

- `docker compose up` lance **Mailpit** : les e-mails sont visibles sur http://localhost:8025 et ne partent jamais vers Internet. Depuis B-103 (comptes et connexion par e-mail), l'inscription et « Renvoyer l'e-mail » y envoient leurs e-mails.
- Tests (`backend/app/src/test/.../mail/`) : un faux expéditeur en mémoire (`InMemoryEmailSender`, avec `lastTokenFor(adresse)` pour suivre un lien), et un vrai serveur SMTP en mémoire (GreenMail) pour vérifier ce que le parent reçoit qu'avec `TLS` ou `STARTTLS` l'app ne parle jamais en clair, et qu'un certificat non reconnu est refusé.

## Ce que les cartes suivantes doivent faire

- **B-103 (comptes et connexion par e-mail)** : « Renvoyer l'e-mail » est grisé 60 secondes à l'écran (H7.2 bis) et `POST /auth/verify-email/resend` n'accepte qu'un envoi par minute (`api.md`) : la limite est côté serveur, pas dans `TransactionalEmails`.
- **B-103 (comptes et connexion par e-mail)** et **B-104 (mot de passe oublié)** : `EmailToken.generate()`, ne stocker que `EmailToken.hash(jeton)` dans `email_tokens`, avec `expires_at = maintenant + EmailLinkValidity.X`, puis appeler `deps.emails.sendAddressVerification(...)`, `sendPasswordReset(...)` ou `sendAccountExists(...)`, avec des arguments nommés. Les tests lisent le lien avec `InMemoryEmailSender.lastTokenFor`.
- **B-104 (mot de passe oublié)** : `POST /auth/password-reset` limité à une demande par minute et par adresse (`api.md`), et même travail que le compte existe ou non (tirer et hacher un jeton dans les deux cas).
- **B-116 (déploiement de la v1 sur le VPS)** : remplir `mail` dans le Secret des options (le même fournisseur SMTP que la 0.20 convient), et régler SPF, DKIM et DMARC du domaine d'expédition pour que les e-mails n'arrivent pas en spam. **Fait** : `scripts/create-secrets.sh` et `operations.md` (étapes 5 et 8).

## Les liens d'app (C-215)

Un lien d'e-mail ou d'invitation s'ouvre **directement dans l'app** (lien universel sur iPhone, App Link sur Android). Quatre adresses : `/verify-email`, `/reset-password`, `/forgot-password`, `/invitation`. Si l'app n'est pas là, le lien ne mène nulle part pour l'instant : il se terminera dans l'app web, sur téléphone comme sur ordinateur, avec P-27 (Mettre l'app web en ligne). En dernier recours, il se colle dans l'app, dans « Une invitation ? ».

- **Comment le téléphone sait quelle app ouvrir** : l'app nomme le site (`clients/ios/Config/Serelina.entitlements`, `clients/android/src/release/AndroidManifest.xml`), et le site nomme l'app (`/.well-known/apple-app-site-association`, `/.well-known/assetlinks.json`). Il faut les deux. **iOS lit le fichier à l'installation de l'app**, par les serveurs d'Apple, qui le gardent jusqu'à un jour : le site doit être en ligne avant.
- **Le site** : ces deux fichiers et les pages légales (P-14), servis par un nginx dans k3s (`serelina/deploy/k3s/base/site.yaml` et `site/`). L'app web prendra sa place et devra les garder.
- **Dans l'app** : la coquille de chaque plateforme dépose l'adresse dans `ReceivedLinks` ; `AppLink.parse` la lit et `AreaStack.openLink` ouvre l'écran, que l'app soit fermée ou déjà ouverte.
- **Versions de test** : elles ne reçoivent pas les vrais liens. Celle de l'iPhone répond à `serelina-dev://open/…` ; `serelina/tools/essai-liens.py` en fabrique. L'app publiée répond aussi à `serelina://open/…`, pour un bouton « Ouvrir dans l'app » de l'app web : dans Safari, un lien https vers le site où l'on est déjà n'ouvre pas l'app.
- **Vérifier** : `.github/scripts/site-test.sh` (joué par la CI ; avec une adresse, il vérifie le site en ligne).
- **Pas encore fait, avec C-214 (Stores)** : l'empreinte de la clé de signature de Google Play dans `assetlinks.json` (d'ici là, un lien n'ouvre pas l'app Android).

## Reste à trancher

- **Changer d'adresse e-mail** : l'écran n'existe pas (`audit-design.md`, « Modifier son prénom ou son e-mail »). S'il est décidé, la nouvelle adresse doit être confirmée : le modèle `verify` actuel parle de « création de votre compte » et ne convient pas tel quel.
