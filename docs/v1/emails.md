# E-mails transactionnels (B-115)

Ce que la v1.0 envoie par e-mail, comment, et ce que les cartes suivantes doivent en faire.
Code : `serelina/backend/app/src/main/kotlin/fr/candelaresi/serelina/app/mail/`.

## Les deux e-mails

| Modèle | Quand | Lien | Durée du lien | Carte qui l'envoie |
|---|---|---|---|---|
| `verify` · « Confirmez votre adresse e-mail » | après l'inscription, ou quand le parent redemande le lien | `<webOrigin>/verify-email#token=…` | 24 heures | B-103 (comptes et connexion par e-mail) |
| `reset` · « Choisissez un nouveau mot de passe » | après « Mot de passe oublié », seulement si l'adresse a un compte | `<webOrigin>/reset-password#token=…` | 1 heure | B-104 (mot de passe oublié) |

- **En français et en anglais**, selon `accounts.language` (une valeur inconnue donne l'anglais).
- **Texte brut**, comme la 0.20 : lisible partout, sans image ni pisteur. Un e-mail HTML pourra venir après la v1.0.
- Chaque e-mail dit quoi faire, combien de temps marche le lien, et quoi faire si on n'a rien demandé. Le texte du mot de passe oublié annonce que les autres appareils seront déconnectés (B-104).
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

- **B-103 (comptes et connexion par e-mail)** et **B-104 (mot de passe oublié)** : tirer un jeton de 32 octets au hasard (`SecureRandom`), l'encoder en base64url sans `=`, n'en stocker que le SHA-256 dans `email_tokens`, avec `expires_at = maintenant + EmailLinkValidity.X`, puis appeler `deps.emails.sendAddressVerification(...)` ou `sendPasswordReset(...)`. Les tests lisent le lien avec `InMemoryEmailSender.lastTokenFor`.
- **B-116 (déploiement de la v1 sur le VPS)** : remplir `mail` dans le Secret des options (le même fournisseur SMTP que la 0.20 convient), et régler SPF, DKIM et DMARC du domaine d'expédition pour que les e-mails n'arrivent pas en spam (« trou sans carte » du handover).
- **Les pages `/verify-email` et `/reset-password`** : à prévoir côté clients. Voir la question ouverte ci-dessous.

## Question ouverte

Les liens ouvrent une page de `serelina.candelaresi.fr`, mais le web vient après Android et iOS (décision du 14 décembre). Il faudra soit une petite page web pour ces deux liens dès la sortie des apps, soit des liens d'app (App Links Android, Universal Links iOS) sur ce domaine qui ouvrent directement l'app. À trancher avec les cartes des écrans du compte ; le format du lien ne change pas dans les deux cas.
