# Architecture du dépôt et coexistence avec la 0.20

- **Statut** : proposé, en attente de la validation de Thomas
- **Date** : 2026-12-07
- **Carte** : B-002
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, k3s, logique métier uniquement côté serveur)

## En bref

- Toute la v1.0 vit dans **un dossier `serelina/`**, avec un seul build Gradle. La 0.20 (`server/`, `web/`, `Dockerfile`, `config.yaml`, `deploy/compose/`) n'est pas touchée.
- Sur le VPS, la 0.20 reste en **Docker Compose** sur `baby.candelaresi.fr`, et la v1.0 tourne dans **k3s** sur `serelina.candelaresi.fr`. Les deux sont sur la même machine, sans port public : tout passe par Cloudflare Tunnel, comme aujourd'hui.
- Sur `serelina.candelaresi.fr`, l'app web est servie à la racine et l'API sous `/api`. C'est la même adresse, donc pas de CORS et des cookies simples.
- GitHub Actions construit les images et les publie dans le registre GitHub (GHCR). k3s les récupère de là.
- Branches courtes partant de `main`, mergées dans `main`.

## Arborescence cible

```text
baby-tracker/
├── server/  web/  translations/       0.20 — inchangés
├── Dockerfile  config.yaml            0.20 — image et add-on Home Assistant
├── deploy/compose/                    0.20 — production actuelle (Docker Compose)
├── design/                            design v1.0 (planches, décisions, design system)
├── docs/                              docs 0.20, et docs/v1/ pour la v1.0
└── serelina/                          v1.0 — un seul build Gradle
    ├── settings.gradle.kts  build.gradle.kts  gradlew
    ├── gradle/libs.versions.toml      toutes les versions de dépendances, au même endroit
    ├── build-logic/                   conventions de build partagées (Kotlin, tests, qualité)
    ├── shared/
    │   └── api-contract/              contrat d'API : requêtes, réponses, codes d'erreur, routes
    │                                  (Kotlin Multiplatform : JVM, Android, iOS, Wasm)
    ├── backend/
    │   ├── domain/                    règles métier, Kotlin pur, sans base ni HTTP
    │   ├── persistence/               base, migrations, dépôts
    │   ├── app/                       Ktor : routes, auth, e-mails, logs, santé ; point d'entrée
    │   └── Dockerfile                 image du backend
    ├── clients/
    │   ├── ui/                        Compose Multiplatform : design system, écrans, navigation
    │   ├── android/                   app Android
    │   ├── ios/                       projet Xcode qui embarque clients/ui (compilé sur le Mac)
    │   └── web/                       app web (Wasm), et son Dockerfile (fichiers statiques)
    ├── architecture-tests/            tests qui imposent les règles de dépendance (voir plus bas)
    └── deploy/k3s/                    manifestes Kubernetes de la v1.0
```

**Pourquoi un dossier `serelina/` plutôt que tout à la racine** : la racine porte déjà la 0.20, qui est aussi un add-on Home Assistant (`config.yaml` et `Dockerfile` doivent rester à la racine). Mettre la v1.0 dans son propre dossier garde deux mondes nets :
- `npm` d'un côté, Gradle de l'autre ;
- des workflows CI filtrés par dossier.

À la bascule, supprimer la 0.20 reviendra à effacer des dossiers.

### Règles de dépendance

| Module | Peut dépendre de | Ne doit jamais dépendre de |
|---|---|---|
| `shared/api-contract` | kotlinx.serialization | tout le reste |
| `backend/domain` | `shared/api-contract` | `persistence`, `app`, Ktor, la base |
| `backend/persistence` | `domain` | `app`, Ktor |
| `backend/app` | `domain`, `persistence`, `shared/api-contract` | `clients/*` |
| `clients/*` | `shared/api-contract`, et `clients/ui` pour les apps | `backend/*` |

Comme `backend/*` est en JVM uniquement, il ne peut pas compiler pour Android, iOS ni le web : un client qui voudrait l'importer ne compilerait pas. `architecture-tests` vérifie en plus le reste du tableau, notamment que `api-contract` ne contient que des classes de données, des énumérations et des constantes. Un skill `serelina-backend` (écrit avec le squelette, B-101) rappelle ces règles à Claude.

## Outils de build

- **Gradle (Kotlin DSL)** avec le wrapper versionné, un *version catalog* (`libs.versions.toml`) et un dossier `build-logic` pour ne pas répéter la configuration dans chaque module.
- **JDK** : la version LTS courante, la même en local, en CI et dans l'image (B-005 fixe les versions et leur suivi).
- **iOS** : compilé sur le Mac de Thomas (Xcode). La CI ne compile pas iOS (décision déjà prise).
- **Web** : la cible Wasm produit des fichiers statiques, servis par une petite image (serveur HTTP statique non root).
- La 0.20 garde npm, `node --test` et son `Dockerfile`.

## Coexistence sur le VPS

