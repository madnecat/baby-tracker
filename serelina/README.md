# Serelina v1.0

Le backend et les apps de la v1.0. La 0.20 est à la racine du dépôt et n'est pas touchée.
Les décisions sont dans [`docs/v1/`](../docs/v1/) : techno ([ADR-001](../docs/v1/adr-001-backend.md)), [architecture](../docs/v1/architecture.md), [logs](../docs/v1/logs.md), [tests](../docs/v1/tests.md), [contrat d'API](../docs/v1/api.md).

## Lancer la v1 en local

Il faut Docker (Docker Desktop sur Mac et Windows). Depuis ce dossier :

```sh
docker compose up --build
```

| Quoi | Adresse |
|---|---|
| API | http://localhost:8090/v1/version |
| Page de l'API (OpenAPI, générée à partir du code ; en local seulement, option `apiDocs`) | http://localhost:8090/docs |
| Sondes de santé | http://localhost:8091/health/live, http://localhost:8091/health/ready |
| PostgreSQL (compte `postgres`, mot de passe `local-superuser-password`) | `localhost:5433`, base `serelina` |

Au démarrage, le service `migrate` joue les migrations de la base (compte propriétaire `serelina_owner`), puis l'API démarre : c'est le même ordre qu'en prod, où un Job de k3s joue les migrations avant les pods (B-116).

Les ports ne gênent pas la 0.20 (8099) et n'écoutent que sur la machine (`127.0.0.1`). La base vit dans un volume jetable : `docker compose down -v` l'efface. **Données fictives seulement**, jamais de copie de la prod.

### Les e-mails

En local, l'API envoie ses e-mails (confirmation d'adresse, mot de passe oublié) à **Mailpit**, un faux serveur qui les garde sans rien envoyer : on les lit sur http://localhost:8025. Le détail : [`docs/v1/emails.md`](../docs/v1/emails.md).

### Les scénarios Postman

