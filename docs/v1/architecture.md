# Architecture du dépôt et coexistence avec la 0.20

- **Statut** : accepté par Thomas le 2026-12-08
- **Date** : 2026-12-07
- **Carte** : B-002
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin / Ktor, k3s, logique métier uniquement côté serveur)

## En bref

- Toute la v1.0 vit dans **un dossier `serelina/`**, avec un seul build Gradle. La 0.20 (`server/`, `web/`, `Dockerfile`, `config.yaml`, `deploy/compose/`) n'est pas touchée.
- Sur le VPS, la 0.20 reste en **Docker Compose** sur `baby.candelaresi.fr`, et la v1.0 tourne dans **k3s** sur `serelina.candelaresi.fr`. Les deux sont sur la même machine, sans port public : tout passe par Cloudflare Tunnel, comme aujourd'hui.
- L'app web sera sur `serelina.candelaresi.fr` (après la v1.0 ; d'ici là, un petit site y ouvre les liens des e-mails : C-215), l'API sur `api-serelina.candelaresi.fr`. Les deux restent sur le même site (`candelaresi.fr`), donc les cookies de session marchent ; l'API n'accepte les appels du navigateur que depuis l'adresse du web (CORS). Le temps réel passe par une connexion WebSocket vers l'API, que Cloudflare Tunnel transporte ; entre les deux pods, PostgreSQL relaie les avis de changement (`LISTEN` / `NOTIFY`), sans autre service (B-006).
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
    │                                  (Kotlin Multiplatform : JVM, lue aussi par Android ; iOS ; Wasm)
    ├── backend/
    │   ├── domain/                    règles métier, Kotlin pur, sans base ni HTTP
    │   ├── persistence/               base, migrations, dépôts
    │   ├── import-0-20/               l'import des foyers de la 0.20 (B-117), supprimé après la bascule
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
| `backend/app` | `domain`, `persistence`, `shared/api-contract` | `clients/*`, `import-0-20` |
| `backend/import-0-20` (B-117, supprimé après la bascule des familles) | `domain`, `persistence` | `app`, Ktor |
| `clients/*` | `shared/api-contract`, et `clients/ui` pour les apps | `backend/*` |

Comme `backend/*` est en JVM uniquement, il ne peut pas compiler pour Android, iOS ni le web : un client qui voudrait l'importer ne compilerait pas. `architecture-tests` vérifie en plus le reste du tableau, notamment que `api-contract` ne contient que des classes de données, des énumérations et des constantes. Un skill `serelina-backend` (écrit avec le squelette, B-101) rappelle ces règles à Claude.

### Organisation du code métier

DDD léger pendant la v1.0, DDD complet après (décision du 2026-12-15) : voir `audit-ddd.md` et le skill `serelina-backend`.

## Outils de build

- **Gradle (Kotlin DSL)** avec le wrapper versionné, un *version catalog* (`libs.versions.toml`) et un dossier `build-logic` pour ne pas répéter la configuration dans chaque module.
- **JDK** : la version LTS courante, la même en local, en CI et dans l'image (B-005 fixe les versions et leur suivi).
- **iOS** : la CI compile l'app sans signature, à la demande seulement, sur un Mac de GitHub (gratuit pour un dépôt public, mais souvent indisponible : à chaque merge, `main` passait au rouge sans rapport avec le code, d'où le changement du 2026-12-23). L'installation sur un iPhone se fait depuis le Mac de Thomas (Xcode).
- **Web** : la cible Wasm produit des fichiers statiques, servis par une petite image (serveur HTTP statique non root).
- La 0.20 garde npm, `node --test` et son `Dockerfile`.

## Coexistence sur le VPS

```mermaid
flowchart LR
  U["Familles<br/>navigateur et apps"] --> CF["Cloudflare<br/>DNS, TLS, Access"]
  CF -- "tunnel 0.20" --> C1["cloudflared<br/>(Docker Compose)"]
  CF -- "tunnel serelina" --> C2["cloudflared<br/>(pod k3s)"]
  subgraph VPS["VPS Hostinger (Ubuntu)"]
    subgraph DC["Docker Compose — 0.20"]
      C1 --> A1["app 0.20<br/>Node, :8099"]
      A1 --- D1[("data/<br/>SQLite par foyer")]
    end
    subgraph K3S["k3s — v1.0"]
      C2 -- "api-serelina" --> B["conteneur backend<br/>Ktor, :8080"]
      C2 -- "serelina" --> W["site des liens, puis app web<br/>fichiers statiques"]
      B --- D2[("volume persistant<br/>base v1.0")]
    end
  end
  G["GHCR<br/>images construites et testées<br/>par GitHub Actions"] -. "k3s télécharge les images" .-> K3S
```

