# E-mails transactionnels (B-115)

Ce que la v1.0 envoie par e-mail, comment, et ce que les cartes suivantes doivent en faire.
Code : `serelina/backend/app/src/main/kotlin/fr/candelaresi/serelina/app/mail/`.

## Les deux e-mails

| Modèle | Quand | Lien | Durée du lien | Carte qui l'envoie |
|---|---|---|---|---|
| `verify` · « Confirmez votre adresse e-mail » | après l'inscription, ou quand le parent redemande le lien | `<webOrigin>/verify-email#token=…` | 24 heures | B-103 (comptes et connexion par e-mail) |
| `reset` · « Choisissez un nouveau mot de passe » | après « Mot de passe oublié ? » (écran de connexion H7.9, ou écran du mot de passe dans les Réglages H6.7), seulement si l'adresse a un compte | `<webOrigin>/reset-password#token=…` | 1 heure | B-104 (mot de passe oublié) |

- **En français et en anglais**, selon `accounts.language` (une valeur inconnue donne l'anglais).
- **Texte brut**, comme la 0.20 : lisible partout, sans image ni pisteur. Un e-mail HTML pourra venir après la v1.0.
- Chaque e-mail dit quoi faire, combien de temps marche le lien, et quoi faire si on n'a rien demandé. Le texte du mot de passe oublié annonce que les autres appareils seront déconnectés (B-104).
- **Même vocabulaire que les écrans** (`design/canvas/HF-Onboarding.dc.html`, `HF-Onboarding-3.dc.html`) : « terminer la création de votre compte » (H7.2 bis), « choisir un nouveau mot de passe », « valable 1 heure et ne sert qu'une fois », « par sécurité, vos autres appareils … déconnectés » (H7.12 à H7.14). Vouvoiement, sans accord au masculin ou au féminin (le parent n'a pas de genre dans l'app). Signature « Serelina », sans capitales (seul le logotype en a).
- **Les comptes repris de la 0.20** ne reçoivent aucun e-mail de confirmation : ils sont créés confirmés (`migration-0.20.md`).
- Aucun autre e-mail : ni rappel, ni invitation (lien ou QR code, B-105), ni alerte de poche. La seule autre alerte, « la sauvegarde a échoué », part du script de sauvegarde, pas de l'API (B-116).
- Les durées viennent de `EmailLinkValidity` (`backend/domain`) : l'e-mail et la date d'expiration du jeton lisent la même valeur.

## Comment ils partent

- **En arrière-plan** (`TransactionalEmails`) : la route répond tout de suite. « Mot de passe oublié » met donc le même temps à répondre que l'adresse existe ou non, et un serveur SMTP lent ne bloque aucune requête.
- **Deux envois à la fois au plus**, délais SMTP de 15 secondes. À l'arrêt de l'app, les envois en cours ont 20 secondes pour finir.
- **Pas de nouvel essai, pas de file d'attente** : un envoi raté est loggé `mail.failed` en ERROR ; le parent redemande le lien depuis l'app. Le jeton ne quitte jamais la mémoire.
- **Logs** : `mail.sent` et `mail.failed`, avec le modèle, la langue et la durée. Jamais l'adresse, le prénom, le lien ni le message du serveur SMTP (`logs.md`).
- **Le jeton est après le `#`** : cette partie du lien n'est jamais envoyée à un serveur (ni le nôtre, ni Cloudflare), donc elle n'apparaît dans aucun log d'accès. La page lit le jeton et l'envoie à l'API. Format accepté : base64url, 22 caractères au moins (128 bits).
- **SMTP** : Jakarta Mail (Angus). `TLS` (465) ou `STARTTLS` obligatoire (587), certificat vérifié, jamais d'identifiant en clair. `NONE` n'est permis que sans identifiant, pour Mailpit en local. Expéditeur « Serelina », en-têtes `Auto-Submitted: auto-generated` et `Content-Language`.

## En local et dans les tests

- `docker compose up` lance **Mailpit** : les e-mails sont visibles sur http://localhost:8025 et ne partent jamais vers Internet. Tant que B-103 (comptes et connexion par e-mail) n'est pas faite, aucune route n'envoie d'e-mail : la boîte reste vide.
- Tests (`backend/app/src/test/.../mail/`) : un faux expéditeur en mémoire (`InMemoryEmailSender`, avec `lastTokenFor(adresse)` pour suivre un lien), et un vrai serveur SMTP en mémoire (GreenMail) pour vérifier ce que le parent reçoit et qu'avec `TLS` ou `STARTTLS` l'app ne parle jamais en clair.

## Ce que les cartes suivantes doivent faire

- **B-103 (comptes et connexion par e-mail)** : « Renvoyer l'e-mail » est grisé 60 secondes à l'écran (H7.2 bis) et `POST /auth/verify-email/resend` n'accepte qu'un envoi par minute (`api.md`) : la limite est côté serveur, pas dans `TransactionalEmails`.
- **B-103 (comptes et connexion par e-mail)** et **B-104 (mot de passe oublié)** : tirer un jeton de 32 octets au hasard (`SecureRandom`), l'encoder en base64url sans `=`, n'en stocker que le SHA-256 dans `email_tokens`, avec `expires_at = maintenant + EmailLinkValidity.X`, puis appeler `deps.emails.sendAddressVerification(...)` ou `sendPasswordReset(...)`. Les tests lisent le lien avec `InMemoryEmailSender.lastTokenFor`.
- **B-116 (déploiement de la v1 sur le VPS)** : remplir `mail` dans le Secret des options (le même fournisseur SMTP que la 0.20 convient), et régler SPF, DKIM et DMARC du domaine d'expédition pour que les e-mails n'arrivent pas en spam (« trou sans carte » du handover).
- **Les pages `/verify-email` et `/reset-password`** : à prévoir côté clients. Voir la question ouverte ci-dessous.

## Question ouverte

Le design a déjà choisi comment le lien s'ouvre : **directement dans l'app** par un lien universel iOS ou un App Link Android, **sinon sur le site** (planches Onboarding 2 bis, H7.2 bis et H7.13). Ce qui reste ouvert : le web vient après Android et iOS (décision du 14 décembre), donc le repli « sur le site » n'existe pas à la sortie des apps. Il faudra au moins, sur `serelina.candelaresi.fr`, les fichiers qui déclarent les liens d'app (`/.well-known/assetlinks.json`, `/.well-known/apple-app-site-association`) et une petite page pour qui ouvre le lien sans l'app. À régler avec les cartes des écrans du compte ; le format du lien ne change pas.

## À trancher par Thomas

- **Un troisième e-mail ?** `api.md` (`POST /auth/signup`) prévoit qu'une inscription sur une adresse déjà **confirmée** envoie un e-mail « vous avez déjà un compte », pour ne pas révéler quelles adresses sont inscrites. Le design et le backlog disent « deux e-mails seulement » (`design/decisions.md`, Recap-Compte, Recap-Produit). Cette PR n'en fait que deux. Avant B-103 (comptes et connexion par e-mail), choisir : ajouter ce troisième modèle (court, avec le lien « Mot de passe oublié »), ou ne rien envoyer (l'écran « Confirmer l'adresse » s'affiche quand même et aucun e-mail n'arrive ; l'adresse reste secrète, le parent est perdu).
- **Changer d'adresse e-mail** : l'écran n'existe pas (`audit-design.md`, « Modifier son prénom ou son e-mail »). S'il est décidé, la nouvelle adresse doit être confirmée : le modèle `verify` actuel parle de « création de votre compte » et ne convient pas tel quel.
