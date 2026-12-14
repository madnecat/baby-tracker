# Handover — où on en est (2026-12-14, après B-115)

## Où on en est

- **Lot 0 (cadrage v1.0)** : B-001 à B-010 faits et mergés (PR #26 : migration, tests, plan ; PR #27 : audit des écrans). B-011 (adapter le design) attend le travail sur le front (décision de Thomas du 2026-12-14). Les décisions de Thomas sont dans les sections « Décisions de Thomas » de chaque doc de `docs/v1/`, et résumées plus bas.
- **B-101 (squelette du backend) : fait**, PR #28 mergée le 2026-12-14. Le dossier `serelina/` existe : build Gradle (JDK 25, Kotlin 2.5.0, Ktor 3.6.2, PostgreSQL 18.7), options JSON, logs JSON, `/health/live` et `/health/ready` (port 8081), codes d'erreur stables, `GET /v1/version`, OpenAPI sur `/docs`, 37 tests, CI `serelina-ci.yml`, Dependabot, skill `serelina-backend`. Mode d'emploi : `serelina/README.md`.
- **Reporté de B-101** (ces points ont besoin des tables) :
  - migrations Flyway, `/health/ready` qui vérifie la version du schéma, builders de données fictives (`testFixtures`) et foyer de démo → **faits en B-102** ;
  - authentification par cookie (web) ou jeton (apps) → **B-103** (comptes et connexion par e-mail) ;
  - temps réel (WebSocket `/live`, `LISTEN` / `NOTIFY`) et sa vérification d'origine → **B-107** (saisies et minuteurs).
- **Pas encore fait** : la décision du jalon J1 « on continue en Kotlin » (case de la PR #28, pas cochée), et `./gradlew check` sur le PC de Thomas.
- **B-102 (schéma de la base) : fait**, PR #33 mergée le 2026-12-14 (après une relecture qui a resserré la règle par ligne : les exceptions du compte et du lien ne valent que pour la lecture). Trois migrations Flyway (`V001` niveau central, `V002` données des foyers, `V003` règle par ligne), commande `app migrate` et service `migrate` de docker compose, `/health/ready` qui vérifie le schéma, builders `TestData` et foyer de démo (`./gradlew :backend:persistence:loadDemoHousehold`), 37 tests de plus. Le détail : section « Fait en B-102 » de `base-de-donnees.md`.
- **B-115 (e-mails transactionnels) : fait**, PR #36 mergée le 2026-12-14. **Trois** e-mails, FR et EN, en texte brut : confirmation d'adresse, mot de passe oublié, et « vous avez déjà un compte » (inscription sur une adresse déjà confirmée, **décision de Thomas du 14 déc.** : l'inscription répond toujours pareil, et seul le titulaire de la boîte apprend que le compte existe). Envoi SMTP en arrière-plan (`TransactionalEmails`), jetons (`EmailToken`), durées (`EmailLinkValidity`), logs `mail.*`, Mailpit en local (http://localhost:8025). Version de l'app 0.3.0. Le détail et ce que B-103, B-104 et B-116 doivent en faire : `emails.md`.
- **Reporté de B-115** : les routes qui envoient les e-mails → B-103, B-104 ; réglages SMTP de prod et SPF / DKIM / DMARC → B-116. Les planches Onboarding et Recap-Compte disent encore « deux e-mails » (`design/todo.md`, B-011).
- **Sans carte, à ajouter au board** : les liens des e-mails s'ouvrent dans l'app (App Links Android, Universal Links iOS), ce qui demande sur `serelina.candelaresi.fr` les fichiers `/.well-known/assetlinks.json` et `/.well-known/apple-app-site-association`, et une petite page de secours (app pas installée, ou client mail qui ouvre le lien dans son navigateur). À livrer avec les apps, pas avec le web. Proposition : une carte « Liens d'app et page de secours » dans le lot des apps.
- **Processus de carte** (Thomas, 2026-12-14) : carte « en cours », relecture du contexte, PR prête (pas brouillon), deux relectures en parallèle (technique et ADR ; design, avec corrections), carte « done » et handover après le merge. Skill du compte : `serelina-carte`.
- **Prochaine carte : B-103 (comptes et connexion par e-mail)**, dont toutes les dépendances sont faites (B-102, B-115) ; ou B-116 (déploiement de la v1 sur le VPS), dont le texte dans `backlog.md` parle encore de k3s alors que le VPS tourne en Docker Compose (à trancher en la commençant). En parallèle C-201 (projet Kotlin Multiplatform). Voir `plan.md`.
- La 0.20 tourne sur le **VPS** (Docker Compose), pas sur le Pi : le skill `deploy` du dépôt est à mettre à jour.

## L'environnement de Thomas

- **Mac** : le dépôt est dans `~/Documents/workspace/baby-tracker`, ouvert dans VS Code ; Docker Desktop installé. Pour lancer la v1 : `cd serelina && docker compose up --build`, puis http://localhost:8090/docs.
- **PC Windows** : IntelliJ prévu pour le Kotlin ; Docker Desktop (WSL 2) pour les tests.
- **Pour Claude** : le shell qui travaille dans le dossier local de Thomas n'atteint pas GitHub (refusé par le proxy). On code dans un clone cloud, on pousse une branche et on ouvre la PR ; Thomas fait `git pull` de son côté.
- Le build Docker complet ne passe pas dans le conteneur cloud de Claude (réseau) : il est vérifié par la CI au merge.

## Les décisions du 2026-12-14, en bref

- **Migration** : comptes repris créés complets (adresse confirmée, consentement santé enregistré, mot de passe de la 0.20 gardé) ; pas de verrou dans la 0.20, vérification à J + 1 ; tétées « les deux côtés » sans répartition ; notes des températures et sorties non reprises ; pas de date de fin annoncée pour la 0.20, bandeau manuel le moment venu.
- **Tests** : Docker Desktop (WSL 2) sur le PC ; données fictives générées, jamais de copie de la prod.
- **Plan** : ordre et cartes à ajouter acceptés ; comptes stores personnels, statut DSA « non professionnel » ; **Android et iOS en priorité, le web ensuite** ; règles de recalage et ordre des coupes adoptés.

## Critique d'ensemble, à discuter plus tard

- **Coupes possibles pour le MVP** : un seul pod backend ; temps réel par étapes (même contrat) ; admin minimale ; trancher le rôle du web (vrai client ou coupé).
- **Trous sans carte** : anti-spam du domaine d'expédition (SPF/DKIM/DMARC, rattaché à B-116 dans `emails.md`) ; liens d'app et page de secours (voir plus haut) ; alerte « la sauvegarde n'a jamais tourné » ; comportement hors réseau ; version minimale des apps ; mécanisme de déploiement depuis un dépôt public.
- **Plus gros risque** : que le projet ne sorte jamais (3 technos nouvelles, seul, avec un bébé).
