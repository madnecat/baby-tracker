# Veille technique et mises à jour

- **Statut** : proposé ; décisions de Thomas du 2026-12-09 intégrées, en relecture
- **Date** : 2026-12-09
- **Carte** : B-005
- **S'appuie sur** : `docs/v1/adr-001-backend.md` (Kotlin, Ktor, JDK LTS, Gradle), `docs/v1/architecture.md` (k3s, images dans GHCR) et `docs/v1/base-de-donnees.md` (PostgreSQL)

## En bref

Version MVP : ce que GitHub fait tout seul, plus 15 minutes par mois.

- **Seulement la v1.0 et la suite** (décision de Thomas, 2026-12-09). La 0.20 (`server/`, `web/`) n'est pas suivie : elle s'arrête quand les familles auront migré.
- **Dependabot** (intégré à GitHub, rien à installer) ouvre **une PR groupée par semaine** pour les dépendances de `serelina/`.
- **Les alertes de sécurité** et **la détection de secrets** sont déjà actives sur le dépôt. Rien à faire.
- **Une checklist de 15 minutes par mois**, et un calendrier des versions à surveiller.

## Mises à jour automatiques : Dependabot

Dependabot plutôt que Renovate : il est intégré à GitHub, sans application à installer ni compte à créer. Renovate regroupe mieux et comprend plus de formats, mais ce n'est pas utile pour un seul projet Gradle.

Le fichier `.github/dependabot.yml` ci-dessous est **prêt à committer avec B-101** (le squelette). Le dossier `serelina/` n'existe pas encore : commité avant, Dependabot signalerait une erreur chaque semaine.

```yaml
version: 2
updates:
  # Dépendances Kotlin/Gradle de la v1.0 (version catalog serelina/gradle/libs.versions.toml)
  - package-ecosystem: gradle
    directory: /serelina
    schedule: { interval: weekly, day: monday }
    open-pull-requests-limit: 5
    groups:
      mineures:
        update-types: [minor, patch]
  # Images de base des Dockerfile de la v1.0 (JDK, PostgreSQL)
  - package-ecosystem: docker
    directories: [/serelina/backend, /serelina/deploy]
    schedule: { interval: weekly, day: monday }
    groups:
      mineures:
        update-types: [minor, patch]
  # Actions GitHub utilisées par la CI
  - package-ecosystem: github-actions
    directory: /
    schedule: { interval: monthly }
    groups:
      actions:
        patterns: ["*"]
```

- **Une PR par semaine** pour toutes les mises à jour mineures et correctives ; **une PR à part pour chaque version majeure**, qu'on lit avant de merger (elles cassent parfois quelque chose).
- **La CI doit passer** avant tout merge, comme pour les autres PR. Pas de merge automatique.
- Les chemins exacts (`/serelina/backend`, `/serelina/deploy`) seront ajustés par B-101 s'ils changent.
- Les actions GitHub servent aussi à la CI de la 0.20. Mettre à jour une action ne touche pas l'app : la PR ne change pas de version.
- **Les PR de sécurité automatiques** (réglage « Dependabot security updates » du dépôt) **restent désactivées** : elles ouvriraient aussi des PR pour les 13 alertes de la 0.20. Les alertes de la v1.0 seront de toute façon couvertes par la PR de la semaine.

## Alertes de sécurité

Déjà en place, rien à faire :

- **Alertes Dependabot** : GitHub signale les dépendances qui ont une faille connue. Elles arrivent par e-mail et dans l'onglet *Security*.
- **Détection de secrets**, avec blocage du push : un mot de passe ou un jeton commité par erreur est refusé.

Les 13 alertes actuelles concernent la 0.20 et sont laissées telles quelles (décision du 2026-12-09).

## Versions à suivre

On ne court pas après chaque version : on suit les versions **stables et supportées**, et on surveille surtout les dates de fin de support et les obligations des stores. Les numéros de départ sont fixés par B-101, à la dernière version stable de chaque outil au moment du squelette.

| Outil | Rythme des versions | Ce qu'on suit |
|---|---|---|
| **JDK** | une LTS tous les 2 ans, en septembre des années impaires | la LTS courante, la même en local, en CI et dans l'image. Changement de LTS dans l'année qui suit sa sortie |
| **Kotlin** | une version 2.x.0 environ tous les 6 mois, des correctifs entre les deux | la dernière stable, par Dependabot |
| **Ktor** | suit Kotlin | la dernière stable, par Dependabot |
| **Gradle** | une version majeure par an environ | le wrapper, mis à jour à la main pendant la checklist (Dependabot ne met pas à jour le wrapper) |
| **PostgreSQL** | une version majeure par an (automne), chacune supportée 5 ans | les correctifs par l'image Docker ; une version majeure demande une migration des données, à planifier une fois par an au plus |
| **k3s** | suit Kubernetes : une version mineure tous les 4 mois environ | une version encore supportée, mise à jour à la main sur le VPS |
| **Testcontainers** | plusieurs versions par an | une version récente, figée dans le version catalog, par Dependabot. D'anciennes versions ont cessé de marcher avec une nouvelle API de Docker (`tests.md`) |
| **Docker Desktop (WSL 2)** | une mise à jour par mois environ | sur le PC Windows, pour Testcontainers (décidé le 2026-12-14, B-008). Après une mise à jour, vérifier que `./gradlew check` passe ; sinon, monter Testcontainers |
| **Compose Multiplatform** | suit Kotlin | la dernière stable, par Dependabot (avec le lot 3) |
| **Android SDK** | Google Play exige chaque année, fin août, de cibler un niveau d'API récent | `targetSdk` relevé avant la fin août |
| **Xcode et SDK iOS** | Apple exige chaque printemps (avril) le dernier Xcode pour publier | mise à jour de Xcode avant avril |