Des scénarios de bout en bout (inscription, connexion, mots de passe, cas d'erreur), qui lisent les e-mails dans Mailpit : à importer dans Postman ou à lancer avec `docker compose run --rm scenarios`. La CI les joue tous à chaque PR. Mode d'emploi : [`docs/v1/postman/README.md`](../docs/v1/postman/README.md).

### Le foyer de démo

Un foyer entièrement fictif (deux parents, un aidant, un bébé de 7 semaines, une semaine de saisies, une vitamine D, des poches au congélateur), pour essayer l'app à la main. Avec la base de docker compose lancée :

```sh
docker compose up -d
./gradlew :backend:persistence:loadDemoHousehold
```

Pour remettre tout à zéro et recharger ce foyer d'un coup : `sh local/demo-reset.sh` (depuis ce dossier ; efface la base locale). Pour s'en servir depuis un vrai iPhone : `SERELINA_LISTEN=0.0.0.0 sh local/demo-reset.sh`, sinon l'API n'écoute que sur l'ordinateur et l'iPhone ne la joint pas.

Pour voir une saisie arriver en direct sur une app connectée à ce foyer : `./gradlew :backend:persistence:saisieDemo` note une couche pipi pour Ilona, au nom de Dany, par l'API de cette machine (localhost seulement).

On s'y connecte (`POST /v1/auth/login`, ou depuis la page http://localhost:8090/docs) avec `camille.demo@example.test`, `dany.demo@example.test` (parents) ou `gaby.demo@example.test` (aidant), mot de passe **`serelina-demo-2026`** (fictif, seulement pour la base locale).

Pour essayer l'administration (`/v1/admin/…`), créer `admin.demo@example.test` (même mot de passe) : `docker compose exec -T db psql -U postgres -d serelina < local/admin-demo.sql`.

Il ne se charge que dans une base locale. Pour repartir de zéro : `docker compose down -v`, puis les deux commandes.

## La base de données

Le schéma est décrit dans [`docs/v1/base-de-donnees.md`](../docs/v1/base-de-donnees.md). Les migrations sont des fichiers SQL numérotés dans [`backend/persistence/src/main/resources/db/migration`](backend/persistence/src/main/resources/db/migration) :

| Fichier | Contenu |
|---|---|
| `V001__niveau_central.sql` | comptes, sessions, liens envoyés par e-mail, tentatives de connexion, administration, sauvegardes |
| `V002__donnees_des_foyers.sql` | foyers, personnes, membres, invitations, fonctions, saisies, médicaments, croissance, congélateur, préférences |
| `V003__isolation_des_foyers.sql` | la règle par ligne : une transaction ne voit que le foyer qu'elle a déclaré |

- **Un fichier mergé n'est jamais modifié** : pour corriger, on ajoute `V004__….sql`. La CI refuse une PR qui modifie une migration déjà sur `main`.
- **Lancer les migrations à la main** : `app migrate`, avec un fichier d'options dont le compte est `serelina_owner` (exemple : [`local/options-migrate.json`](local/options-migrate.json)).
- **Lire ou écrire les données d'un foyer** : toujours dans `database.inHousehold(foyer) { … }`. Sans ça, les tables d'un foyer paraissent vides.
- **`/health/ready`** répond `503` tant que la base n'a pas joué toutes les migrations que l'app connaît.

## Tests

```sh
./gradlew check -Pserelina.clients=false      # macOS, Linux
gradlew.bat check -Pserelina.clients=false    # Windows
```

Il faut Docker qui tourne (les tests lancent un vrai PostgreSQL avec Testcontainers). Le JDK 25 est téléchargé tout seul par Gradle s'il n'est pas installé. Rapport de couverture : `./gradlew koverHtmlReport`, puis `build/reports/kover/html/index.html` dans chaque module.

La CI (`.github/workflows/serelina-ci.yml`) lance la même commande à chaque PR qui touche `serelina/`, puis construit l'image, la lance avec `docker compose` et joue les scénarios Postman. Au merge dans `main`, elle publie aussi l'image dans GHCR (`ghcr.io/madnecat/serelina-backend`).

## Les apps

Le code commun (écrans, appels à l'API) est dans `clients/ui`. Chaque app n'est qu'une coquille qui l'affiche. En termes .NET : `clients/ui` est la bibliothèque de classes, les trois apps sont les projets exécutables qui la référencent.

| App | Lancer | Il faut |
|---|---|---|
| iPhone | ouvrir `clients/ios/Serelina.xcodeproj` dans Xcode, choisir un simulateur, ▶ | un Mac Apple Silicon, Xcode 27, un JDK 17 ou plus |
| Android | `./gradlew :clients:android:installDebug`, émulateur ouvert | le SDK Android (Android Studio) |
| Web | `./gradlew :clients:web:wasmJsBrowserDevelopmentRun`, puis http://localhost:8092 | l'API de `docker compose up` (l'API en ligne refuse les appels venus de localhost) |

**Quelle API ?** L'app publiée parle à l'API en ligne (`https://api-serelina.candelaresi.fr`). Une version de test (debug) ne lui parle jamais : un essai d'inscription y créerait un vrai compte. Elle prend l'API de `docker compose up`, sur l'ordinateur :

| Version de test sur | Adresse de l'API | À régler |
|---|---|---|
| le web, le simulateur iPhone | `http://localhost:8090` | rien |
| l'émulateur Android | `http://10.0.2.2:8090` (l'ordinateur, vu de l'émulateur) | rien |
| un vrai iPhone | `http://nom-du-mac.local:8090`, par le Wi-Fi | l'adresse dans `Signature.local.xcconfig` (plus bas) |
| un vrai téléphone Android | `http://adresse-de-l-ordinateur:8090`, par le Wi-Fi | `serelina.testApiUrl=…` dans `~/.gradle/gradle.properties` |

Pour un vrai téléphone, lancer l'API avec `SERELINA_LISTEN=0.0.0.0 docker compose up` : elle s'ouvre alors aux appareils du même Wi-Fi (données fictives seulement ; sans cette option, elle n'écoute que sur l'ordinateur). Au premier lancement, l'iPhone demande l'accès au réseau local : accepter.

En debug, l'identifiant des apps finit par `.dev`.

**Sur un vrai iPhone** : copier `clients/ios/Config/Signature.local.xcconfig.exemple` en `Signature.local.xcconfig` et y mettre l'identifiant de son équipe Apple et l'adresse de l'API de test. Ce fichier est ignoré par git. Avec un compte Apple gratuit, l'app cesse de s'ouvrir au bout de 7 jours : il suffit de la relancer depuis Xcode.

**Essayer les liens des e-mails sur un vrai iPhone** : une version de test ne reçoit pas les vrais liens. `python3 tools/essai-liens.py` sert une page, à ouvrir dans Safari sur l'iPhone, qui crée des liens neufs dans la base locale et les ouvre dans l'app de test.

**Envoyer sur TestFlight** (Mac, compte Apple payant ajouté dans Xcode > Settings > Apple Accounts) : mettre dans `Signature.local.xcconfig` l'identifiant de l'équipe **payante** (celui de l'équipe « Personal Team » gratuite est différent), activer Associated Domains sur l'identifiant de l'app chez Apple, et avoir au moins un iPhone enregistré dans cette équipe (lancer une fois l'app depuis Xcode sur l'iPhone branché suffit), puis :

```sh
clients/ios/testflight.sh             # construit la version Release et la vérifie (équipe, liens, minuteur), n'envoie rien
clients/ios/testflight.sh --envoyer   # l'envoie à Apple, pour les testeurs internes
clients/ios/testflight.sh --app-store # l'envoie à Apple, pour l'App Store
```

Xcode choisit le numéro de build. Une version envoyée par `--envoyer` va aux testeurs internes seulement (Apple ne la laisse pas partir sur l'App Store) et s'arrête au bout de 90 jours : en envoyer une autre avant.

**Les images des stores** : `./gradlew :clients:ui:storeImages`, puis `clients/ui/build/stores` ([docs/v1/stores.md](../docs/v1/stores.md)).

**Le compte de démonstration du relecteur d'Apple** : `python3 tools/demo-apple` le crée, puis le remet à neuf avant chaque envoi ([docs/v1/stores.md](../docs/v1/stores.md)). Son test se lance à la main (la CI ne regarde pas `tools/`) : `python3 -m unittest discover tools/demo-apple`.

**La page de démonstration du design system** : dans une version de test (debug, ou le web sur localhost), appui long sur le logo de l'écran de bienvenue. Sa première ligne, « Onglets, retour et panneau », ouvre les onglets avec des données d'exemple (parent ou aidant, jour, matin ou nuit, minuteurs) ; « Clair », « Sombre » et « Nuit » s'appliquent aussi aux vrais écrans une fois la page fermée. Pour ouvrir le foyer de démo, passer par « Se connecter ».

**Le build du web échoue sur `kotlinWasmStoreYarnLock`** : les versions des paquets npm ont changé. `./gradlew kotlinWasmUpgradeYarnLock` réécrit `kotlin-js-store/wasm/yarn.lock`, à commiter avec le changement qui en est la cause.

**Sans SDK Android** : `-Pserelina.clients=false` retire les apps du build. `./gradlew check` a alors les mêmes besoins qu'avant.

**Dans une session cloud de Claude** : `bash serelina/tools/prepare-cloud.sh` installe de quoi compiler Android, le web et le Kotlin de l'iPhone. Sans effet ailleurs.

La CI des apps (`.github/workflows/serelina-clients-ci.yml`) compile Android, le web et le code Kotlin de l'iPhone, et joue les tests de `clients/ui`. L'app iPhone entière (Xcode et Swift) n'y est compilée qu'à la demande (onglet Actions, `serelina-clients-ci`, « Run workflow »), sans signature. La CI ne lance pas les apps : avant de merger un changement, ouvrir l'app sur un vrai iPhone depuis le Mac.

## Le déploiement (VPS, k3s)

Manifestes dans [`deploy/k3s/`](deploy/k3s/), image de la sauvegarde dans [`deploy/backup/`](deploy/backup/). Le pas à pas (installer k3s, créer les secrets, déployer, mettre à jour, restaurer) : [`docs/v1/operations.md`](../docs/v1/operations.md).

## Les modules

| Module | Contenu | Peut dépendre de |
|---|---|---|
| `shared/api-contract` | Formats des requêtes et des réponses, codes d'erreur, chemins. Aucune règle | kotlinx.serialization |
| `backend/domain` | Règles métier, Kotlin pur (vide au squelette) | `api-contract` |
| `backend/persistence` | PostgreSQL : pool de connexions, comptes, migrations (Flyway), foyer déclaré par transaction ; builders de données fictives et foyer de démo (`testFixtures`) | `domain` |
| `backend/app` | Ktor : routes, options, logs, santé, erreurs, OpenAPI ; point d'entrée | tout le backend |
| `backend/import-0-20` | L'import des foyers de la 0.20 (B-117), une commande à part, lancée à la main sur le VPS ; à supprimer après la bascule de toutes les familles | `domain`, `persistence` |
| `clients/ui` | Le code commun des apps : écrans en Compose Multiplatform, client HTTP, textes | `api-contract` |
| `clients/android`, `clients/web` | Les apps Android et web (Wasm, bêta) | `clients/ui` |
| `clients/ios` | Le projet Xcode de l'app iPhone et iPad (pas un module Gradle) | `clients/ui`, en framework |
| `architecture-tests` | Vérifie les règles de dépendance ci-dessus (Konsist) | — |
| `build-logic` | Réglages Gradle communs (JDK, tests en fuseau `Asia/Kolkata`, couverture) | — |

Toutes les versions sont dans [`gradle/libs.versions.toml`](gradle/libs.versions.toml). Les conventions à suivre en écrivant du code backend sont dans le skill [`serelina-backend`](../.claude/skills/serelina-backend/SKILL.md).

## Options

L'app lit ses réglages dans un fichier JSON dont le chemin est dans la variable `SERELINA_OPTIONS`, comme le `options.json` de la 0.20. Exemple : [`local/options.json`](local/options.json) (valeurs fictives). En prod, le fichier vient d'un Secret Kubernetes (B-116). Un fichier absent ou invalide arrête le démarrage, sans recopier son contenu.

| Option | Défaut | Rôle |
|---|---|---|
| `httpPort` | 8080 | port de l'API |
| `healthPort` | 8081 | port des sondes, jamais publié |
| `webOrigin` | `https://serelina.candelaresi.fr` | seule origine autorisée par CORS |
| `apiDocs` | `false` | page `/docs` et description OpenAPI, en local seulement |
| `logLevel` | `INFO` | niveau des logs de l'app (les bibliothèques restent à `WARN`) |
| `database.jdbcUrl`, `.user`, `.password` | — | connexion avec le compte applicatif `serelina_app` |
| `database.maxPoolSize` | 10 | taille du pool de connexions |
| `mail.host`, `.port` | — | serveur SMTP des e-mails (obligatoire pour l'API, inutile pour `migrate`) |
| `mail.security` | — | `TLS` (port 465), `STARTTLS` (port 587) ou `NONE` (Mailpit en local, sans identifiant) |
| `mail.username`, `.password` | vides | identifiants SMTP ; refusés avec `NONE` |
| `mail.fromAddress` | — | adresse d'expédition ; le nom affiché est « Serelina » |
| `attemptsKey` | — | clé secrète des compteurs de tentatives de connexion, en base64, 32 octets au moins (`openssl rand -base64 32`) ; obligatoire pour l'API, la même pour toutes les instances |
| `trustedProxies` | vide | débuts d'adresse des relais dont on croit `CF-Connecting-IP` ; vide : boucle locale et réseaux de Docker (172.16.0.0/12) |
