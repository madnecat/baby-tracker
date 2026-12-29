# La fiche de l'App Store

Les textes et les réponses à coller dans App Store Connect (P-32). Les étapes d'un envoi, la note au relecteur et les images : [`stores.md`](stores.md). Règles vérifiées dans les pages d'Apple le 29 décembre 2026 ; les limites sont celles de ses pages [App information](https://developer.apple.com/help/app-store-connect/reference/app-information/app-information/) et [Platform version information](https://developer.apple.com/help/app-store-connect/reference/app-information/platform-version-information/).

**Règles suivies**, à garder si un texte change :

- aucun prix ni « gratuit », aucune autre marque ni autre téléphone, pas de « pour les enfants », réservé à la catégorie Enfants ([règles 2.3](https://developer.apple.com/app-store/review/guidelines/#accurate-metadata)) ;
- aucune promesse médicale, et un rappel de voir un médecin (règle 1.4.1) ;
- les textes et les images de la fiche ne citent pas l'OMS : ses [conditions](https://www.who.int/about/policies/publishing/data-policy/terms-and-conditions) refusent que son nom serve à promouvoir un produit. Dans l'app, « courbes OMS » reste : c'est la source (à confirmer par P-30, Relecture juridique des textes publics).

## Les textes

Langue principale : **English (U.K.)**, celle que voient les pays sans traduction. Seconde langue : **French**. Le nom est le même partout : `Serelina`.

### Français

Sous-titre (30 caractères au plus) :

```text
Le carnet de bébé partagé
```

Texte promotionnel (170 au plus, modifiable sans nouvelle version) :

```text
Tétées, sommeil, couches, médicaments : notez-les d’une main, et toute la famille les voit aussitôt.
```

Mots-clés (100 octets au plus ; ne pas y répéter le nom ni le sous-titre) :

```text
suivi,allaitement,tétée,biberon,sommeil,sieste,couche,nourrisson,croissance,nounou,contraction
```

Description (4 000 au plus) :

```text
« Elle a mangé à quelle heure ? » Avec Serelina, la réponse est la même sur tous les téléphones de la famille.

Serelina est le carnet que les parents d’un bébé tiennent à deux, avec les personnes qui le gardent. Ce que l’un note, les autres le voient aussitôt.

TOUT NOTER, D’UNE MAIN
• Tétées avec un minuteur par côté, biberons, couches, sommeil
• Temps sur le ventre, sorties, température, médicaments, croissance
• Le minuteur reste sur l’écran verrouillé (iOS 17 ou plus récent) : pause, changement de côté et fin sans ouvrir l’app

SAVOIR OÙ L’ON EN EST
• La dernière tétée et son côté, la dernière couche, le dernier réveil
• Une estimation du prochain sommeil, d’après l’âge de l’enfant et ses sommeils notés
• Les dernières 24 heures sur une frise

LA NUIT, JUSTE L’ESSENTIEL
• Le soir, l’écran s’assombrit et ne garde que l’utile, avec de gros boutons

VOIR LE RYTHME S’INSTALLER
• Le journal par jour, par semaine et par mois
• Les tendances du sommeil, des repas et des couches sur 7 jours, 30 jours et 3 mois
• Les courbes de croissance

À PLUSIEURS
• Un parent voit tout ; une nounou ou un grand-parent, seulement la journée des enfants et le lait congelé
• Une invitation par lien ou par QR code
• Plusieurs enfants dans le même foyer

ET AUSSI
• Le lait congelé : chaque poche, sa date limite, et lesquelles sortir pour un biberon
• Le suivi des contractions, avant la naissance

VOS DONNÉES RESTENT LES VÔTRES
• Aucune publicité, aucun pistage, aucune revente
• Un parent exporte tout quand il veut ; chacun supprime son compte dans l’app
• Le code est public

Serelina n’est pas un dispositif médical. Elle ne pose aucun diagnostic et ne conseille aucun médicament ni aucune dose : elle montre ce que vous avez noté. Pour toute question de santé, parlez-en à un médecin ou à une sage-femme.

Il faut avoir au moins 16 ans pour créer un compte.
```

### English (U.K.)

Subtitle:

```text
Shared baby tracker & journal
```

Promotional text:

```text
Feeds, sleep, nappies, medicines: log them with one hand, and the whole family sees them straight away.
```

Keywords:

```text
newborn,breastfeeding,nursing,bottle,feeding,sleep,nap,nappy,diaper,growth,milk,contraction,nanny
```

Description:

```text
“When did she last eat?” With Serelina, the answer is the same on every phone in the family.

Serelina is the journal that a baby’s parents keep together, with the people who help look after them. What one person logs, the others see straight away.

LOG EVERYTHING WITH ONE HAND
• Breastfeeds with a timer for each side, bottles, nappies, sleep
• Tummy time, outings, temperature, medicines, growth
• The timer stays on the Lock Screen (iOS 17 or later): pause, switch sides and finish without opening the app

KNOW WHERE THINGS STAND
• The last feed and its side, the last nappy, the last wake-up
• An estimate of the next sleep, based on your child’s age and the sleeps you have logged
• The last 24 hours on a timeline

AT NIGHT, JUST THE ESSENTIALS
• In the evening the screen turns dark and keeps only what you need, with large buttons

SEE THE RHYTHM TAKE SHAPE
• The journal by day, week and month
• Trends for sleep, feeds and nappies over 7 days, 30 days and 3 months
• Growth curves

TOGETHER
• Parents see everything; a nanny or a grandparent sees only the children’s day and the frozen milk
• Invite someone with a link or a QR code
• Several children in one household

AND ALSO
• Frozen milk: every bag, its use-by date, and which ones to thaw for a bottle
• Contraction tracking, before the birth

YOUR DATA STAYS YOURS
• No ads, no tracking, no selling
• A parent can export everything at any time, and anyone can delete their account in the app
• The code is public

Serelina is not a medical device. It makes no diagnosis and recommends no medicine or dose: it shows what you have logged. For any health question, talk to a doctor or midwife.

You must be at least 16 to create an account.
```

## Les autres champs

| Champ | Réponse | Pourquoi |
|---|---|---|
| Catégorie principale | **Lifestyle** (Style de vie) | Apple y range les apps pour parents : « [parenting](https://developer.apple.com/app-store/categories/) » |
| Catégorie secondaire | aucune | « Medical » ou « Health & Fitness » obligeraient à [déclarer un statut de dispositif médical](https://developer.apple.com/help/app-store-connect/manage-app-information/declare-regulated-medical-device-status/) et attireraient une relecture plus sévère. Si Apple le demande quand même : **No** |
| Privacy Policy URL | `https://serelina.candelaresi.fr/confidentialite?lang=en`, et `…?lang=fr` en français | |
| Support URL | `https://serelina.candelaresi.fr/conditions?lang=en`, et `…?lang=fr` | l'adresse de contact y est, dans les mentions légales ; Apple exige un vrai contact |
| Marketing URL, Privacy Choices URL | vides | facultatifs |
| Copyright | `2026 Thomas Candelaresi` | Apple ajoute le © |
| Prix | Free | |
| Content Rights | l'app montre du contenu tiers, et en a le droit | les tables de croissance de l'OMS, usage non commercial, source citée ; à confirmer par P-30 |
| License Agreement | celle d'Apple | |
| Chiffrement | rien à répondre | déjà déclaré dans l'app (`Info.plist`) |
| Digital Services Act (Business > Agreements) | **This is not a trader account** | app sans revenu, faite par un particulier hors de son métier. [Apple laisse chacun juger](https://developer.apple.com/help/app-store-connect/manage-compliance-information/manage-european-union-digital-services-act-trader-requirements/) ; un « trader » aurait son adresse et son téléphone affichés |
| Pays | Royaume-Uni, France, Luxembourg, Belgique, Suisse, Irlande pour commencer | ceux des langues et des textes légaux ; les autres s'ajoutent d'un clic. Jamais la Chine continentale sans [numéro ICP](https://developer.apple.com/help/app-store-connect/reference/app-information/app-and-compliance-information/) |
| Publication | **Manually release this version** | |

## L'âge (Age Ratings)

Tout à **No** ou **None**, sauf :

| Question | Réponse | Pourquoi |
|---|---|---|
| Medical or Treatment Information | **Infrequent** | la prochaine heure possible d'un médicament, et l'avertissement quand une dose est notée trop tôt : calculés d'après ce que le parent a tapé, mais Apple cite « medication guidance ». « None » se discuterait |
| Age Categories and Override | **Override to Higher Age Rating : 16+** | obligatoire : nos conditions demandent 16 ans, et [Apple exige](https://developer.apple.com/help/app-store-connect/manage-app-information/set-an-app-age-rating/) une note au moins égale |

À ne pas cocher : **Made for Kids** (l'app s'adresse aux adultes, et ce choix est définitif), **Parental Controls** (l'app ne limite rien pour un enfant), **User-Generated Content** et **Messaging and Chat** (les saisies ne sortent pas du foyer).

## La confidentialité (App Privacy)

« Do you or your third-party partners collect data from this app? » : **Yes**. Cocher ces huit types, et seulement eux :

| Type chez Apple | Ce que c'est dans Serelina |
|---|---|
| Contact Info > **Name** | le prénom du compte et ceux des enfants |
| Contact Info > **Email Address** | l'adresse du compte |
| Health & Fitness > **Health** | tétées, sommeil, température, médicaments, croissance |
| Sensitive Info > **Sensitive Info** | date prévue, contractions, naissance : Apple range ici la grossesse |
| User Content > **Other User Content** | les textes libres : lieu d'une sortie, notes |
| Identifiers > **User ID** | le numéro du compte, gardé aussi dans les journaux du serveur |
| Usage Data > **Other Usage Data** | les journaux du serveur : le type d'action et l'heure, avec le numéro du compte |
| Other Data > **Other Data Types** | sexe et date de naissance de l'enfant, langue, unités, fuseau, plage de nuit |

Pour **chacun**, les mêmes trois réponses :

1. À quoi il sert : **App Functionality**, rien d'autre.
2. Lié à l'identité de la personne : **Yes**.
3. Utilisé pour le pistage (tracking) : **No**.

Ces réponses suivent les [définitions d'Apple](https://developer.apple.com/app-store/app-privacy-details/) et disent la même chose que la politique de confidentialité et que `PrivacyInfo.xcprivacy`. Changer l'un, c'est changer les trois.

**Ce qu'on ne déclare pas, et pourquoi** : l'adresse IP (jamais gardée ; les compteurs de tentatives n'en ont qu'une empreinte illisible, un jour environ), la caméra (aucune image gardée), les pannes (l'app n'a aucun outil qui les envoie), la position (jamais demandée).

## Le risque connu

La [règle 5.1.1 (ix)](https://developer.apple.com/app-store/review/guidelines/#data-collection-and-storage) dit que les apps des domaines très réglementés, santé comprise, ou qui demandent des données sensibles « should be submitted by a legal entity », et non par un particulier. Serelina est un carnet tenu par les parents, pas un service de soins, mais un relecteur peut l'invoquer. Réponse à lui faire :

```text
Serelina does not provide a healthcare service. It is a journal that parents keep about their own baby’s day (feeds, sleep, nappies), in the Lifestyle category. No healthcare professional is involved, the app gives no diagnosis and recommends no medicine or dose, and it sells nothing. Entries are typed by the parents and the caregivers they invite, and other households cannot see them. They are never sold or used for advertising or research. The publisher and the service providers are named in the privacy policy. A parent can export the household’s data, and any user can delete their account, in the app.
```

Si Apple maintient son refus, il faudra publier au nom d'une structure (société ou association) : une décision de Thomas, à ne prendre qu'à ce moment-là.
