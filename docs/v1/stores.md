# Publier sur les stores

Les étapes pour l'App Store, le compte de démonstration et la note du relecteur d'Apple, et les images des deux stores. Les textes et les réponses à coller dans App Store Connect : [`fiche-app-store.md`](fiche-app-store.md).

## Envoyer une version sur l'App Store

C'est Thomas qui envoie. Dans l'ordre :

1. **Images** : les refaire si un écran a changé (plus bas).
2. **Construire et envoyer** depuis le Mac : `clients/ios/testflight.sh`, puis `clients/ios/testflight.sh --app-store`. Une version envoyée par `--envoyer` est réservée aux testeurs internes : Apple ne la propose pas pour l'App Store.
3. **Essayer** cette version par TestFlight : refaire les quatre gestes de la note au relecteur.
4. **Remettre à neuf le compte de démonstration**, juste avant l'envoi : `python3 serelina/tools/demo-apple`.
5. **Remplir App Store Connect** : la fiche, la version, l'adresse et le mot de passe que le script affiche (« Sign-in required »), la note. Choisir la publication **manuelle** : une app acceptée attend alors qu'on appuie sur le bouton.
6. **Envoyer à la relecture.** Si elle tarde de plus d'un jour ou deux, relancer le script : l'écran Aujourd'hui ne montre que les dernières 24 heures. Le relancer plutôt le matin, heure de Paris : il remet le compte à zéro.

## Le compte de démonstration

```sh
python3 serelina/tools/demo-apple     # une minute au plus, rien à installer
```

- **La première fois**, il crée le compte d'un second parent, puis celui du relecteur, et leurs mots de passe. Pour chacun, il demande une adresse e-mail, puis de coller le lien de l'e-mail de confirmation. Un lien mal collé : attendre une minute et relancer. Deux adresses qui arrivent dans la même boîte suffisent (`nom+demo1@…`, `nom+demo2@…`). Créer les comptes ainsi vaut accord sur les conditions et les données de santé : elles sont inventées.
- **Ensuite**, il efface tout ce que le relecteur a laissé, puis note un mois de saisies jusqu'à l'heure qu'il est : Léa, trois mois et demi, Tom, presque trois ans, leurs mesures, une vitamine D, un paracétamol d'il y a trois jours, sept poches de lait. Il ne demande plus rien. Les réglages reviennent aussi : anglais, heure de Californie, nuit de 19 h à 7 h.
- **Il ne peut toucher que ce foyer.** Il passe par l'API, comme l'app, avec un compte de démonstration : l'API ne lui ouvre que le foyer de ce compte. En plus, il ne retient qu'un foyer vide, et s'arrête si le compte est administrateur ou si son foyer contient des données sans être celui-là.
- **Les adresses et les mots de passe** sont dans `~/.serelina-demo-apple.json`, sur l'ordinateur, et dans App Store Connect. Jamais dans le dépôt. Fichier perdu : recommencer avec deux autres adresses, ou d'abord supprimer les deux comptes dans l'app (après « Mot de passe oublié »).
- **Si le relecteur supprime son compte**, le foyer reste, grâce au second parent. Le script lui rouvre un compte aux mêmes identifiants : un seul lien à coller. S'il quitte le foyer, ou en retire l'autre parent, le script répare seul. S'il change son mot de passe, le script dit quoi faire.
- **Pour un essai sans rien toucher en ligne** : `--api http://localhost:8090/v1 --comptes /tmp/demo.json`, avec l'API de `docker compose` ; les e-mails sont dans Mailpit.

## Refaire les images

```sh
cd serelina
./gradlew :clients:ui:storeImages     # moins d'une minute, sans téléphone ni Mac
```

Elles arrivent dans `serelina/clients/ui/build/stores/fr` et `…/en`, un dossier par store et par taille. **Elles ne sont pas dans git** : elles se redessinent depuis le code, et chaque version ajouterait 20 Mo pour toujours. À relancer avant chaque envoi où un écran a changé.

Ce sont les vrais écrans de l'app, dessinés par le même moteur que sur l'iPhone, avec un foyer inventé (`StoreFamily`). Le code est dans `serelina/clients/ui/src/jvmTest/…/ui/stores` : `StoreScreen` (écrans, phrases, textes alternatifs), `StoreFormat` (tailles), `StoreLayouts` (mise en page).

## Ce qui est demandé

