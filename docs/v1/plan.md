# Plan de développement de la v1.0

- **Statut** : proposé, en relecture
- **Date** : 2026-12-09
- **Carte** : B-009
- **S'appuie sur** : `docs/v1/backlog.md` (cartes et tailles), `docs/v1/adr-001-backend.md` (Kotlin / Ktor, risques), `docs/v1/architecture.md` (dossier `serelina/`, coexistence sur le VPS), `docs/v1/base-de-donnees.md` (PostgreSQL, deux pods), `docs/v1/logs.md`, `docs/v1/veille.md`, `docs/v1/api.md` (contrat, temps réel), `docs/v1/migration-0.20.md` (B-007) et `docs/v1/tests.md` (B-008), ces deux derniers encore en relecture

## En bref

- **Pas de dates promises.** Le plan donne un ordre, des jalons avec un « fini quand », et une estimation en sessions. Thomas développe seul, sur son temps libre, avec un bébé : la 0.20 continue de tourner, donc une pause ne casse rien.
- **Le backend d'abord, jusqu'à « API utilisable par un client ».** Les écrans ne démarrent qu'une fois que l'API sait créer un compte, un foyer, un enfant et des saisies.
- **Deux risques levés tôt** : Kotlin et Gradle (le squelette B-101 sert de point d'arrêt possible), et Compose Multiplatform sur iOS et le web (C-201 est avancé juste après le squelette).
- **Deux files au plus en même temps** : une carte backend et une carte client. Au-delà, Thomas ne peut plus relire.
- **Le foyer de Thomas est le pilote** : il passe le premier sur la v1.0, avec le web et Android en test interne, deux semaines avant toute autre famille.
- **Les familles migrent avant la sortie publique sur les stores**, par le web et les canaux de test (test fermé Google Play, TestFlight). La sortie publique n'est pas sur le chemin critique de la migration.
- **Changements dans le backlog** : C-201 dépend de B-101 (et plus seulement de B-002), B-116 dépend de B-102 et de k3s installé sur le VPS ; deux actions de Thomas ajoutées. Quelques trous sont listés plus bas, à trancher.
- **Estimation** : 33 à 46 sessions pour les cartes qui restent, hors relecture, hors cartes manquantes, hors corrections.

## Ce qui conditionne le plan

### Les décisions encore ouvertes

Le plan suit les options recommandées. Si Thomas en choisit une autre, seules les cartes de la dernière colonne changent.

| Question | Option retenue par le plan | Cartes touchées |
|---|---|---|
| B-007 n° 1 · e-mails des familles | envoyés à Thomas, comptes importés non confirmés, confirmation à la première connexion | B-103, B-117 |
| B-007 n° 2 · consentement santé des comptes repris | demandé à la première connexion, aucune donnée servie avant | B-011 (un écran), B-103, C-204, et un appel d'API à ajouter (voir « Trous ») |
| B-007 n° 3 · tétées « les deux côtés » | premier côté gardé, répartition vide | B-107, B-117 |
| B-007 n° 4 · notes des températures et des sorties | non reprises | B-117, message aux familles |
| B-007 n° 5 · date de fin de la 0.20 | 3 mois après la sortie de la v1.0, et au moins 4 semaines après la dernière famille migrée | J9, J11 |
| B-008 n° 1 · Docker Desktop sur le PC | oui | B-101 et toutes les cartes backend : sans lui, les tests de base et d'API ne tournent qu'en CI |
| B-008 n° 2 · seuil de couverture | 90 % des lignes sur `backend/domain` seulement | B-101 |
| B-008 n° 3 · plus de copie anonymisée de la prod | oui : données fictives, répétition B-117 sur le VPS seulement | une PR d'alignement de `adr-001-backend.md`, `architecture.md`, `base-de-donnees.md` et de la carte B-003 |

### Les actions de Thomas sur le chemin critique

| Action | Bloque | Quand la lancer |
|---|---|---|
| Répondre aux questions de B-007, B-008 et de ce document | B-011, puis tout le code | maintenant |
| Installer Docker Desktop sur le PC Windows | B-101 | avant B-101 |
| Installer k3s sur le VPS (la phase « k » prévue après le passage de la 0.20 sur le VPS), avec la vérification de la 0.20 avant et après chaque étape | B-116, donc J2 | pendant le lot 0 ou le début du lot 1 : rien ne l'empêche |
| Ouvrir le compte développeur Google Play (payant, une fois) | J7 | vers J4 : la vérification d'identité prend du temps, et le test fermé exigé avant la production aussi (voir « Risques ») |
| Ouvrir le compte Apple Developer (payant, chaque année) | J8 | vers J6, pas avant : l'abonnement court dès l'achat |
| Identifiant d'app, nom réservé sur les stores, recherche de marque | C-201 (identifiant), J7, J8 | avant C-201 pour l'identifiant |

Claude ne paie ni ne commande rien : Thomas décide et achète.

## Le chemin critique

```mermaid
flowchart TD
  L0["Lot 0<br/>B-009, B-010 → B-011"] --> J0(["J0 Cadrage validé"])
  J0 --> B101["B-101 squelette"]
  B101 --> J1(["J1 Squelette prouvé<br/>go / no-go Kotlin"])
  J1 --> B102["B-102 migrations"]
  J1 --> B115["B-115 e-mails"]
  J1 --> C201["C-201 projet clients"]
  K3S["k3s sur le VPS<br/>(Thomas)"] --> B116
  B102 --> B116["B-116 déploiement"]
  B116 --> J2(["J2 Squelette en ligne<br/>à côté de la 0.20"])
  C201 --> J3(["J3 Les trois clients<br/>démarrent"])
  B102 --> B103["B-103 comptes"]
  B115 --> B103
  B103 --> B104["B-104 mot de passe oublié"]
  B103 --> B105["B-105 foyers"] --> B106["B-106 enfants"] --> B107["B-107 saisies"]
  B104 --> J4
  B107 --> J4(["J4 API utilisable<br/>par un client"])
  J2 --> J4
  C201 --> C202["C-202 design system"] --> C203["C-203 navigation"]
  C202 --> C213["C-213 langues"]
  J4 --> LOT2["B-108 à B-114"]
  LOT2 --> J5(["J5 API complète"])
  C203 --> ECR["C-204 à C-211 écrans"]
  J4 --> ECR
  ECR --> J6(["J6 App complète<br/>sur données de démo"])
  J5 --> B117["B-117 outil de migration"]
  B117 --> J7
  J6 --> J7(["J7 Pilote : foyer de Thomas<br/>+ Android en test interne"])
  J7 --> J8(["J8 iOS sur TestFlight"])
  J7 --> J9(["J9 Première autre famille"])
  J8 --> J10(["J10 Sortie de la v1.0"])
  J9 --> J10
  J10 --> J11(["J11 Toutes les familles migrées<br/>0.20 arrêtée"])
```

**Ce qui est vraiment séquentiel** : B-101 → B-102 → B-103 → B-105 → B-106 → B-107. Tout le reste du métier et tous les écrans attendent la saisie (B-107). C'est la colonne vertébrale : on la fait sans détour.

**Ce qui peut avancer à côté** (une seconde file, jamais plus) :

| Pendant… | …on peut faire | Pourquoi c'est sans risque |
|---|---|---|
| le lot 0 | B-010 en même temps que B-009 ; l'installation de k3s par Thomas | aucune dépendance |
| B-102 à B-107 | C-201, puis C-202, C-203, C-213, C-214 | ces cartes ne parlent pas encore à l'API métier |
| B-108 à B-114 | les écrans dont les appels existent déjà (voir le tableau des écrans) | chaque écran attend seulement ses propres cartes backend |
| B-117 | C-212 (minuteur sur l'écran verrouillé), les dernières finitions | aucune dépendance entre eux |

## L'ordre des cartes

### Phase 1 · Finir le cadrage (J0)

1. **B-009** (ce document) et **B-010** (audit du design), dans n'importe quel ordre.
2. **B-011** : adapter le design, avec l'écran de consentement de B-007 n° 2 si Thomas l'accepte. Dernière carte avant le code.
3. La PR d'alignement des documents si B-008 n° 3 est acceptée (elle peut aussi être faite par la session de B-011).

### Phase 2 · Le squelette (J1, J2, J3)

1. **B-101** squelette : modules, CI, logs, sondes, contrat partagé, temps réel minimal, OpenAPI. **Point d'arrêt** (J1).
2. **B-102** migrations, puis **B-115** e-mails (ordre libre).
3. **B-116** déploiement dans k3s, dès que k3s est sur le VPS. On déploie un squelette vide, exprès : les problèmes de tunnel, de sondes et de sauvegarde se règlent avant qu'il y ait du métier à déboguer en même temps.
4. En seconde file, **C-201** : les projets Android, iOS et web, compilés et lancés une fois sur chaque plateforme.

### Phase 3 · L'API minimale (J4)

**B-103** comptes → **B-104** mot de passe oublié → **B-105** foyers et invitations → **B-106** enfants et fonctions → **B-107** saisies et minuteurs.

En seconde file : **C-202** design system → **C-203** navigation, et **C-213** langues (les formats d'heures et de durées servent à tous les écrans), **C-214** assets.

### Phase 4 · Le métier et les écrans (J5, J6)

Backend, dans cet ordre de préférence (l'écran Aujourd'hui, le plus utilisé, en premier) : **B-112** agrégats, **B-108** médicaments, **B-110** congélateur, **B-111** contractions, **B-109** croissance, **B-113** réglages et export, **B-114** administration.

Écrans, chacun dès que ses cartes backend sont mergées :

| Écran | Cartes backend nécessaires |
|---|---|
| C-204 Bienvenue, compte, onboarding, mot de passe oublié | B-103, B-104, B-105, B-106 |
| C-206 Saisie (le + et les feuilles) | B-107, puis B-108 (médicaments) et B-110 (congeler une poche) |
| C-205 Aujourd'hui | B-112, B-108, B-110 |
| C-207 Journal | B-112 (voir « Trous ») |
| C-211 Contractions | B-111 |
| C-209 Foyer et congélateur | B-105, B-106, B-110 |
| C-208 Tendances | B-112, B-109 |
| C-210 Réglages | B-113 |

**Plateforme de travail** : Android sert de cible principale (émulateur sur le PC Windows). Chaque carte d'écran est vérifiée aussi sur le web. iOS est vérifié par lots sur le Mac, au moins à la fin de C-203 et avant J8.

### Phase 5 · Le pilote et la migration (J7 à J11)

1. **B-117** : outil de migration, tests sur données fictives, répétition à blanc de tous les foyers sur le VPS.
2. **C-212** minuteur sur l'écran verrouillé, en parallèle.
3. Revue de sécurité (skill `security-review`), puis **pilote** sur le foyer de Thomas (J7).
4. iOS sur TestFlight (J8), puis les autres familles une par une (J9), la sortie publique (J10) et l'arrêt de la 0.20 (J11).

## Les jalons

| Jalon | Fini quand | Cartes |
|---|---|---|
| **J0 · Cadrage validé** | B-001 à B-011 mergées ; les questions de B-007, B-008 et B-009 ont une réponse ; aucun écran ni aucune carte ne contredit `docs/v1/` | lot 0 |
| **J1 · Squelette prouvé** | B-101 mergée, CI verte ; `./gradlew check` passe sur le PC de Thomas (avec Docker Desktop) ; Thomas a lu le code du squelette et le trouve compréhensible ; **décision écrite : on continue en Kotlin** (sinon on revoit l'ADR, ce qui ne coûte encore presque rien) | B-101 |
| **J2 · Squelette en ligne à côté de la 0.20** | `api-serelina.candelaresi.fr` répond, avec deux pods ; un déploiement remplace les pods sans coupure (vérifié pendant un appel en boucle) ; le Job de migration et la sauvegarde avant migration tournent ; une sauvegarde de la nuit a réussi et une restauration a été répétée une fois sur des données fictives ; la 0.20 a répondu avant et après chaque étape | B-102, B-116, k3s |
| **J3 · Les trois clients démarrent** | l'app s'ouvre sur Android (émulateur), sur iOS (Mac) et dans le navigateur, et chacune affiche une réponse de l'API déployée (par exemple `GET /announcement`) ; la CI compile Android et le web | C-201 |
| **J4 · API utilisable par un client** | sur l'API déployée, avec seulement la page OpenAPI ou un script : s'inscrire, recevoir et suivre le lien de confirmation, se connecter (cookie et jeton), créer un enfant, inviter un second parent qui accepte, démarrer et arrêter un minuteur ; **le second parent reçoit l'avis de changement en temps réel, quel que soit le pod** ; les tests d'isolation passent sur toutes les routes | B-103 à B-107, B-115 |
| **J5 · API complète** | toutes les routes de `api.md` existent, sont testées et déployées ; la table des routes des tests est complète | B-108 à B-114 |
| **J6 · App complète sur données de démo** | tous les écrans de `design/canvas/HF-*` retenus pour la v1.0 marchent sur Android et le web, avec le foyer de démo ; deux appareils côte à côte voient les changements de l'autre en direct | C-202 à C-211, C-213 |
| **J7 · Pilote : le foyer de Thomas** | revue de sécurité faite ; foyer de Thomas importé par l'outil de B-117 ; Android installé depuis le test interne de Google Play ; deux semaines d'usage réel, la nuit comprise, sans perte de donnée ; la 0.20 est restée disponible pendant ce temps | B-117, C-212, C-214, compte Google Play |
| **J8 · iOS sur TestFlight** | l'app iOS est installée par TestFlight sur un iPhone du foyer de Thomas et passe le même parcours que J4, plus une saisie de nuit | compte Apple, iOS compilé sur le Mac |
| **J9 · Première autre famille migrée** | annonce faite (bannière et message, date de fin de la 0.20 donnée) ; une famille a basculé selon la procédure de B-007 ; chacun de ses parents s'est connecté et a confirmé son adresse ; contrôle à J + 7 fait | B-117 |
| **J10 · Sortie de la v1.0** | l'app est publique sur Google Play et l'App Store, le web accepte les inscriptions ; la date de fin de la 0.20 est fixée à partir de ce jour (B-007 n° 5) | publication sur les stores (voir « Trous ») |
| **J11 · Toutes les familles migrées, 0.20 arrêtée** | chaque famille a migré, ou la date de fin est passée ; dernière sauvegarde de la 0.20 ; `baby.candelaresi.fr` redirige vers `serelina.candelaresi.fr` ; le module d'import est supprimé du code | — |

**J10 peut venir avant J9, ou en même temps** : rien ne lie la sortie publique aux migrations. Le plan les place ainsi parce que les familles migrées sont aussi les premiers testeurs dont Google Play a besoin (voir « Risques »).

## Estimation en sessions

Tailles du backlog : **S** une session courte, **M** une session, **L** une session longue ou deux. Fourchette : une L compte pour une ou deux sessions.

| Partie | S | M | L | Sessions |
|---|---|---|---|---|
| Lot 0 restant (B-010, B-011) | 1 | 1 | 0 | 2 |
| Lot 1 (B-101 à B-104, B-115, B-116) | 2 | 3 | 1 | 6 à 7 |
| Lot 2 (B-105 à B-114, B-117) | 2 | 6 | 3 | 11 à 14 |
| Lot 3 (C-201 à C-214) | 1 | 4 | 9 | 14 à 23 |
| **Total** | **6** | **14** | **13** | **33 à 46** |

Ne sont pas comptés : la relecture de chaque PR par Thomas, les cartes manquantes (environ cinq, voir plus bas), les corrections après relecture, l'apprentissage de Kotlin au début, les actions de Thomas (k3s, stores, migrations des familles le soir). Le rythme réel se mesure après J1 et J4 : c'est là qu'on saura si l'estimation tient.

## Trous dans le backlog

Trouvés en reliant les cartes aux documents. Rien n'est ajouté au backlog sans Thomas (question 4).

| Trou | Proposition |
|---|---|
| **Publication sur les stores** : fiche, captures, politique de confidentialité en ligne, formulaires de sécurité des données (Google) et étiquettes de confidentialité (Apple), déclaration d'app de santé, lien web de suppression du compte (exigé par Google), clés de signature, test interne, test fermé, TestFlight. C-214 ne fait que les images | une carte **C-215 · Publication sur les stores** (M), après C-214 |
| **Textes légaux** : `api.md` demande `termsAccepted` à l'inscription, et le consentement santé suppose une politique de confidentialité (où sont les données, qui les lit, `accountId` dans les logs, `logs.md`). Aucune carte ne les écrit | une carte **B-118 · Politique de confidentialité et conditions d'utilisation** (S), avant J7 |
| **Couche réseau des clients** : client HTTP, cookie (web) ou jeton dans le stockage sécurisé (apps), codes d'erreur, connexion `/live`, reconnexion et rechargement, liens d'app (App Links, Universal Links, fichiers à publier sur `serelina.candelaresi.fr`). Chaque écran en a besoin, aucune carte ne la fait | une carte **C-216 · Accès à l'API et temps réel côté client** (M), après C-201, avant C-204 ; ou l'ajouter à C-203 |
| **Écrans d'administration web** (H10.17 à H10.19) : aucun C-2xx ne les couvre | une carte **C-217 · Administration web** (M), après B-114 |
| **Déploiement de l'app web** : `architecture.md` prévoit une image pour le web, B-116 ne parle que du backend | ajouter l'image web à C-201 et son déploiement à B-116 (par B-011, qui réécrit déjà B-116) |
| **Appels d'API sans carte** : `journal/day` et `journal/period`, `display-preferences`, `GET /announcement` (public), `GET /medication-presets` | B-112 pour le Journal, B-113 pour les préférences d'affichage, B-114 pour l'annonce, B-108 pour les préréglages (à écrire dans les cartes par B-011) |
| **Consentement à la première connexion** (B-007 n° 2) : `api.md` n'a pas d'appel pour donner son consentement après l'inscription | un appel `POST /me/health-consent` dans `api.md`, ajouté avec B-011 ou B-103 |

## Risques et parades

| Risque | Ce qui peut arriver | Parade |
|---|---|---|
| **Kotlin, Gradle et Ktor sont nouveaux pour Thomas** | le squelette prend trois fois plus de temps que prévu ; du code que Thomas ne comprend pas | J1 est un vrai point d'arrêt, avant tout métier ; code lisible plutôt que malin ; skill de conventions écrit avec B-101 ; chaque session explique ce qu'elle a fait ; relecture de chaque PR |
| **Compose Multiplatform sur iOS et le web** | un composant qui manque ou se comporte mal sur iOS ; le web (Wasm, en bêta) lent ou incompatible avec certains navigateurs : Safari ne fait tourner ce type d'app que depuis ses versions récentes | C-201 tôt (J3), sur les trois plateformes ; iOS vérifié par lots, pas seulement à la fin ; web en bêta assumé (`design/decisions.md`) ; si le web ne tient pas sur un vieil iPhone, la famille utilise l'app iOS par TestFlight |
| **Comptes et revues des stores** | vérification d'identité longue ; Google Play exige, pour un nouveau compte personnel, un test fermé avec une douzaine de testeurs pendant deux semaines avant la production (règle à revérifier au moment voulu) ; revue d'Apple plus stricte pour une app qui touche à la santé ; rejet pour un formulaire de confidentialité incomplet | comptes ouverts tôt (vers J4 et J6) ; les familles migrées servent de testeurs au test fermé ; la migration ne dépend pas de la sortie publique ; carte C-215 et textes légaux (B-118) avant la première soumission ; jamais de photo, pas de conseil médical (« repère indicatif », `api.md`) |
| **Temps réel avec deux pods** | un avis émis sur un pod n'arrive pas aux téléphones branchés sur l'autre ; Cloudflare coupe les WebSocket inactives ; une connexion `LISTEN` perdue sans qu'on le voie | `LISTEN` sur une connexion dédiée, hors du pool, rouverte si elle tombe ; un ping régulier sur la WebSocket ; le client recharge l'écran à chaque reconnexion et au retour au premier plan (`api.md`) ; test à deux instances de l'app (`tests.md`) ; vérifié en ligne à J4. Si le temps réel tombe, les données restent justes : il manque seulement la mise à jour immédiate |
| **Migration des familles** | une donnée mal rattachée, une adresse mal recopiée, une famille qui continue dans la 0.20 | l'outil et ses garde-fous de B-007 : mode essai, répétition à blanc, une famille à la fois, foyer de Thomas en pilote, contrôle à J + 7, retour arrière tant que la 0.20 tourne |
| **La 0.20 gênée pendant les travaux** | k3s ou le déploiement de la v1.0 perturbe la 0.20 en Docker Compose | règle de `architecture.md` : vérification de la 0.20 avant et après chaque étape sur le VPS ; tunnels séparés ; rien de la v1.0 ne touche aux dossiers, au conteneur ni aux sauvegardes de la 0.20 |
| **Un seul développeur, avec un bébé** | des semaines sans session ; une PR ouverte trop longtemps qui diverge de `main` | des cartes courtes, chacune mergée seule ; `main` toujours vert et déployable ; jamais plus de deux PR ouvertes ; aucune date promise ; la 0.20 tourne, donc une pause ne coûte rien aux familles |
| **Thomas ne suit plus la relecture** | des sessions qui produisent plus vite qu'il ne relit ; des PR mergées sans être comprises | deux files au plus ; chaque PR dit en quelques lignes ce qu'elle change et comment la vérifier (démo sur le foyer fictif) |
| **Le périmètre gonfle** | une idée en cours de route, un écran « presque » dessiné | règle du backlog : seulement ce qui est dessiné ; le reste va dans « Après la v1.0 » ; B-010 et B-011 ferment les écarts avant le code |
| **VPS et k3s** | k3s pas encore installé ; une mauvaise manipulation coupe la 0.20 ; fin du contrat du VPS sans renouvellement | installation par Thomas pendant le lot 0, pas à la dernière minute ; vérification de la 0.20 à chaque étape ; sauvegardes chiffrées hors du VPS (déjà en place pour la 0.20, reprises par B-116) ; décider du renouvellement bien avant l'échéance |
| **Données de santé** | une donnée dans un log, une fuite entre foyers | règles de `logs.md` et `base-de-donnees.md` (liste fermée de champs, sécurité par ligne), tests d'isolation sur chaque route (`tests.md`), revue de sécurité avant J7, première donnée réelle seulement au pilote |

## Hors de la v1.0

Rien de ce qui suit n'entre dans la v1.0, même si le temps le permet :

- **Après la v1.0, déjà au backlog** : rendez-vous (P-01), diversification (P-02), premières fois (P-03), skills d'exploitation (P-04), historique des logs (P-05), surveillance et alertes (P-06), métriques et outils de diagnostic (P-07), CodeQL (P-08).
- **Fonctions** : notifications et rappels (la v1.0 n'a aucune tâche planifiée), plusieurs foyers par compte, liste des appareils connectés, export PDF, écran « veilleuse », vue « tous les enfants », refonte de l'algorithme de sommeil, option « mon propre serveur », modèle de don (`design/todo.md`).
- **Jamais** : photo d'enfant.
- **Outillage** : compilation iOS en CI, tests d'écran automatiques, tests de compatibilité N−1 automatiques, comparaison des descriptions OpenAPI, tests de charge (`tests.md`, « Après la v1.0 »).
- **La 0.20** : seulement des corrections, aucune fonction nouvelle, jusqu'à son arrêt.

## Questions pour Thomas

1. **Les changements d'ordre** : C-201 juste après B-101 (au lieu de « dès B-002 »), pour lever tôt le risque iOS et web et parce qu'il s'ajoute au build Gradle créé par B-101 ; B-116 après B-102 et après l'installation de k3s, pour déployer un squelette avec ses migrations et sa sauvegarde. **Je recommande oui** ; le backlog est déjà modifié en ce sens dans cette PR.
2. **Les familles migrent avant la sortie publique**, par le web et les canaux de test (test fermé Google Play, TestFlight), et la « sortie de la v1.0 » qui lance le compte à rebours de la fin de la 0.20 (B-007 n° 5) est la publication sur les deux stores ? **Je recommande oui** : la migration ne dépend pas d'une revue d'Apple ou de Google, et les familles fournissent les testeurs que Google demande.
3. **Les comptes des stores** : compte personnel (le plus simple, mais le nom de Thomas apparaît sur la fiche, et Google impose le test fermé), ou compte d'organisation (demande une structure et un numéro D-U-N-S) ? Et quand les ouvrir ? **Je recommande** des comptes personnels, Google Play vers J4, Apple vers J6.
4. **Les cartes manquantes** (« Trous dans le backlog ») : publication sur les stores, textes légaux, accès à l'API côté client, administration web, appel de consentement, attribution des appels sans carte. **Je recommande** de les ajouter au backlog dans la session de B-011, qui réécrit déjà plusieurs cartes.
5. **Android comme plateforme de travail principale**, le web vérifié à chaque écran et iOS par lots sur le Mac ? **Je recommande oui** : l'émulateur Android tourne sur le PC où se font les sessions, et Android est la cible la plus mûre de Compose Multiplatform.

## Conséquences

- **`docs/v1/backlog.md`** (dans cette PR) : le texte d'introduction renvoie à ce plan pour l'ordre ; C-201 dépend de B-101 ; B-116 dépend de B-102 et de k3s installé sur le VPS ; deux actions de Thomas ajoutées (k3s sur le VPS, comptes développeur des stores).
- **B-011** : ajouter les cartes manquantes si la question 4 est acceptée ; l'image et le déploiement du web dans C-201 et B-116 ; attribuer les appels sans carte.
- **B-101** : le fini quand de J1, dont la décision « on continue en Kotlin », écrite dans la PR.
- **B-116** : les critères de J2 (déploiement sans coupure vérifié, restauration répétée, 0.20 vérifiée).
- **C-201** : les critères de J3 (une réponse de l'API déployée sur les trois plateformes).
- **B-117** et la procédure de bascule : le pilote du foyer de Thomas (J7) avant toute autre famille.
- **Après chaque jalon** : une ligne dans ce document (date atteinte, sessions réellement passées), pour recaler l'estimation.
