# Audit : aller plus loin vers le DDD dans le backend v1 ?

- **Date** : 2026-12-15
- **Demandé par** : Thomas
- **Statut** : accepté par Thomas le 2026-12-15 : DDD léger pendant la v1.0, DDD complet après (carte P-09 · DDD complet du backend)
- **Regarde** : `serelina/backend/` sur `main`, la branche de B-103 (Comptes et connexion par e-mail, PR #38), `adr-001-backend.md`, `architecture.md`, `backlog.md` (B-104 à B-114)

## En bref

**Verdict : un DDD « léger », oui ; un DDD complet, non.** Le backend a déjà les bonnes frontières (un module `domain` sans base ni HTTP, vérifié par la CI). Ce qui manque, ce sont quelques types et deux ou trois objets métier là où il y a de vraies règles. Le reste de l'appli, c'est surtout de la saisie : un DDD complet y ajouterait des couches sans rien protéger.

| | DDD léger (recommandé) | DDD complet |
|---|---|---|
| Coût sur le lot 2 | environ **2 jours** en tout | environ **9 à 11 jours** en tout |
| Reprise de B-103 | 1 à 2 heures | 1 à 1,5 jour |
| Code à lire pour Thomas | à peine plus | nettement plus (une classe métier + une ligne de base + une conversion pour chaque table) |

## Où on en est

Pour un œil .NET : aujourd'hui, c'est du « transaction script » propre, l'équivalent d'un service applicatif qui appelle des requêtes Dapper.

- `backend/domain` : des **règles sans état** (`PasswordPolicy`, `AccountRules`, `SessionRules`, `AttemptLimits`, `EmailLinkValidity`). Pas d'entité, pas d'agrégat.
- `backend/app/auth/AccountService.kt` (B-103) : le déroulé de chaque cas (inscription, connexion, changement de mot de passe), avec les transactions.
- `backend/persistence/account/*.kt` : des fonctions SQL qui rendent des lignes (`AccountRow`).
- Les identifiants sont des `UUID` nus partout (une cinquantaine dans B-103).
- `architecture-tests` empêche déjà `domain` de dépendre de la base ou de Ktor. **C'est le point le plus important du DDD, et il est déjà là.**

## Les deux options

### DDD léger

1. **Des types pour les identifiants et l'e-mail** : `AccountId`, `HouseholdId`, `PersonId`… et `EmailAddress`, en `value class` Kotlin (comme un `readonly record struct` en C#, sans coût à l'exécution). Une `EmailAddress` ne peut exister que valide.
   Pourquoi c'est le point qui compte le plus : la sécurité entre foyers repose sur `database.inHousehold(householdId)` (RLS). Aujourd'hui, rien n'empêche de lui passer un `accountId` par erreur : le compilateur ne voit que deux `UUID`.
2. **Un objet métier seulement là où il y a des règles qui doivent toujours tenir** (liste plus bas). Il vit dans `domain`, se charge, applique la règle, et se sauvegarde.
3. **Un paquet par domaine** (`account`, `household`, `care`, `freezer`…) dans chaque module, comme `account` aujourd'hui.
4. **Les services restent dans `app`**, minces : ils ouvrent la transaction, chargent, appellent le domaine, sauvegardent.
5. **Rien de plus pour les écrans de simple saisie** (couche, biberon, mesure) : requête SQL → réponse.
6. **Pas de bus d'événements.** Le temps réel (B-107, Saisies et minuteurs) passe par `NOTIFY` de PostgreSQL, qui n'est envoyé qu'au commit : c'est déjà le comportement qu'on chercherait avec des événements de domaine.

### DDD complet

En plus : une entité riche pour chaque table, des interfaces de dépôt dans `domain` implémentées dans `persistence`, un agrégat par foyer, des événements de domaine publiés par un bus, et souvent une séparation lecture / écriture (CQRS) pour les écrans d'agrégats.

Ce que ça apporterait : un vocabulaire uniforme, des règles impossibles à contourner depuis un service.