**Docker et k3s font tourner la même chose : des conteneurs.** Une image construite avec Docker suit un format standard (OCI). k3s la fait tourner avec son propre moteur (containerd) au lieu du moteur Docker. Chaque boîte de k3s ci-dessus est donc un conteneur, exactement comme l'app 0.20. La différence : Docker Compose sait construire une image sur place (c'est ce que fait la 0.20 aujourd'hui), k3s non. Il la télécharge depuis un registre d'images, d'où GHCR.

- **Noms de domaine** : `baby.candelaresi.fr` reste la 0.20, `serelina.candelaresi.fr` est la v1.0. La bascule (B-117) migre les données. Ensuite, `baby.candelaresi.fr` pourra rediriger vers `serelina.candelaresi.fr`.
- **Tunnels** : un second tunnel Cloudflare (`serelina`), avec son connecteur `cloudflared` dans k3s. La 0.20 et son tunnel ne bougent pas, donc aucun risque pour la prod pendant la mise en place.
- **Ports** : rien n'est publié sur Internet. Le pare-feu (ufw) garde seulement le port 22. Dans k3s, le backend écoute sur 8080 à l'intérieur du cluster.
- **La 0.20 ne doit avoir aucun problème, pendant tout le développement et après l'ouverture de la migration** : les familles migrent à leur rythme, après une annonce. Rien de la v1.0 ne modifie son conteneur, son tunnel, ses données ni ses sauvegardes. Chaque étape d'installation de k3s sur le VPS commence et finit par une vérification que la 0.20 répond.
- **Docker et k3s sur la même machine** : k3s a son propre moteur de conteneurs (containerd) et ne touche pas à Docker. Avant l'installation, on vérifie sur le VPS que les réseaux internes de k3s ne chevauchent pas celui de Docker Compose, et que le pare-feu laisse passer le trafic interne de k3s.
- **Mémoire** : la 0.20 est limitée à 1 Go. En v1.0 (limites des manifestes, B-116) : 640 Mo par copie de l'API (deux copies), 1 Go pour PostgreSQL, 512 Mo pour la sauvegarde la nuit, 128 Mo par connecteur du tunnel, 64 Mo pour le site des liens, plus k3s lui-même (environ 500 Mo). Le VPS a 32 Go.
- **Tests avant la prod** : d'abord en local (backend et web lancés sur le PC, données fictives). Un environnement de test en ligne n'est ajouté **que s'il reste simple** : les mêmes images et les mêmes manifestes dans un namespace k3s séparé, une adresse de plus sur le tunnel, Cloudflare Access (gratuit) pour que seul Thomas y entre. B-116 le met en place si cela tient en une demi-journée, sinon on s'en tient au local.
- **Sauvegardes** : un CronJob k3s la nuit, hors de l'API (la v1.0 n'a pas de tâche planifiée dans l'application), avec restic et rclone comme la 0.20. Le détail : `operations.md` (B-116).
- **Pas de Traefik** (B-116) : k3s est installé sans (`--disable traefik --disable servicelb`), donc sans port 80 / 443 ouvert sur la machine. Le tunnel envoie chaque nom public directement au Service voulu.

## Déploiement

1. Une PR vers `main` lance la CI v1.0, mais seulement si elle touche `serelina/**` :
   - tests ;
   - test d'architecture ;
   - build Android et web ;
   - image du backend.
2. Au merge, GitHub Actions publie les images dans GHCR (`ghcr.io/madnecat/serelina-backend`, `ghcr.io/madnecat/serelina-web`), étiquetées avec le commit.
3. Le déploiement en test, puis en prod, met à jour l'image dans les manifestes `serelina/deploy/k3s/`. k3s remplace les pods : le nouveau ne reçoit du trafic que lorsque `/health/ready` répond, et l'ancien s'arrête proprement. Choisi en B-116 : Thomas lance `serelina/deploy/k3s/scripts/deploy.sh <commit>` en SSH (sauvegarde, Job de migration, puis les pods). Aucune clé du VPS dans GitHub ; un outil qui suit le dépôt pourra venir après la v1.0 (`operations.md`).
4. La 0.20 garde ses workflows actuels (`server-image.yml`, `version-bump.yml`), qui ne regardent que ses propres dossiers.

