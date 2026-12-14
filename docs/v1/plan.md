# Plan de développement de la v1.0

- **Statut** : proposé, en relecture
- **Date** : 2026-12-09
- **Carte** : B-009
- **S'appuie sur** : `docs/v1/backlog.md` (cartes et tailles), `docs/v1/adr-001-backend.md`, `docs/v1/architecture.md`, `docs/v1/base-de-donnees.md`, `docs/v1/logs.md`, `docs/v1/veille.md`, `docs/v1/api.md`, `docs/v1/migration-0.20.md` (B-007, plan de migration de la 0.20) et `docs/v1/tests.md` (B-008, plan de tests), ces deux derniers encore en relecture

## En bref

- **Un ordre, six jalons et deux étapes finales, sans date promise.** Thomas développe seul, sur son temps libre, avec un bébé. La 0.20 continue de tourner : une pause ne coûte rien aux familles.
- **Le backend d'abord, jusqu'à « API utilisable par un client ».** Les écrans attendent que l'API sache créer un compte, un foyer, un enfant et des saisies.
- **Deux risques levés tôt, dans le jalon « Fondations »** : Kotlin et Gradle (point d'arrêt possible après le squelette), et Compose Multiplatform sur Android, iOS et le web (C-201 « projet Kotlin Multiplatform » juste après le squelette).
- **Deux files au plus** : une carte backend et une carte client. Au-delà, Thomas ne peut plus relire.
- **Le foyer de Thomas est le pilote** : il passe le premier, avec Android et iOS en test interne, deux semaines avant toute autre famille.
- **Les familles migrent avant la publication sur les stores**, par le web et les canaux de test. La publication et l'arrêt de la 0.20 sont deux étapes finales simples.
- **Estimation** : 45 à 70 sessions, soit **6 à 12 mois environ** à 1 ou 2 sessions par semaine. C'est un ordre de grandeur, recalé après « Fondations ».
- **Si ça dérape, on coupe**, dans un ordre écrit d'avance : le web, puis le minuteur sur l'écran verrouillé, puis les écrans d'administration.

## Les cartes citées

Chaque code renvoie à une carte du backlog (`backlog.md`). B = backend et cadrage, C = apps, P = après la v1.0.

| Carte | En clair |
|---|---|
| B-001 | choix du backend |
| B-007 | plan de migration de la 0.20 |
| B-008 | plan de tests |
| B-009 | plan de dev |
| B-010 | audit des écrans |
| B-011 | adapter le design |
| B-101 | squelette du backend |
| B-102 | schéma de la base |
| B-103 | comptes et connexion par e-mail |
| B-104 | mot de passe oublié |
| B-105 | foyers, membres, invitations |
| B-106 | enfants et fonctions |
| B-107 | saisies et minuteurs |
| B-108 | médicaments |
| B-109 | croissance |
| B-110 | congélateur |
| B-111 | contractions |
| B-112 | Aujourd'hui et Tendances |
| B-113 | réglages, export, suppression du compte |
| B-114 | administration |
| B-115 | e-mails transactionnels |
| B-116 | déploiement de la v1 sur le VPS |
| B-117 | import réel des données de la 0.20 |
| C-201 | projet Kotlin Multiplatform |
| C-202 | design system |
| C-203 | navigation |
| C-204 | écrans de bienvenue et de compte |
| C-205 | écran Aujourd'hui |
| C-206 | écran de saisie |
| C-207 | écran Journal |
| C-208 | écran Tendances |
| C-209 | écran Foyer et congélateur |
| C-210 | écran Réglages |
| C-211 | écran Contractions |
| C-212 | minuteur sur l'écran verrouillé |
| C-213 | langues |
| C-214 | stores : assets et publication |
| C-216 | accès à l'API côté app (proposée) |
| C-217 | administration web (proposée) |
| P-01 | rendez-vous |
| P-08 | CodeQL |

## Ce qui conditionne le plan

### Les décisions encore ouvertes

Le plan suit les options recommandées. Si Thomas en choisit une autre, seules les cartes de la dernière colonne changent.

| Question | Option retenue par le plan | Cartes touchées |
|---|---|---|
| B-007 (plan de migration de la 0.20) n° 1 · adresses e-mail | envoyées par la famille avec son accord, import en comptes non confirmés | B-103 (comptes et connexion par e-mail), B-117 (import réel des données de la 0.20) |
| B-007 n° 2 · consentement santé des comptes repris | demandé à la première connexion, aucune donnée servie avant | B-011 (un écran), B-103, C-204 (écrans de bienvenue et de compte) |
| B-007 n° 3 · verrou du foyer dans la 0.20 après l'import | oui | B-117 |
| B-007 n° 4 et 5 · tétées « les deux côtés », notes | répartition vide ; notes non reprises | B-107 (saisies et minuteurs), B-117 |
| B-007 n° 6 · date de fin de la 0.20 | 3 mois après l'**ouverture de la migration** (définie plus bas), et au moins 4 semaines après la dernière famille migrée | étapes finales |
| B-008 (plan de tests) n° 1 · Docker Desktop sur le PC | oui | B-101 (squelette du backend) et toutes les cartes backend : sans lui, les tests de base et d'API ne tournent qu'en CI |
| B-008 n° 2 · plus de copie anonymisée de la prod | oui | une PR d'alignement des documents |

### Les actions de Thomas

| Action | Bloque | Quand |
|---|---|---|
| Répondre aux questions de B-007, B-008 et de ce document | B-011, donc tout le code | maintenant |
| Installer Docker Desktop sur le PC | B-101 | avant B-101 |
| Vérifier la version de macOS et de Xcode du Mac : assez récente pour la version courante de Kotlin et de Compose Multiplatform, et pour publier (Apple exige le dernier Xcode chaque printemps) | C-201 (projet Kotlin Multiplatform) côté iOS | avant C-201 |
| Installer k3s sur le VPS (phase « k »), en vérifiant la 0.20 avant et après chaque étape | B-116 (déploiement de la v1 sur le VPS) | pendant le lot 0 |
| Identifiant d'app, nom réservé, recherche de marque | C-201 (identifiant) | avant C-201 |
| Compte Google Play (25 $, une fois) et compte Apple Developer (99 $ par an) | le pilote | Google vers « API utilisable », Apple vers « App complète » (voir la question 3) |

Claude ne paie ni ne commande rien : Thomas décide et achète.

## Le chemin critique

```mermaid
flowchart TD
  L0["Lot 0 : B-009, B-010 → B-011"] --> J0(["J0 Cadrage validé"])
  J0 --> B101["B-101 squelette"]
  B101 --> B102["B-102 migrations"]
  B101 --> B115["B-115 e-mails"]
  B101 --> C201["C-201 projet clients"]
  K3S["k3s sur le VPS (Thomas)"] --> B116
  B102 --> B116["B-116 déploiement"]
  B116 --> J1(["J1 Fondations"])
  C201 --> J1
  B115 --> J1
  J1 --> B103["B-103 comptes"] --> B104["B-104 mot de passe oublié"]
  B103 --> B105["B-105 foyers"] --> B106["B-106 enfants"] --> B107["B-107 saisies"]
  B104 --> J2(["J2 API utilisable par un client"])
  B107 --> J2
  C201 --> C216["C-216 accès à l'API et temps réel (proposée)"]
  C201 --> C202["C-202 design system"] --> C203["C-203 navigation"]
  C202 --> C213["C-213 langues"]
  J2 --> LOT2["B-108 à B-113"]
  C216 --> ECR["C-204 à C-211 écrans"]
  C203 --> ECR
  C213 --> ECR
  J2 --> ECR
  LOT2 --> ECR
  ECR --> J3(["J3 App complète sur données de démo"])
  LOT2 --> B117["B-117 commande d'import"]
  J3 --> J4(["J4 Pilote : foyer de Thomas"])
  B117 --> J4
  J4 --> J5(["J5 Ouverture de la migration"])
  ECR --> C212["C-212 minuteur écran verrouillé"]
  J2 --> B114["B-114 administration"] --> C217["C-217 administration web (proposée)"]
  B114 --> J4
  C201 --> STO["C-214 Stores : assets et publication (proposée)"]
  J5 --> F1(["Fin 1 · Publication sur les stores"])
  C212 --> F1
  C217 --> F1
  STO --> F1
  J5 --> F2(["Fin 2 · 0.20 arrêtée"])
```

**Ce qui est vraiment séquentiel** : B-101 (squelette du backend) → B-102 (schéma de la base) → B-103 (comptes et connexion par e-mail) → B-105 (foyers, membres, invitations) → B-106 (enfants et fonctions) → B-107 (saisies et minuteurs), puis côté client C-201 (projet Kotlin Multiplatform) → C-216 (accès à l'API côté app) → les écrans. Tout le métier et tous les écrans attendent la saisie (B-107) et l'accès à l'API côté client (C-216).

**Ce qui peut avancer à côté** (une seconde file, jamais plus) :

| Pendant… | …on peut faire |
|---|---|
| le lot 0 | B-010 (audit des écrans) avec B-009 (plan de dev) ; l'installation de k3s par Thomas |
| B-102 à B-107 | C-201, C-216, C-202 (design system), C-203 (navigation), C-213 (langues) |
| B-108 à B-113 | les écrans dont les appels existent déjà (tableau plus bas) |
| B-117 (import réel des données de la 0.20), B-114 (administration) et le pilote | C-212 (minuteur sur l'écran verrouillé), C-217 (administration web), la carte des stores |

## L'ordre des cartes

1. **Cadrage** : B-009 (plan de dev) et B-010 (audit des écrans), puis B-011 (dernière carte avant le code, avec les textes légaux et l'écran de consentement).
2. **Fondations** : B-101 (squelette du backend), puis B-102 (schéma de la base) et B-115 (e-mails transactionnels), puis B-116 (déploiement de la v1 sur le VPS) dès que k3s est sur le VPS. En seconde file, C-201 (projet Kotlin Multiplatform). On déploie exprès un squelette vide : tunnel, sondes et sauvegardes se règlent avant qu'il y ait du métier à déboguer en même temps.
3. **API minimale** : B-103 (comptes et connexion par e-mail) → B-104 (mot de passe oublié) → B-105 (foyers, membres, invitations) → B-106 (enfants et fonctions) → B-107 (saisies et minuteurs). En seconde file : C-216 (accès à l'API côté app), C-202 (design system) → C-203 (navigation), C-213 (langues).
4. **Métier et écrans** : B-112 (Aujourd'hui, le plus utilisé), B-108 (médicaments), B-110 (congélateur), B-111 (contractions), B-109 (croissance), B-113 (réglages, export, suppression du compte). Chaque écran dès que ses cartes backend sont mergées :

   | Écran | Cartes backend nécessaires |
   |---|---|
   | C-204 Bienvenue, compte, onboarding | B-103, B-104, B-105, B-106 |
   | C-206 Saisie | B-107, puis B-108 et B-110 |
   | C-205 Aujourd'hui | B-112, B-108, B-110 |
   | C-207 Journal | B-112 |
   | C-211 Contractions | B-111 |
   | C-209 Foyer et congélateur | B-105, B-106, B-110 |
   | C-208 Tendances | B-112, B-109 |
   | C-210 Réglages | B-113 |

5. **Pilote** : B-117 (import réel des données de la 0.20) et B-114 (la suppression d'un compte par l'admin sert au retour arrière et à la reprise d'un import, `migration-0.20.md`), revue de sécurité, puis le foyer de Thomas.
6. **Fin** : ouverture de la migration aux autres familles ; à côté, C-212 (minuteur sur l'écran verrouillé), C-217 (administration web) et la carte des stores, puis la publication ; enfin l'arrêt de la 0.20.

**Plateforme de travail** : Android en cible principale (émulateur sur le PC). Chaque écran est vérifié aussi sur le web. iOS est vérifié par lots sur le Mac : à la fin de C-201, de C-203, et avant le pilote.

## Les jalons

| Jalon | Fini quand | Cartes |
|---|---|---|
| **J0 · Cadrage validé** | B-001 à B-011 mergées ; les questions de B-007 (plan de migration de la 0.20), B-008 (plan de tests) et B-009 (plan de dev) ont une réponse ; aucun écran ni aucune carte ne contredit `docs/v1/` | lot 0 |
| **J1 · Fondations** | **Squelette** : CI verte, `./gradlew check` passe sur le PC de Thomas, Thomas trouve le code compréhensible, et la décision « on continue en Kotlin » est écrite dans la PR de B-101 (sinon on revoit l'ADR, ce qui ne coûte encore presque rien). **En ligne** : `api-serelina.candelaresi.fr` répond ; le Job de migration et la sauvegarde avant migration tournent ; une sauvegarde de la nuit a réussi ; **une restauration a été répétée** sur des données fictives ; la 0.20 a répondu avant et après chaque étape. **Clients** : l'app Android (émulateur), l'app iOS (Mac) et le web (navigateur) affichent chacun la réponse de `GET /v1/version` d'un backend lancé en local | B-101, B-102 (schéma de la base), B-115 (e-mails transactionnels), B-116 (déploiement de la v1 sur le VPS), C-201 (projet Kotlin Multiplatform) |
| **J2 · API utilisable par un client** | sur l'API déployée, avec la page OpenAPI : s'inscrire, suivre le lien de confirmation, se connecter, créer un enfant, inviter un second parent qui accepte, démarrer et arrêter un minuteur ; les tests d'isolation passent sur toutes les routes ; **vérification à la main du temps réel en ligne** (deux pods, deux clients connectés), selon la procédure écrite par B-116 | B-103 à B-107 |
| **J3 · App complète sur données de démo** | tous les écrans retenus pour la v1.0 marchent sur Android et le web avec le foyer de démo, et sont passés une fois sur iOS ; deux appareils côte à côte voient les changements de l'autre en direct | B-108 à B-113, C-202 à C-211, C-213 (langues), C-216 (proposée) |
| **J4 · Pilote : le foyer de Thomas** | revue de sécurité faite ; **déploiement sans coupure vérifié** (pods remplacés pendant un appel en boucle) ; répétition à blanc de B-117 (import réel des données de la 0.20) sur tous les foyers ; foyer de Thomas importé ; apps installées par le test interne de Google Play et par TestFlight (testeurs internes, sans revue d'Apple) ; deux semaines d'usage réel, nuits comprises, sans perte de donnée | B-117, B-114 (administration), comptes des stores |
| **J5 · Ouverture de la migration** | annonce faite à toutes les familles (bannière et message, avec la date de fin de la 0.20) ; une première famille a basculé selon la procédure de B-007, chacun de ses parents s'est connecté ; puis les autres, une par une | B-117 |

**Ouverture de la migration** : le jour où l'annonce et le message partent vers toutes les familles. C'est **la seule date qui lance le compte à rebours de la fin de la 0.20** (B-007 n° 6, question 2). `migration-0.20.md` doit employer le même terme.

**Comment les autres familles utilisent la v1.0 avant la publication** :
- **le web**, sur `serelina.candelaresi.fr` ;
- **Android** : le test fermé de Google Play ;
- **iPhone** : TestFlight avec des testeurs externes. La première version passe une revue d'Apple (légère), et chaque version expire après 90 jours : il faut en envoyer une nouvelle au moins tous les trois mois jusqu'à la publication.

### Étapes finales

| Étape | Fini quand | Cartes |
|---|---|---|
| **Fin 1 · Publication sur les stores** | test fermé de Google Play rempli (voir « Risques ») ; app acceptée et publique sur Google Play et l'App Store ; le web accepte les inscriptions sans invitation | C-212 (minuteur sur l'écran verrouillé), C-217 (proposée), C-214 Stores : assets et publication (proposée) |
| **Fin 2 · 0.20 arrêtée** | la date de fin est passée (3 mois après l'ouverture de la migration, et au moins 4 semaines après la dernière famille migrée) ; dernière sauvegarde de la 0.20 ; `baby.candelaresi.fr` redirige vers `serelina.candelaresi.fr` ; la commande d'import est supprimée du code | — |

Les deux fins sont indépendantes : la 0.20 peut s'arrêter avant la publication.

## Estimation

Tailles du backlog : **S** une session courte, **M** une session, **L** une ou deux sessions. Le compte inclut les cartes proposées dans « Cartes à ajouter ».

| Partie | S | M | L | Sessions |
|---|---|---|---|---|
| Lot 0 restant (B-010 « audit des écrans », B-011 « adapter le design ») | 1 | 1 | 0 | 2 |
| Lot 1 (B-101 à B-104, B-115 « e-mails transactionnels », B-116 « déploiement de la v1 sur le VPS ») | 2 | 3 | 1 | 6 à 7 |
| Lot 2 (B-105 à B-114, B-117 « import réel des données de la 0.20 ») | 2 | 6 | 3 | 11 à 14 |
| Lot 3 (C-201 à C-213, C-214 « stores : assets et publication », C-216 « accès à l'API côté app », C-217 « administration web ») | 1 | 6 | 9 | 16 à 25 |
| **Sur le papier** | **6** | **16** | **13** | **35 à 48** |
| **Avec les corrections après relecture et l'apprentissage de Kotlin** (+30 à 50 %) | | | | **45 à 70** |

**En durée, très approximatif** : à 1 ou 2 sessions par semaine, **6 à 12 mois** ; à une seule session par semaine, le haut de la fourchette dépasse un an. Ne sont pas comptés : la relecture des PR, les actions de Thomas, les deux semaines du pilote, les soirs de migration des familles, les revues des stores.

**Règles de recalage, décidées d'avance** :
- **Après « Fondations »** : prévu environ 6 sessions. Si elles en ont pris plus de 12 (le double), on applique la première coupe ci-dessous sans attendre, et on refait l'estimation.
- **Aucune PR mergée pendant 4 semaines** : on applique la coupe suivante et on découpe la carte en cours en plus petit.
- **Après chaque jalon** : une ligne dans ce document (date, sessions réellement passées).

**Ordre des coupes, écrit d'avance** :
1. **Le web (Wasm, en bêta)**. Conséquences : les écrans d'administration, qui sont des écrans web, partent avec lui (administration par la page OpenAPI et `kubectl`) ; les familles sur iPhone passent par TestFlight ; les liens des e-mails ouvrent l'app (App Links, Universal Links), et une page minimale reste pour qui n'a pas l'app.
2. **C-212 (minuteur sur l'écran verrouillé)**, le minuteur sur l'écran verrouillé.
3. **Les écrans d'administration** (C-217), si le web est resté : administration par la page OpenAPI et `kubectl`.

## Cartes à ajouter

Trouvées en reliant les cartes aux documents. Elles ne sont pas encore au backlog : la session de B-011 (adapter le design) les ajoute si Thomas est d'accord (question 1).

| Manque | Proposition |
|---|---|
| **Stores** : C-214 (stores : assets et publication) ne fait que les images ; il manque la fiche, les captures, la politique de confidentialité en ligne, les formulaires de confidentialité de Google et d'Apple, la déclaration d'app de santé, le lien web de suppression du compte (exigé par Google), les clés de signature, les canaux de test | **fusionner** C-214 et la publication en une carte **C-214 · Stores : assets et publication** (M) |
| **Textes légaux** : `api.md` demande `termsAccepted` à l'inscription (B-103, comptes et connexion par e-mail), et le consentement santé suppose une politique de confidentialité | **le texte dans B-011** (avant le code, puisque B-103 en a besoin) ; **sa mise en ligne dans la carte des stores** |
| **Accès à l'API côté client** : client HTTP, cookie (web) ou jeton (apps), codes d'erreur, connexion `/live`, reconnexion et rechargement, liens d'app. Sur le chemin critique de tous les écrans | une carte **C-216 · Accès à l'API et temps réel côté client** (M), après C-201 (projet Kotlin Multiplatform), avant C-204 (écrans de bienvenue et de compte) |
| **Écrans d'administration** (H10.17 à H10.19) : aucun C-2xx | une carte **C-217 · Administration web minimale** (S) : chiffres, bloquer un compte, annonce ; après B-114 (administration), avant la publication. Autre choix : pas d'écrans en v1.0, administration par la page OpenAPI et `kubectl` (question 1) |
| **Un appel public trivial** pour vérifier les clients dès « Fondations » | `GET /v1/version` dans B-101 (sans connexion, renvoie la version) |
| **Déploiement de l'app web** : `architecture.md` prévoit son image, B-116 (déploiement de la v1 sur le VPS) ne parle que du backend | l'image dans C-201, son déploiement dans B-116 |
| **Appels sans carte** : `journal/day` et `journal/period`, `display-preferences`, `GET /announcement`, `GET /medication-presets` | B-112 (Aujourd'hui et Tendances), B-113 (réglages, export, suppression du compte), B-114 et B-108 (médicaments) |
| **Consentement à la première connexion** (B-007 « plan de migration de la 0.20 » n° 2) | `POST /me/consent` dans `api.md` (fait dans cette PR) |

## Risques et parades

| Risque | Ce qui peut arriver | Parade |
|---|---|---|
| **Kotlin, Gradle et Ktor sont nouveaux** | le squelette traîne ; du code que Thomas ne comprend pas | point d'arrêt dans « Fondations » ; règle du double ; code lisible plutôt que malin ; skill de conventions avec B-101 (squelette du backend) ; relecture de chaque PR |
| **Compose Multiplatform sur iOS et le web** | un composant qui manque sur iOS ; le web lent ou refusé par un vieux navigateur (Safari ne fait tourner ce type d'app que depuis ses versions récentes) | C-201 (projet Kotlin Multiplatform) dès « Fondations », sur les trois plateformes ; iOS par lots ; le web est la première coupe |
| **Mac trop ancien** | Xcode trop vieux pour Kotlin et Compose, ou pour publier | vérifier macOS et Xcode avant C-201 ; si le Mac ne suit pas, le savoir avant d'avoir écrit les écrans |
| **Google Play, nouveau compte personnel** | la production exige un **test fermé avec au moins 12 testeurs inscrits pendant 14 jours d'affilée** ; le nombre de parents de la 0.20 ne suffira peut-être pas | ouvrir le compte tôt ; les parents des familles migrées sont testeurs ; **compléter avec des amis** ; la migration ne dépend pas de la publication |
| **Revues et obligations des stores** | revue d'Apple plus stricte pour la santé ; formulaires de confidentialité incomplets ; statut de « professionnel » au sens du règlement européen sur les services numériques (DSA) : s'il est déclaré, adresse et téléphone deviennent publics sur la fiche | carte des stores avant la première soumission ; textes légaux dès B-011 (adapter le design) ; statut tranché par Thomas (question 3) ; jamais de photo, aucun conseil médical (« repère indicatif », `api.md`) |
| **iPhone des autres familles avant la publication** | revue de la version TestFlight externe ; versions qui expirent après 90 jours | le web en premier recours ; une nouvelle version TestFlight au moins tous les trois mois |
| **Temps réel avec deux pods** | un avis émis sur un pod n'arrive pas à l'autre ; Cloudflare coupe les WebSocket inactives | `LISTEN` sur une connexion dédiée, rouverte si elle tombe ; ping régulier ; le client recharge à chaque reconnexion et au retour au premier plan (`api.md`) ; vérification à la main en ligne à J2 (le test automatique à deux instances vient après la v1.0, `tests.md`). Si le temps réel tombe, les données restent justes |
| **Migration des familles** | donnée mal rattachée, adresse mal recopiée, saisie dans l'ancienne app | procédure de B-007 (plan de migration de la 0.20) : mode essai, répétition à blanc, une famille à la fois, pilote d'abord, verrou dans la 0.20, retour arrière tant qu'elle tourne |
| **La 0.20 gênée pendant les travaux** | k3s ou un déploiement perturbe la 0.20 | vérification avant et après chaque étape sur le VPS ; tunnels séparés ; rien de la v1.0 ne touche à ses dossiers, son conteneur ni ses sauvegardes |
| **Un seul développeur, avec un bébé** | des semaines sans session ; fatigue, envie d'arrêter | cartes courtes, chacune mergée seule ; `main` toujours déployable ; règle des 4 semaines ; coupes écrites d'avance ; aucune date promise ; la 0.20 tourne |
| **Une seule machine de développement** | PC en panne ou perdu, travail non poussé | pas de modification non commitée en fin de session (règle du backlog) : tout est sur GitHub ; secrets dans le gestionnaire de mots de passe, jamais seulement sur le PC |
| **Thomas ne suit plus la relecture** | des PR mergées sans être comprises | deux files au plus ; chaque PR dit ce qu'elle change et comment la vérifier |
| **Le périmètre gonfle** | une idée en route, un écran « presque » dessiné | seulement ce qui est dessiné ; le reste va dans « Après la v1.0 » |
| **VPS** | k3s pas encore installé ; fin du contrat sans renouvellement | installation pendant le lot 0 ; sauvegardes chiffrées hors du VPS ; décider du renouvellement bien avant l'échéance |

## Hors de la v1.0

- **Déjà au backlog, après la v1.0** : P-01 à P-08.
- **Fonctions** : notifications et rappels, plusieurs foyers par compte, liste des appareils connectés, export PDF, écran « veilleuse », vue « tous les enfants », refonte de l'algorithme de sommeil, option « mon propre serveur », modèle de don (`design/todo.md`).
- **Jamais** : photo d'enfant.
- **Outillage** : compilation iOS en CI, tests d'écran automatiques, test du temps réel à deux instances, compatibilité N−1 automatique, tests de charge (`tests.md`).
- **La 0.20** : seulement des corrections jusqu'à son arrêt.

## Questions pour Thomas

1. **L'ordre et les cartes** : C-201 (projet Kotlin Multiplatform) juste après B-101 (squelette du backend) et B-116 (déploiement de la v1 sur le VPS) après B-102 (schéma de la base) et k3s (déjà reportés dans le backlog) ; ajouter par B-011 (adapter le design) C-216 (accès à l'API, M), C-214 « Stores : assets et publication » (M), les textes légaux dans B-011, et C-217 (administration web minimale) (S). **Je recommande oui**, avec C-217 en S. L'autre choix pour l'administration : pas d'écrans en v1.0, la page OpenAPI et `kubectl` suffisent.
2. **Le compte à rebours de la fin de la 0.20 part de l'ouverture de la migration**, pas de la publication sur les stores ? **Je recommande oui** : cette date ne dépend que de Thomas, pas d'une revue d'Apple ou de Google.
3. **Les comptes des stores** : compte personnel (le nom de Thomas sur la fiche, test fermé obligatoire chez Google) ou d'organisation (structure et numéro D-U-N-S) ; et statut DSA : « non professionnel » si l'app est gratuite et ne rapporte rien, sinon adresse et téléphone publics. **Je recommande** des comptes personnels, le statut non professionnel si Thomas confirme qu'il n'en tire aucun revenu, Google vers J2 et Apple vers J3.
4. **Android en plateforme de travail principale**, le web vérifié à chaque écran, iOS par lots sur le Mac ? **Je recommande oui.**
5. **Les règles de recalage et l'ordre des coupes** (web, puis C-212 « minuteur sur l'écran verrouillé », puis administration), décidés dès maintenant ? **Je recommande oui** : on décide à froid ce qu'on coupera, pas un soir de fatigue.

## Conséquences

- **`docs/v1/backlog.md`** (dans cette PR) : l'introduction renvoie à ce plan une fois validé ; C-201 (projet Kotlin Multiplatform) dépend de B-101 (squelette du backend) ; B-116 (déploiement de la v1 sur le VPS) dépend de B-102 (schéma de la base) et de k3s, son texte sera réécrit par B-011 (adapter le design), et il écrit la procédure de vérification à la main du temps réel ; deux actions de Thomas ajoutées.
- **B-011** : ajouter les cartes de la question 1 ; `GET /v1/version` dans B-101 ; l'image et le déploiement du web dans C-201 et B-116 ; attribuer les appels sans carte ; écrire les textes légaux.
- **B-101** : la décision « on continue en Kotlin », écrite dans sa PR.
- **B-116** : critères de J1 (restauration répétée, 0.20 vérifiée) ; procédure de vérification du temps réel pour J2 ; vérification du déploiement sans coupure avant J4.
- **`migration-0.20.md`** (fait dans cette PR) : « ouverture de la migration », au sens défini ici, dans la question sur la date de fin et partout ailleurs ; le foyer de Thomas reste le pilote (J4).
- **`tests.md`** : rien à changer ; le test du temps réel à deux instances reste après la v1.0.