Ce que ça coûterait ici :
- **trois représentations de chaque chose** (classe métier, ligne de base, réponse d'API) et les conversions entre elles, pour des tables qui n'ont souvent aucune règle ;
- les transactions sont **forcément** dans `app`, à cause de la RLS (le foyer est déclaré par transaction) : des dépôts « purs » dans `domain` ne cachent donc pas grand-chose ;
- un bus d'événements double `NOTIFY` sans rien gagner sur une seule base ;
- les écrans « Aujourd'hui » et « Tendances » (B-112) sont déjà des lectures SQL : un modèle de lecture séparé n'apporte rien à cette taille.

## Où il y a de vraies règles (objets métier à créer)

| Carte | Objet métier | Règles qu'il garde |
|---|---|---|
| B-103 · Comptes et connexion | `Account` (petit) | confirmé ou non, bloqué, remplacement d'une inscription non confirmée |
| B-105 · Foyers, membres, rôles, invitations | `Household` | au moins un parent ; invitation 7 jours, usage unique, annulable ; rôle annoncé ; le foyer reste s'il a un autre parent |
| B-106 · Enfants et fonctions à la carte | `Child` (petit) et `enum Feature` | né ou à venir, prénom obligatoire une fois né, dates plausibles, jour J ; quelles fonctions pour un enfant ou un parent (ajouté à l'écriture de B-106) |
| B-107 · Saisies et minuteurs | `Timer` | démarré, en pause, arrêté ; deux minuteurs en même temps au plus ; correction des heures. **Fait** : `domain/event` (`Timer`, `Event`, une classe de `details` par type) |
| B-108 · Médicaments | fonctions pures (`nextDose`, maximum sur 24 h) | pas besoin d'objet : on calcule à partir des prises. **Fait** : un petit objet `Medication` (`domain/medication`) garde les règles de la fiche, et la fonction pure `stateAt` calcule la prochaine dose |
| B-109 · Croissance et courbes OMS | rien (simple saisie) | **Fait** : un petit objet `GrowthMeasurement` (`domain/growth`) garde les règles d'une mesure (au moins une valeur, plages plausibles, jour entre la naissance et aujourd'hui) ; `WhoCurves` calcule les courbes OMS |
| B-110 · Congélateur au niveau du foyer | `Freezer` | numéros des poches, date limite à 4 mois, décongeler, annuler |
| B-111 · Contractions | fonction pure (séries) | nouvelle série après 1 h |
| B-112 · Agrégats pour Aujourd'hui et Tendances | fonctions pures (sommeil porté de la 0.20) | pas d'objet : ce sont des calculs |

Attention au mot : dans le backlog, les « agrégats » de B-112 sont des **statistiques** (totaux par jour), pas des agrégats au sens DDD.

## Coût par carte

En jours de travail ajoutés à la carte (estimations, pas mesurées).

| Carte | DDD léger | DDD complet |
|---|---|---|
| B-103 · Comptes et connexion par e-mail (déjà codée) | 0,2 (types d'identifiants et `EmailAddress`) | 1 à 1,5 (entité, dépôt, reprise du service) |
| B-104 · Mot de passe oublié | 0 | 0,5 |
| B-105 · Foyers, membres, rôles, invitations | 0,5 (`Household`) | 1,5 |
| B-106 · Enfants et fonctions à la carte | 0 | 0,5 |
| B-107 · Saisies et minuteurs (et temps réel) | 0,5 (`Timer`) | 2 à 2,5 (entités par type de saisie, bus d'événements) |
| B-108 · Médicaments | 0 | 0,5 |
| B-109 · Croissance et courbes OMS | 0 (fait : petit objet `GrowthMeasurement`) | 0,25 |
| B-110 · Congélateur au niveau du foyer | 0,5 (`Freezer`) | 1 |
| B-111 · Contractions | 0 | 0,25 |
| B-112 · Agrégats pour Aujourd'hui et Tendances | 0 | 1 (si modèles de lecture) |
| B-113 · Réglages, export, suppression du compte | 0 | 0,5 |
| B-114 · Administration | 0 | 0,5 |
| **Total** | **≈ 2** | **≈ 9 à 11** |

B-117 (Migration réelle 0.20 → v1.0) écrit directement en base : pas d'effet dans un cas comme dans l'autre.

## Ce que B-103 devrait adopter maintenant

B-103 (Comptes et connexion par e-mail) est codée et en relecture (PR #38). Pour ne rien refaire ensuite, une seule chose compte vraiment :

- **`AccountId` et `HouseholdId`** (et `EmailAddress`) dans `domain`, utilisés par `AccountService`, les lignes de `persistence/account` et `Database.inHousehold` / `asAccount`. Chaque carte suivante en ajoutera d'autres : plus on attend, plus la reprise est longue (aujourd'hui une cinquantaine d'endroits, 1 à 2 heures).

Le reste peut attendre sans surcoût : un petit objet `Account` (les règles « confirmé », « bloqué », « remplacer une inscription non confirmée », aujourd'hui dans `AccountService` et `AccountRow`) se fera naturellement avec B-104 (Mot de passe oublié), qui touche le même code.

## Risques

- **DDD léger** : des règles qui glissent dans les services de `app` par facilité (c'est déjà un peu le cas pour l'inscription). Parade : une ligne dans le skill `serelina-backend` (« un `if` sur l'état métier va dans `domain` »), vérifiée par la relecture technique de chaque carte.
- **DDD complet** : plus de code à lire pour Thomas, qui découvre Kotlin ; beaucoup de conversions sans règle derrière ; un lot 2 plus long d'environ deux semaines de travail.
- **Ne rien changer** : les `UUID` nus restent le seul vrai risque, à cause de la RLS.

## Ce que ça change dans le dépôt (fait le 2026-12-15)

- Skill `serelina-backend` : section « DDD léger ».
- `architecture.md` : un paragraphe qui renvoie à ce document.
- Cartes B-105, B-107, B-110 (board et `backlog.md`) : l'objet métier attendu est nommé.
- Carte P-09 · DDD complet du backend, après la v1.0.
- Les types d'identifiants arrivent avec B-103 (Comptes et connexion par e-mail, PR #38).

## Et si on passe au DDD complet après la v1 ?

Question de Thomas (2026-12-15). Estimations, pas des mesures.

| Quand | Coût |
|---|---|
| Pendant le lot 2 | ≈ 9 à 11 jours |
| Après la v1, avec le DDD léger en place | ≈ 8 à 12 jours |
| Après la v1, sans rien préparer (`UUID` nus, règles dans les services) | ≈ 15 à 20 jours |

**Après la v1, ce n'est pas beaucoup plus cher, à condition d'avoir fait le DDD léger.** La migration peut alors se faire domaine par domaine (d'abord les foyers, puis les saisies…), sans tout arrêter.

**Ce qui rend la migration bon marché :**
- **Des tests qui passent par l'API** (moteur de test de Ktor et vrai PostgreSQL, `tests.md`). C'est déjà le cas. Ils ne changent pas quand on réorganise l'intérieur : s'ils restent verts, rien n'est cassé.
- **Une seule porte d'entrée par cas** : la route appelle un service, jamais le SQL directement. Le service est le seul endroit à réécrire.
- **Les types d'identifiants** : ils sont déjà ceux d'un modèle DDD complet.
- **Les règles déjà dans `domain`** : elles se déplacent dans les entités sans être réécrites.

**Ce qui la rend chère :**
- des règles dispersées dans les routes ou dans le SQL ;
- des tests qui vérifient l'intérieur (telle fonction SQL appelée) au lieu de ce que l'API répond ;
- les `UUID` nus à reprendre partout.

**La RLS par foyer ne gêne pas** : la transaction reste ouverte par le service, comme aujourd'hui, et les dépôts du DDD complet s'exécutent dedans.

**À faire dès maintenant pour garder la porte ouverte** : le DDD léger ci-dessus, plus deux règles dans le skill `serelina-backend` : une route n'appelle jamais `persistence` directement, et un test de route vérifie la réponse de l'API, pas l'intérieur.