**Versions** : la v1.0 a sa propre version dans `serelina/gradle.properties`, indépendante de celle de l'add-on 0.20 (`config.yaml`). Elle ne monte que quand le code de la v1.0 change, jamais pour de la doc. L'app iPhone la répète dans `serelina/clients/ios/Config/Serelina.xcconfig` (`MARKETING_VERSION`) : changer les deux, la CI des apps le vérifie.

## Dépôt public : ne rien donner contre la vraie instance

Le code est open source et doit pouvoir être partagé. On part donc du principe que quelqu'un, ou une IA, le lira pour chercher des failles. Deux conséquences :

1. **La sécurité ne repose jamais sur le fait que le code soit caché.** Elle repose sur des secrets qui ne sont jamais dans le dépôt, et sur des failles trouvées par nous avant les autres.
2. **Les détails d'exploitation de la vraie instance restent hors du dépôt.** Le dépôt décrit comment faire tourner Serelina, pas comment notre serveur est configuré.

**Ce qui n'entre jamais dans le dépôt** (ni dans un fichier, ni dans un commit, ni dans une PR) :
- les secrets : jetons de tunnel, mots de passe, clés de chiffrement des sauvegardes, identifiants SMTP, clés de signature ;
- l'adresse IP du VPS, son port et son utilisateur SSH ;
- les identifiants du compte Cloudflare et des tunnels, les règles et les e-mails de Cloudflare Access ;
- les cibles des sauvegardes, et les adresses e-mail réelles ;
- les données de production, même anonymisées : les tests n'utilisent que des données fictives (B-008) ;
- les plans réseau internes du VPS et les réglages du pare-feu.

**Comment on s'y tient** :
- **Manifestes k3s génériques** dans `serelina/deploy/k3s/` : n'importe qui peut s'en servir pour sa propre instance. Ce qui est propre à notre instance reste hors des manifestes : le nom de domaine dans Cloudflare (tunnel), le reste dans les Secrets (B-116). Seule exception : `base/site/`, qui nomme notre app et son domaine (C-215).
- **Secrets Kubernetes créés sur le VPS** (`scripts/create-secrets.sh`), jamais commités. GitHub Actions n'a que ce qui lui est strictement nécessaire, dans ses secrets chiffrés : aujourd'hui, seulement le droit de publier les images.
- **Garde-fous automatiques, gratuits pour un dépôt public** : détection de secrets de GitHub avec blocage du push, Dependabot pour les dépendances. L'analyse CodeQL du code Kotlin passe après la v1.0 (P-08, voir `veille.md`).
- **Revue de sécurité avant chaque version** (avec le skill `security-review`), et des tests dédiés : un membre d'un foyer ne peut jamais lire un autre foyer, limitation des tentatives de connexion, sessions.
- **Réponses d'erreur sobres** : ni pile d'appels, ni version exacte des composants renvoyées aux clients.
- **Un `SECURITY.md`** qui explique comment signaler une faille en privé (signalement privé de GitHub).

## Conventions de branches

- `main` est la seule branche longue : elle contient la 0.20 en production et la v1.0 en construction, dans des dossiers séparés.
- Une branche courte par carte, partie de `main` (par exemple `b-101-squelette`), mergée dans `main` par PR après relecture.
- La 0.20 ne change que pour des corrections. Une PR ne mélange jamais la 0.20 et la v1.0.

## Décisions de Thomas (2026-12-08)

1. **Dossier `serelina/`** pour toute la v1.0 : oui. Le `README.md` à la racine le dit dès les premières lignes (0.20 à la racine, v1.0 dans `serelina/`).
2. **Adresse de l'API** : `api-serelina.candelaresi.fr`. `api.serelina.candelaresi.fr` demanderait un certificat Cloudflare payant (deux niveaux de sous-domaine). Avec un vrai domaine plus tard, ce sera `api.<domaine>`.
3. **Environnement de test** : seulement s'il reste simple, sinon tests en local (voir « Tests avant la prod »).
4. **Images dans GHCR**, le registre d'images de GitHub : oui. k3s ne construit pas d'images, il les télécharge ; GitHub Actions les construit et les teste, et ce qui tourne en prod est exactement ce qui a été testé.
5. **La 0.20 reste en Docker Compose**, sans y toucher, jusqu'à ce que toutes les familles aient migré.

## Laissé à B-003

Le choix de la base (SQLite ou PostgreSQL) n'est pas tranché ici. Il conditionne le nombre de pods backend et le déploiement sans coupure : B-003 le compare avec cette contrainte en tête.