```mermaid
flowchart LR
  U["Familles<br/>navigateur et apps"] --> CF["Cloudflare<br/>DNS, TLS, Access"]
  CF -- "tunnel baby-vps" --> C1["cloudflared<br/>(Docker Compose)"]
  CF -- "tunnel serelina" --> C2["cloudflared<br/>(pod k3s)"]
  subgraph VPS["VPS Hostinger (Ubuntu)"]
    subgraph DC["Docker Compose — 0.20"]
      C1 --> A1["app 0.20<br/>Node, :8099"]
      A1 --- D1[("data/<br/>SQLite par foyer")]
    end
    subgraph K3S["k3s — v1.0"]
      C2 --> T["Traefik<br/>(ingress de k3s)"]
      T -- "/api" --> B["backend<br/>Ktor, :8080"]
      T -- "/" --> W["web<br/>fichiers statiques"]
      B --- D2[("volume persistant<br/>base v1.0")]
    end
  end
```

- **Noms de domaine** : `baby.candelaresi.fr` reste la 0.20, `serelina.candelaresi.fr` est la v1.0. La bascule (B-117) migre les données. Ensuite, `baby.candelaresi.fr` pourra rediriger vers `serelina.candelaresi.fr`.
- **Tunnels** : un second tunnel Cloudflare (`serelina`), avec son connecteur `cloudflared` dans k3s. La 0.20 et son tunnel ne bougent pas, donc aucun risque pour la prod pendant la mise en place.
- **Ports** : rien n'est publié sur Internet. Le pare-feu (ufw) garde seulement le port 22. Dans k3s, le backend écoute sur 8080 à l'intérieur du cluster.
- **Docker et k3s sur la même machine** : k3s a son propre moteur de conteneurs (containerd) et ne touche pas à Docker. On vérifiera que les réseaux internes ne se chevauchent pas (172.28.0.0/24 côté Compose ; 10.42.0.0/16 et 10.43.0.0/16 par défaut côté k3s), et que le pare-feu laisse passer le trafic interne de k3s.
- **Mémoire** : la 0.20 est limitée à 1 Go, le backend v1.0 à environ 512 Mo, le reste de k3s à environ 500 Mo. Le VPS a 32 Go.
- **Environnement de test** : `test-serelina.candelaresi.fr`, derrière Cloudflare Access (seul Thomas y entre), dans un namespace k3s séparé avec des données fictives. Chaque version y passe avant la prod.
- **Sauvegardes** : un CronJob k3s la nuit, hors de l'API (la v1.0 n'a pas de tâche planifiée dans l'application), avec restic et rclone comme la 0.20. Le détail est en B-116.

## Déploiement

1. Une PR vers `main` lance la CI v1.0, mais seulement si elle touche `serelina/**` :
   - tests ;
   - test d'architecture ;
   - build Android et web ;
   - image du backend.
2. Au merge, GitHub Actions publie les images dans GHCR (`ghcr.io/madnecat/serelina-backend`, `ghcr.io/madnecat/serelina-web`), étiquetées avec le commit.
3. Le déploiement en test, puis en prod, met à jour l'image dans les manifestes `serelina/deploy/k3s/`. k3s remplace les pods : le nouveau ne reçoit du trafic que lorsque `/health/ready` répond, et l'ancien s'arrête proprement. Le mécanisme exact (GitHub Actions qui se connecte au VPS, ou outil qui suit le dépôt) est choisi en B-116.
4. La 0.20 garde ses workflows actuels (`server-image.yml`, `version-bump.yml`), qui ne regardent que ses propres dossiers.

**Versions** : la v1.0 a sa propre version dans `serelina/gradle.properties`, indépendante de celle de l'add-on 0.20 (`config.yaml`). Elle ne monte que quand le code de la v1.0 change, jamais pour de la doc.

## Conventions de branches

- `main` est la seule branche longue : elle contient la 0.20 en production et la v1.0 en construction, dans des dossiers séparés.
- Une branche courte par carte, partie de `main` (par exemple `b-101-squelette`), mergée dans `main` par PR après relecture.
- La 0.20 ne change que pour des corrections. Une PR ne mélange jamais la 0.20 et la v1.0.

## Questions pour Thomas

1. **Dossier `serelina/`** pour toute la v1.0 (recommandé), ou les projets Gradle directement à la racine ?
2. **Web et API sur la même adresse** (`serelina.candelaresi.fr` et `serelina.candelaresi.fr/api`, recommandé), ou une adresse séparée pour l'API (`api.serelina.candelaresi.fr`) ?
3. **Environnement de test** `test-serelina.candelaresi.fr` derrière Cloudflare Access : d'accord ?
4. **Images dans GHCR**, le registre de GitHub (recommandé, gratuit pour un dépôt public), plutôt que construites sur le VPS comme aujourd'hui ?
5. **La 0.20 reste en Docker Compose jusqu'à la bascule**, et seule la v1.0 tourne dans k3s (recommandé : on apprend k3s sans risque pour la prod) ?