### Versions de départ (B-101, 2026-12-14)

| Outil | Version | Où |
|---|---|---|
| JDK | 25 (LTS, Temurin) | `serelina/gradle/libs.versions.toml` (`jdk`), `serelina/backend/Dockerfile`, CI |
| Kotlin | 2.5.0 | version catalog |
| Ktor | 3.6.2 | version catalog |
| Gradle | 9.9.4 | `serelina/gradle/wrapper/gradle-wrapper.properties` |
| PostgreSQL | 18.7 | version catalog (`postgres-image`) et `serelina/compose.yaml`, identiques (vérifié par la CI) |
| Testcontainers | 2.0.5 | version catalog |

### Versions de départ des apps (C-201, 2026-12-22)

| Outil | Version | Où |
|---|---|---|
| Compose Multiplatform | 1.13.0 | version catalog |
| Android Gradle Plugin | 9.4.1 | version catalog |
| Android | API 37.1 pour compiler, 37 ciblée, 26 (Android 8) au minimum | `serelina/build-logic` (`SerelinaAndroid.kt`) |
| iOS | 16 au minimum | `serelina/clients/ios/Serelina.xcodeproj` |
| Xcode | 27.3 | le Mac de Thomas |

**Kotlin, Gradle, Android Gradle Plugin et Xcode vont ensemble** : avant de monter l'un, lire le [tableau de compatibilité de Kotlin](https://kotlinlang.org/docs/multiplatform/multiplatform-compatibility-guide.html). Kotlin 2.5.0 y est annoncé jusqu'à Gradle 9.8.1, AGP 9.4.1 et Xcode 27.0. Nous avons Gradle 9.9.4 (depuis B-101) et Xcode 27.3, un peu au-dessus : ça compile, et la prochaine version de Kotlin devrait les couvrir. Dependabot met Kotlin, Compose et AGP dans une PR à part (`outils-apps`) : si elle monte AGP au-dessus de 9.4.1, elle attend cette version, sans bloquer les autres.

**PostgreSQL 18 plutôt que 19** : la 19.0 venait de sortir au moment du squelette. On passe en 19 à sa première ou deuxième version corrective, avant la première bascule d'une famille (`operations.md`, « Migrer une famille depuis la 0.20 ») pour ne pas avoir à migrer une base pleine juste après. Au 22 décembre 2026, seule la 19.0 existe.

Dependabot suit aussi `serelina/compose.yaml` (écosystème `docker-compose`). L'image PostgreSQL du version catalog se met à jour à la main dans la même PR : la CI échoue tant que les deux diffèrent.

## Checklist mensuelle (15 minutes)

Le premier lundi du mois :

1. **Merger les PR Dependabot** en attente, si la CI est verte. Lire les notes de version des PR majeures avant.
2. **Regarder l'onglet *Security*** du dépôt : une alerte sur la v1.0 encore ouverte ?
3. **Vérifier le calendrier** ci-dessus : une fin de support ou une échéance de store dans les 3 mois ? Si oui, créer une carte.
4. **Apps** : une nouvelle version de Kotlin, de Compose Multiplatform, d'AGP ou de Xcode ? Vérifier le tableau de compatibilité de Kotlin, puis ouvrir l'app iPhone depuis le Mac (la CI ne la compile qu'à la demande, sans la lancer). La CI prend le Mac de GitHub `macos-26` (Xcode 26), car les machines `xcode-27` manquent : essayer `xcode-27` de nouveau.
   **Mettre à jour le wrapper Gradle** si une nouvelle version est sortie (`./gradlew wrapper --gradle-version <version>`). Après une mise à jour de Docker Desktop, vérifier que Testcontainers marche encore.
5. **k3s et le VPS** (une fois la v1.0 déployée) : mises à jour de sécurité du système, version de k3s encore supportée. Installée : **v1.37.3+k3s1** (B-116). Pour monter de version : `curl -sfL https://get.k3s.io | INSTALL_K3S_VERSION=<version> sh -s - --disable traefik --disable servicelb --secrets-encryption`, une version mineure à la fois, en vérifiant la 0.20 avant et après (`scripts/check-020.sh`), puis corriger la version dans `operations.md`. À chaque montée de version, regarder si son containerd contient la correction AppArmor (containerd#14485) : si oui, retirer `/etc/apparmor.d/cri-containerd-serelina` et `serelina/deploy/k3s/host/` (operations.md, étape 2).
6. **Images de l'exploitation** : `nginxinc/nginx-unprivileged` (`serelina/deploy/k3s/base/site.yaml`, branche stable), `cloudflare/cloudflared` (même version dans `deploy/compose` et `serelina/deploy/k3s/base/tunnel.yaml`), restic (mêmes version et sommes dans le `Dockerfile` de la 0.20 et `serelina/deploy/backup/Dockerfile`), rclone (0.20 seulement).

## Après la v1.0

- **CodeQL**, l'analyse de sécurité du code par GitHub (carte P-08).
- **Renovate**, si Dependabot devient trop limité (plusieurs projets, regroupements plus fins).

## Décisions de Thomas (2026-12-09)

1. **Veille sur la v1.0 et la suite seulement**, pas sur la 0.20.
2. **CodeQL après la v1.0** (P-08), pour rester minimal.

## Conséquences

- **B-101 (squelette)** : committer `.github/dependabot.yml`, fixer les versions de départ (JDK, Kotlin, Ktor, Gradle, PostgreSQL) dans le version catalog et les Dockerfile.
- **B-116 (déploiement)** : la version de k3s installée sur le VPS, et sa mise à jour dans la checklist.
- **Lot 3** : Compose Multiplatform, Android et Xcode ajoutés à la checklist (C-201).
