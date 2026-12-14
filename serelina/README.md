# Serelina v1.0

Le backend et (bientôt) les apps de la v1.0. La 0.20 est à la racine du dépôt et n'est pas touchée.
Les décisions sont dans [`docs/v1/`](../docs/v1/) : techno ([ADR-001](../docs/v1/adr-001-backend.md)), [architecture](../docs/v1/architecture.md), [logs](../docs/v1/logs.md), [tests](../docs/v1/tests.md), [contrat d'API](../docs/v1/api.md).

## Lancer la v1 en local

Il faut Docker (Docker Desktop sur Mac et Windows). Depuis ce dossier :

```sh
docker compose up --build
```

| Quoi | Adresse |
|---|---|
| API | http://localhost:8090/v1/version |
| Page de l'API (OpenAPI, générée à partir du code) | http://localhost:8090/docs |
| Sondes de santé | http://localhost:8091/health/live, http://localhost:8091/health/ready |
| PostgreSQL (compte `postgres`, mot de passe `local-superuser-password`) | `localhost:5433`, base `serelina` |

Les ports ne gênent pas la 0.20 (8099) et n'écoutent que sur la machine (`127.0.0.1`). La base vit dans un volume jetable : `docker compose down -v` l'efface. **Données fictives seulement**, jamais de copie de la prod.

## Tests

```sh
./gradlew check          # macOS, Linux
gradlew.bat check        # Windows
```

Il faut Docker qui tourne (les tests lancent un vrai PostgreSQL avec Testcontainers). Le JDK 25 est téléchargé tout seul par Gradle s'il n'est pas installé. Rapport de couverture : `./gradlew koverHtmlReport`, puis `build/reports/kover/html/index.html` dans chaque module.

La CI (`.github/workflows/serelina-ci.yml`) lance la même commande à chaque PR qui touche `serelina/`. Au merge dans `main`, elle construit l'image, la lance avec `docker compose` et la publie dans GHCR (`ghcr.io/madnecat/serelina-backend`).

## Les modules

| Module | Contenu | Peut dépendre de |
|---|---|---|
| `shared/api-contract` | Formats des requêtes et des réponses, codes d'erreur, chemins. Aucune règle | kotlinx.serialization |
| `backend/domain` | Règles métier, Kotlin pur (vide au squelette) | `api-contract` |
| `backend/persistence` | PostgreSQL : pool de connexions, comptes ; migrations et tables avec B-102 | `domain` |
| `backend/app` | Ktor : routes, options, logs, santé, erreurs, OpenAPI ; point d'entrée | tout le backend |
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
| `logLevel` | `INFO` | niveau des logs de l'app (les bibliothèques restent à `WARN`) |
| `database.jdbcUrl`, `.user`, `.password` | — | connexion avec le compte applicatif `serelina_app` |
| `database.maxPoolSize` | 10 | taille du pool de connexions |
