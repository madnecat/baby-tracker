# Images et note pour les stores

Ce que demandent l'App Store et Google Play en images, comment les refaire, et la note à donner au relecteur d'Apple. Rien ici n'envoie quoi que ce soit.

## Refaire les images

```sh
cd serelina
./gradlew :clients:ui:storeImages     # moins d'une minute, sans téléphone ni Mac
```

Elles arrivent dans `serelina/clients/ui/build/stores/fr` et `…/en`, un dossier par store et par taille. **Elles ne sont pas dans git** : elles se redessinent depuis le code, et chaque version ajouterait 12 Mo pour toujours. À relancer avant chaque envoi où un écran a changé.

Ce sont les vrais écrans de l'app, dessinés par le même moteur que sur l'iPhone, avec un foyer inventé (`StoreFamily`). Le code est dans `serelina/clients/ui/src/jvmTest/…/ui/stores` : `StoreScreen` (écrans, phrases, textes alternatifs), `StoreFormat` (tailles), `StoreImage` (mise en page).

## Ce qui est demandé

Vérifié le 29 décembre 2026 : [captures d'Apple](https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications/), [images de Google Play](https://support.google.com/googleplay/android-developer/answer/9866151?hl=en). À revérifier avant l'envoi : Apple change ces tailles presque chaque année.

| Image | Taille | Dossier |
|---|---|---|
| iPhone moyen à Dynamic Island, **obligatoire** (1 à 10) | 1206 × 2622 | `app-store/iphone-moyen` |
| Grand iPhone à Dynamic Island : sinon Apple exige l'ancien grand format | 1320 × 2868 | `app-store/iphone-grand` |
| iPad 13 pouces, **obligatoire** : l'app s'installe sur iPad | 2752 × 2064 | `app-store/ipad-13` |
| Icône de l'App Store | 1024 × 1024 | déjà dans l'app (`AppIcon.appiconset`) |
| Téléphone Android (2 à 8, 9:16, texte ajouté sur 20 % de l'image au plus) | 1080 × 1920 | `google-play/telephone` |
| Tablettes 7 et 10 pouces, Chromebook (4 au moins, 16:9, sans texte ajouté) : les mêmes pour les trois | 2560 × 1440 | `google-play/tablette` |
| Icône de Google Play : carré plein, Google arrondit les coins | 512 × 512 | `google-play/icone.png` |
| Bannière de Google Play | 1024 × 500 | `google-play/banniere.png` |
| Textes alternatifs de Google Play (140 caractères au plus) | | `google-play/textes-alternatifs.txt` |

**iPhone Duo** : Apple exigera ses captures à partir d'avril 2027 pour une app construite avec le SDK iOS 27.1 ou plus récent (écran extérieur 1398 × 2034, écran intérieur 2007 × 2853). Il suffira de deux lignes dans `StoreFormat`.

**Règles suivies**, à garder si une image change :

- aucun prix, aucun classement, aucun « gratuit », aucune invitation à télécharger ;
- aucun téléphone dessiné autour de l'écran : Apple impose ses propres cadres, Google les déconseille ;
- aucune promesse médicale. La carte « À venir » (prochaine heure possible d'un médicament) est masquée : hors contexte, elle se lirait comme un calcul de dose (règle 1.4.2 d'Apple).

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
2. Lock the iPhone: the timer is on the Lock Screen (Live Activity), with buttons to pause, switch side or stop without opening the app.
3. Journal and Trends show the entries by day, week and month.
4. Household lists the children, the parents and the caregivers, and the milk freezer.

At night (7 pm to 7 am in the household's time zone, adjustable in Settings), the app switches to a dark, simpler screen. This is intended.

MEDICINES
Serelina is not a medical device and does not calculate, suggest or recommend any dose. Parents type the usual dose and the minimum time between two doses themselves, from their prescription or the leaflet. The app only records what was given and shows when the interval typed by the parent has passed. The medicines screen reads "A guide only, not medical advice. If in doubt, ask a doctor."

ESTIMATES AND GROWTH
The next sleep is labelled as an estimate and is based on the sleeps already logged. Temperatures are typed by the parent: the app measures nothing. Growth charts show the World Health Organization curves, with the source named in the app.

PRIVACY AND ACCOUNT DELETION
An account is needed because the journal is shared between several people. Health data is used only to make the app work. It can be exported from Settings, and the account can be deleted in Settings, "Delete my account".
Privacy policy: https://serelina.candelaresi.fr/confidentialite?lang=en
```

**Avant de l'envoyer** :

- créer le compte de démonstration sur l'API en ligne (un foyer, deux enfants, une semaine de saisies inventées) et vérifier qu'il s'ouvre : Apple refuse un compte qui expire ;
- refaire les quatre gestes de la note sur l'iPhone, avec la version envoyée ;
- ajouter la capture du minuteur sur l'écran verrouillé, si on la veut dans la fiche : c'est du Swift, elle se prend sur un iPhone.

## Ce qui manque pour publier

Hors de C-214 : la fiche (nom, sous-titre, description, mots-clés), les formulaires de confidentialité, la déclaration d'app de santé de Google, la clé de signature Android et le test fermé de Google Play (`plan.md`, « Risques et parades »). Les reports déjà connus sont dans `design/todo.md`, « Publication sur les stores ».
