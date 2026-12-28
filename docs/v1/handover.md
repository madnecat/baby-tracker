# Handover : prendre une carte

Ce fichier dit où on en est, quoi lire et quels pièges éviter. **Il doit rester court (moins de 10 Ko).** On n'y raconte pas les cartes finies : leur détail est dans les PR et dans git. La PR d'une carte y change l'état et la prochaine carte, ajoute un piège seulement s'il sert à d'autres cartes, et retire ce qui n'est plus vrai.

## Où on en est (27 décembre 2026)

- **0.20** : en service sur le VPS (Docker Compose). Ne jamais y toucher.
- **API de la v1.0** : finie (lots 0, 1 et 2) et en ligne en k3s à côté de la 0.20. Aucune famille n'est migrée.
- **Apps** (`serelina/clients/`, version 0.34.0) : le socle (C-201, C-202, C-203, C-216, C-218), les écrans d'avant les onglets (C-204), l'onglet Aujourd'hui (C-205), le + avec ses feuilles (C-206), l'onglet Journal (C-207), l'ouverture et le passage nuit / jour (C-219), l'onglet Tendances et la croissance (C-208), le Foyer et le congélateur (C-209), les Réglages (C-210), les Contractions (C-211), les liens d'e-mail et d'invitation qui ouvrent l'app (C-215), le minuteur sur l'écran verrouillé (C-212). Essayées sur l'iPhone de Thomas ; Android jamais essayé sur un téléphone.
- **TestFlight** (P-25) : `clients/ios/testflight.sh` (`serelina/README.md`). `--envoyer` : accord de Thomas d'abord.
- **En ligne** : l'API 0.33.0 et le site des liens (C-215). Pages légales (P-14) : à déployer.
- **Prochaine carte** : au choix de Thomas, C-213 (Langues), C-214 (Stores) ou C-217 (Écrans d'administration). Une carte à la fois.

## Quoi lire

Ne pas lire les documents en entier : `api.md` fait 85 Ko, `base-de-donnees.md` 59 Ko. Cette commande affiche une section d'après le début de son titre (`grep -n '^#' fichier` donne la liste) :

```sh
section() { awk -v t="$2" '/^```/{f=!f} !f&&/^#+ /{n=length($1); if(on&&n<=l)on=0; if(!on&&index(substr($0,n+2),t)==1){on=1;l=n}} on' "$1"; }
section docs/v1/api.md "Compte et connexion"
```

**Toute carte** : ce fichier, et la description de la carte sur le board.

**Une carte d'écran** (C-217) :

1. `design/todo.md` : la section de la carte, et « À trancher ».
2. `docs/v1/api.md` : « Format », « Rôles et accès », « Erreurs », et les sections du tableau. Pour savoir quel écran appelle quoi : `grep '^|.*H7\.' docs/v1/api.md` ; pour un code d'erreur : `grep` son nom.
3. `design/decisions.md` : les sections du tableau, et « Tablettes, pliants, web ».
4. Les planches `design/canvas/HF-*`, **un écran à la fois** : elles font 60 à 220 Ko pièce, `grep -l '>H7.9'` trouve la bonne. Grands écrans : `HF-Tailles*`.

| Carte | Écrans | `api.md` | `decisions.md` |
|---|---|---|---|
| C-217 (Écrans d'administration) | H10.17 à H10.19 | Administration ; Annonce | (aucune) |

**Les autres cartes** :

| La carte touche à | Lire |
|---|---|
| une route de l'API | le skill `serelina-backend`, la section du sujet dans `api.md`, `docs/v1/postman/README.md` (les scénarios se mettent à jour dans la même PR) |
| la base | `base-de-donnees.md` : « Conventions », « Migrations » et la section « Fait en B-1xx » du sujet |
| un composant ou une couleur | `design/design-system.md`, et les planches `Ref-*` |
| les tests ou la CI | `tests.md` : « GitHub Actions », et le niveau de test concerné |
| le déploiement, le VPS, les sauvegardes | `operations.md` : la section de l'opération |
| la bascule des familles de la 0.20 | `operations.md`, « Migrer une famille depuis la 0.20 » ; `migration-0.20.md` au besoin |
| les e-mails, les logs | `emails.md`, `logs.md` |
| l'ordre des cartes | `plan.md` : « Les jalons » |
| C-213 (Langues) | `backlog.md`, section de la carte |
| C-214 (Stores : assets et publication) | `plan.md` : « Cartes à ajouter », « Étapes finales ». L'identifiant d'app est définitif : `fr.candelaresi.serelina` (HB-002) |
| les liens d'app | `emails.md`, « Les liens d'app » ; `operations.md`, « 3. Le tunnel » |

## Écrire un écran

Le code commun est dans `serelina/clients/ui`. Lancer les apps, foyer de démo : `serelina/README.md`.

- **Apparence** : les composants de `components`, les couleurs par `Serelina.colors` et `Serelina.surface`. Jamais un composant Material nu ni une couleur en dur.
- **Effet d'appui** : `clickable` s'écrit avant `background`, sinon l'effet ne se voit pas.
- **Fermer une feuille depuis un de ses boutons** : appeler le `close` reçu par son contenu, jamais `onDismiss`, sinon elle disparaît d'un coup.
- **Un écran à onglets** : ajouter sa route à `Screen` (`Destinations.kt`), le dessiner dans `AppScreen` avec `ScrollingColumn` ou `ListDetail`, l'ouvrir par `navigator.open(…)`. Il ne regarde jamais la largeur de la fenêtre. `MainScreen` sert à la fois le vrai foyer (`ConnectedMain`) et la page de démonstration (`SampleMain`) : donner aussi au nouvel écran des données d'exemple. Modèle à copier : le paquet `today`. Premier chargement, échec, réponse plus à jour : les notes de `loading`.
- **Un écran hors des onglets** (compte, premiers pas) : une route dans `Area`, son branchement dans `EntranceAreas` ou `AccountAreas`, et le gabarit `FlowScreen`, qui gère les trois tailles, le retour et le clavier. `AppScreen` et `ScrollingColumn` plantent hors de `MainShell`.
- **Un formulaire** : un modèle qui hérite de `FormModel` (envoi, échec, réussite), et `OnDone` pour passer à la suite. Modèles à copier : `account/LoginModel.kt` et `LoginScreen.kt`. Échec commun : `flowProblemText` dans un `ProblemNote`.
- **Dates, heures, unités** : les paquets `time` (fuseau du foyer, heure du serveur, chronos) et `units`. Noms, couleurs et phrases des saisies : `event`.
- **Une feuille ou un panneau** : une entrée dans `Panel`, son contenu dans `LogPanels`, `EntryPanels`, `MedicationPanels`, `GrowthPanels`, `HouseholdPanels`, `FreezerPanels` ou `SettingsPanels` (paquet `main`). Le même contenu s'affiche en feuille ou dans le panneau de droite. Modèle à copier : le paquet `log` (`BottleSheet`). Un envoi passe par `Sending`, suivi par `OwnsSending` : un échec arrivé après la fermeture s'affiche quand même ; une saisie garde son identifiant quand on réessaie (`EntrySender`), pour ne jamais compter double.
- **État** : `rememberSaveable` pour ce que la personne a tapé ou choisi (sauf un mot de passe), jamais `remember` seul, sinon ouvrir un pliant ou changer d'onglet l'efface. Dans un détail, le poser hors de l'`AppScreen` : à côté de la liste, son contenu change de place et repartirait de zéro.
- **Appeler l'API** : une ligne dans `SerelinaApi`. Un appel ne lève jamais d'exception, il rend un `ApiResult`. L'écran traite les codes de son appel, puis `problemText` donne le texte des échecs communs.
- **Charger un écran** : un `ViewModel` et `app.live.resource(…)` (exemple dans `LiveUpdates.kt`). Il recharge aux avis du temps réel et à chaque reconnexion, et garde la dernière réponse en cas d'échec. Un bouton reste occupé (`busy`) jusqu'à la nouvelle lecture (`TodayModel.act`).
- **Essayer un cas rare** (la nuit en plein jour) : un `TestChoice`, en bas des Réglages des versions de test.
- **Ouverture, retour dans l'app, passage nuit / jour** : paquet `opening`.
- **Écran verrouillé** : le paquet `lockscreen` décide de tout (quoi montrer, textes, boutons) ; la carte iPhone est dessinée en Swift (`clients/ios/SerelinaTimers`), la notification dans `TimerNotifications`.
- **Graphiques** : `trends/chart`. Un écran à plusieurs périodes ou jours : `LiveAnswers`.
- **Session** : `AccountSession`, une seule pour l'app (`Starting`, `SignedOut`, `Unavailable`, `SignedIn`). Une panne ne déconnecte jamais.
- **Tests** : `./gradlew :clients:ui:jvmTest`, sans téléphone, pour les composants et la mise en forme. Pas de test d'écran automatique : l'écran se vérifie à la main sur le foyer de démo (`tests.md`, « Clients »).

## Règles et pièges

- **Version** : elle s'écrit dans `serelina/gradle.properties` **et** `serelina/clients/ios/Config/Serelina.xcconfig`, sinon la CI des apps échoue.
- **La CI compile le Kotlin de l'iPhone, pas Xcode ni le Swift** : avant de merger un changement des apps, l'ouvrir sur l'iPhone depuis le Mac.
- **Une version de test ne parle jamais à l'API en ligne** : un essai d'inscription y créerait un vrai compte.
- **La CI joue tous les scénarios Postman à chaque PR du backend** : en local, lancer au plus les dossiers concernés.
- **Migration de base** : elle doit rester compatible avec la version d'avant (`operations.md`, « Mettre à jour »).
- **Où on travaille** : Claude code dans un clone cloud, pousse une branche et ouvre la PR. Le dépôt de Thomas est sur son Mac, dans `~/workspace/baby-tracker` ; il fait `git pull`. Pour compiler les apps dans le cloud : `bash serelina/tools/prepare-cloud.sh`. L'image Docker de l'API ne s'y construit pas : la CI la vérifie.
- **Pages légales** (`serelina/deploy/k3s/base/site/*.html`) : une carte qui ajoute une donnée gardée, un prestataire ou une durée les met à jour, dans les deux langues, avec leur date.
- **Dépôt public** : ni secret, ni adresse du serveur, ni faille non corrigée, ni donnée réelle.
- **Le skill `deploy` du dépôt est périmé** : il vise encore le Pi. La v1.0 se déploie avec `operations.md`.

## Reports sans carte

Les reports d'une carte d'écran sont dans `design/todo.md`. Ceux-ci n'ont pas de carte :

- **Supprimer la colonne `households.freezer_enabled`** par une migration : possible depuis que la 0.17.1 est en ligne, si aucun retour à une version d'avant n'est prévu (`base-de-donnees.md`, « Fait en B-119 »).
- **PostgreSQL 19** : avant la première bascule d'une famille, si la 19.1 est sortie (`operations.md`, « Ce qui n'est pas fait ici »).
- **Répétition à blanc de la migration** (`scripts/migrate-020.sh rehearse`) : à refaire juste avant la première bascule.
- **Avant d'arrêter la 0.20** : retirer `check_020` des scripts, sinon `deploy.sh` refuse de tourner (`operations.md`, « Arrêter la 0.20 »).
- **Comptes inutilisés depuis deux ans** : la politique de confidentialité promet de les supprimer, après un e-mail. Rien ne le fait tout seul : une carte avant fin 2028.
- **Version minimale des apps** : rien ne prévoit d'obliger une app trop ancienne à se mettre à jour. À décider avant la sortie.