Vérifié le 29 décembre 2026, et le 1er janvier 2027 pour l'iPhone Duo, la bannière et l'image de recherche : [captures d'Apple](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/), [bannière d'Apple](https://developer.apple.com/help/app-store-connect/reference/app-information/creative-assets-specifications), [images de Google Play](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en). À revérifier avant l'envoi : Apple change ces tailles presque chaque année.

| Image | Taille | Dossier |
|---|---|---|
| iPhone moyen à Dynamic Island, **obligatoire** (1 à 10) | 1206 × 2622 | `app-store/iphone-moyen` |
| Grand iPhone à Dynamic Island : sinon Apple exige l'ancien grand format | 1320 × 2868 | `app-store/iphone-grand` |
| iPad 13 pouces, **obligatoire** : l'app s'installe sur iPad | 2752 × 2064 | `app-store/ipad-13` |
| iPhone Duo fermé : facultatif jusqu'en avril 2027 | 1398 × 2034 | `app-store/iphone-duo-exterieur` |
| iPhone Duo ouvert : facultatif jusqu'en avril 2027 | 2007 × 2853 | `app-store/iphone-duo-interieur` |
| Bannière de la fiche (« product page header »), facultative ; logo et phrase dans la zone sûre, 1646 × 661 au centre | 3840 × 1646 | `app-store/banniere.png` |
| Résultats de recherche, facultative : elle y [remplace les captures](https://developer.apple.com/videos/play/wwdc2026/205/) ; zone sûre 2168 × 1030 au centre | 3840 × 2560 | `app-store/resultats-de-recherche.png` |
| Icône de l'App Store | 1024 × 1024 | déjà dans l'app (`AppIcon.appiconset`) |
| Téléphone Android (2 à 8, 9:16, texte ajouté sur 20 % de l'image au plus) | 1080 × 1920 | `google-play/telephone` |
| Tablettes 7 et 10 pouces, Chromebook (4 au moins, 16:9, sans texte ajouté, sans l'écran de nuit, presque vide en grand) : les mêmes pour les trois | 2560 × 1440 | `google-play/tablette` |
| Icône de Google Play : carré plein, Google [arrondit les coins](https://developer.android.com/distribute/google-play/resources/icon-design-specifications) | 512 × 512 | `google-play/icone.png` |
| Bannière de Google Play | 1024 × 500 | `google-play/banniere.png` |
| Textes alternatifs de Google Play (140 caractères au plus) | | `google-play/textes-alternatifs.txt` |

**iPhone Duo** : Apple exigera ses captures à partir d'avril 2027 pour une app construite avec le SDK iOS 27.1 ou plus récent. Dès qu'on les fournit, la fiche affiche un badge « conçue pour iPhone Duo » : essayer l'app sur cet iPhone, ou dans son simulateur, avant de les envoyer.

**Règles suivies**, à garder si une image change :

- aucun prix, aucun classement, aucun « gratuit », aucune invitation à télécharger ;
- aucun téléphone dessiné autour de l'écran : Apple impose ses propres cadres, Google les déconseille ;
- aucune promesse médicale. « Vitamine D à donner » reste : c'est un rappel réglé par le parent. La carte « À venir » (prochaine heure possible d'un médicament) n'est pas dans l'image : elle demande une explication, donnée dans la note au relecteur.

## Badges « Télécharger dans l'App Store » et « Disponible sur Google Play »

Ils ne sont pas dans le dépôt : ce sont des marques d'Apple et de Google, à prendre chez eux sans les redessiner, et ils ne servent qu'une fois l'app publiée (pied de la connexion en grand écran, H10.16).

- [Apple](https://developer.apple.com/app-store/marketing/guidelines/) : badge noir, version française et anglaise, placé en premier ; 40 px de haut au moins, une marge d'un quart de sa hauteur.
- [Google](https://partnermarketinghub.withgoogle.com/brands/google-play/visual-identity/badge-guidelines/).

## Note pour le relecteur d'Apple

À coller dans App Store Connect, « App Review Information », « Notes » (4 000 octets au plus). L'e-mail et le mot de passe vont dans les champs « Sign-in required », jamais dans ce dépôt.

```text
Serelina is a shared journal for the parents and caregivers of a baby: feeds, sleep, nappies, medicines, temperature, growth, contractions and frozen milk.

DEMO ACCOUNT
The demo account opens a household with two children. All its data is fictional. Every feature is free: there is no purchase, no subscription and no advertising.

WHAT TO TRY
1. Tap the + button, choose Breastfeed, then tap a side: the timer starts.
2. Lock the iPhone (iOS 17 or later): the timer is on the Lock Screen (Live Activity). "Pause", "Switch" and "Finish" work without opening the app; iOS asks to unlock the iPhone first.
3. Journal shows the entries by day, week and month. Trends shows charts over 7 days, 30 days and 3 months.
4. Household lists the children and the two parents, and opens the milk freezer. Another parent or a caregiver can be invited from there.

At night (7 pm to 7 am, adjustable in Settings), the app switches to a dark, simpler screen. This is intended. The demo household is set to California time.

MEDICINES
Serelina is not a medical device and does not calculate, suggest or recommend any dose. It suggests a few medicine names. It never fills in a dose, an interval or a maximum: the parent chooses them, from common values that are the same for every medicine, or by typing. The app records what was given. It shows the next possible time, and a warning if a dose is logged too soon, only from the interval and the maximum set by the parent. The medicines screen reads "A guide only, not medical advice. If in doubt, ask a doctor."

ESTIMATES AND GROWTH
The next sleep is labelled as an estimate and is based on the child's age and the sleeps already logged. Temperatures are typed by the parent: the app measures nothing. Growth charts show the World Health Organization curves, with the source named in the app.

PRIVACY AND ACCOUNT DELETION
An account is needed because the journal is shared between several people. Health data is used only to make the app work. A parent can export it from Settings, and the account can be deleted in Settings, "Delete my account".
Privacy policy: https://serelina.candelaresi.fr/confidentialite?lang=en
```

Capture du minuteur sur l'écran verrouillé, si on la veut dans la fiche : c'est du Swift, elle se prend sur un iPhone.

## Ce qui manque pour publier

Pour l'App Store : le serveur en 0.38.0 et une version 0.38.0 ou plus de l'app (P-30), puis les étapes du haut. Pour Google Play, remis après la v1 (P-33) : la fiche, le formulaire de confidentialité, la déclaration d'app de santé, la clé de signature et le test fermé. Les reports déjà connus sont dans `design/todo.md`, « Publication sur les stores ».
