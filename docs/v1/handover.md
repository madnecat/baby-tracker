# Handover — où on en est (2026-12-14, après B-102)

## Où on en est

- **Lot 0 (cadrage v1.0)** : B-001 à B-010 faits et mergés (PR #26 : migration, tests, plan ; PR #27 : audit des écrans). B-011 (adapter le design) attend le travail sur le front (décision de Thomas du 2026-12-14). Les décisions de Thomas sont dans les sections « Décisions de Thomas » de chaque doc de `docs/v1/`, et résumées plus bas.
- **B-101 (squelette du backend) : fait**, PR #28 mergée le 2026-12-14. Le dossier `serelina/` existe : build Gradle (JDK 25, Kotlin 2.5.0, Ktor 3.6.2, PostgreSQL 18.7), options JSON, logs JSON, `/health/live` et `/health/ready` (port 8081), codes d'erreur stables, `GET /v1/version`, OpenAPI sur `/docs`, 37 tests, CI `serelina-ci.yml`, Dependabot, skill `serelina-backend`. Mode d'emploi : `serelina/README.md`.
- **Reporté de B-101** (ces points ont besoin des tables) :
  - migrations Flyway, `/health/ready` qui vérifie la version du schéma, builders de données fictives (`testFixtures`) et foyer de démo → **faits en B-102** ;
  - authentification par cookie (web) ou jeton (apps) → **B-103** (comptes et connexion par e-mail) ;
  - temps réel (WebSocket `/live`, `LISTEN` / `NOTIFY`) et sa vérification d'origine → **B-107** (saisies et minuteurs).
- **Pas encore fait** : la décision du jalon J1 « on continue en Kotlin » (case de la PR #28, pas cochée), et `./gradlew check` sur le PC de Thomas.
- **B-102 (schéma de la base) : fait**, PR #33 mergée le 2026-12-14 (après une relecture qui a resserré la règle par ligne : les exceptions du compte et du lien ne valent que pour la lecture). Trois migrations Flyway (`V001` niveau central, `V002` données des foyers, `V003` règle par ligne), commande `app migrate` et service `migrate` de docker compose, `/health/ready` qui vérifie le schéma, builders `TestData` et foyer de démo (`./gradlew :backend:persistence:loadDemoHousehold`), 37 tests de plus. Le détail : section « Fait en B-102 » de `base-de-donnees.md`.
- **Prochaine carte : B-115 (e-mails transactionnels)** et B-116 (déploiement de la v1 sur le VPS) ; en parallèle C-201 (projet Kotlin Multiplatform). Voir `plan.md`.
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
- **Trous sans carte** : fournisseur d'e-mail et anti-spam (SPF/DKIM/DMARC) ; alerte « la sauvegarde n'a jamais tourné » ; comportement hors réseau ; version minimale des apps ; mécanisme de déploiement depuis un dépôt public.
- **Plus gros risque** : que le projet ne sorte jamais (3 technos nouvelles, seul, avec un bébé).
