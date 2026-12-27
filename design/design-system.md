# Design system — Serelina v1.0

La version visuelle est sur le canvas, page « ★ Design system », et dans `canvas/Ref-*.dc.html` et `canvas/Charte-Couleurs.dc.html`. Ce fichier en est la version texte, pour les développeurs.

## 1. Couleurs

Six couleurs, et seulement elles. Ni blanc pur, ni noir pur, ni gris.

| Jeton | Hex | Usage |
|---|---|---|
| `indigo` | `#1A1D3A` | Texte (clair), bouton principal (clair), sommeil (clair), fond de l'app (sombre) |
| `nuit` | `#12142A` | Cartes et feuilles (sombre), mode nuit, texte des boutons Crème |
| `ardoise` | `#3B5A7A` | Texte secondaire (clair), filets (sombre), avatars, sommeil (sombre), sorties |
| `sable` | `#C9A46C` | Repas uniquement. Jamais du texte, jamais un état, jamais une sélection |
| `sable-clair` | `#E6C48E` | Filets et contours (clair), biberon (données) |
| `creme` | `#F7F3EC` | Fond (clair), texte (sombre), bouton principal (sombre) |

Exceptions autorisées :

- **Transparences des couleurs de texte** : texte-2 et texte-3 (Crème 65 % / 40 % en sombre, Indigo 40 % en clair), voile d'appui et de sélection (8–12 %), fond assombri derrière une feuille (Indigo 40 % en clair, Nuit 60 % en sombre).
- **Rouge d'alerte `#B3261E`**, usage restreint : actions définitives (supprimer le compte, les données d'un foyer, retirer définitivement un membre, quitter le foyer, supprimer le profil d'un enfant, supprimer un compte en admin) et erreurs bloquantes de saisie (contour et icône du champ ; message rouge en clair, Crème en sombre). Jamais pour un avertissement, une fièvre, une donnée, une décoration, ni pour supprimer une saisie ou jeter une poche.
- **Dégradé de marque** 165° : indigo → ardoise à 58 % → sable. Réservé à l'identité (icône d'app, favicon, bienvenue, site). L'écran de lancement des apps est en Indigo uni : iOS n'y sait pas afficher un dégradé.

### Thèmes

| Rôle | Clair | Sombre |
|---|---|---|
| fond | crème | indigo |
| surface (carte) | crème + filet sable-clair 1 px | nuit, sans filet (« en creux ») |
| texte | indigo | crème 100 % |
| texte-2 | ardoise | crème 65 % |
| texte-3 | indigo 40 % | crème 40 % |
| filet | sable-clair | ardoise |
| barre d'onglets | crème + filet en haut | nuit, sans filet |
| bouton principal | indigo, texte crème | crème, texte nuit |
| bouton secondaire | contour indigo 1,5 px | hors carte : contour crème 1,5 px ; dans une carte nuit : plein indigo |
| mode nuit | — | fond nuit (sombre même en thème clair) ; cartes et boutons secondaires en indigo |

Texte posé sur du Sable : toujours Indigo (contraste 7:1 ; le Crème sur Sable fait 2,1:1).

### Couleurs des données (piste 1 : une couleur = un sens, une forme par type)

| Donnée | Forme | Clair | Sombre |
|---|---|---|---|
| Sommeil | bloc | indigo | ardoise |
| Repas, tétée | barre, à sa vraie durée (un trait si elle est courte) | sable | sable |
| Biberon | trait clair | sable-clair | sable-clair |
| Couche | point | ardoise | crème |
| Médicament | losange | couleur du texte | couleur du texte |
| Température | point | couleur du texte | couleur du texte |
| Sortie | bande hachurée au-dessus | ardoise | ardoise |
| Contraction | bloc | couleur du texte | couleur du texte |

Deuxième catégorie d'un même type : en contour (ex. nuit pleine, siestes en contour ; sommeil plein, fenêtres d'éveil en contour). Sable et Sable clair côte à côte : toujours un espace de 2 et une légende.

## 2. Typographie

Inter uniquement, quatre graisses (400, 500, 600, 700). Tailles en pt (iOS) / sp (Android), à la taille de texte standard.

| Jeton | Taille / interligne | Graisse | Réglages | Usage |
|---|---|---|---|---|
| `titre-ecran` | 34 / 40 | 700 | −0,02 em | Titre de l'écran |
| `chrono` | 56 / 60 | 700 | −0,02 em, chiffres tabulaires | Minuteur |
| `chrono-s` | 28 / 32 | 700 | −0,02 em, tabulaires | Deuxième minuteur d'une carte |
| `valeur` | 34 / 40 | 700 | tabulaires | Valeur réglée dans une feuille (roue, + / −) |
| `chiffre` | 24 / 30 | 700 | −0,01 em, tabulaires | Valeur principale d'une carte |
| `chiffre-s` | 17 / 22 | 600 | tabulaires | Compteurs |
| `titre-feuille` | 20 / 26 | 700 | — | Titre d'une feuille |
| `titre` | 17 / 22 | 600 | — | Panneau, détail |
| `corps` | 15 / 22 | 400 | — | Listes, texte courant |
| `bouton` | 15 / 20 | 600 | — | Boutons, pastilles |
| `libelle` | 13 / 18 | 400 | — | Titre de carte, date (texte-2) |
| `libelle-fort` | 13 / 18 | 600 | — | Nom d'un groupe de pastilles, personne d'une feuille |
| `legende` | 11 / 14 | 500 | +0,01 em, tabulaires | Unités, axes, onglets |
| `marque` | — | 500 | +0,32 em, capitales | Logotype uniquement |

Règles : formats selon la langue (heure du jour, durées, décimales, unités, dates, ponctuation) ; chrono toujours avec deux-points ; un seul gros chiffre par carte ; pas de capitales dans l'app ; taille du texte du téléphone respectée ; libellés d'onglet de 11 caractères au plus.

**Texte trop long** : jamais réduire la taille ; un nom passe sur deux lignes au plus, avec césure selon la langue ; une valeur secondaire tient sur une ligne et se coupe avec « … » ; si un mot ne tient toujours pas, la mise en page change (les boutons côte à côte passent l'un sous l'autre).

## 3. Espacements, formes, tailles

- Espacements (grille de 4) : 4, 8, 12, 16, 24, 32, 48.
- Marges de l'écran : 16 (téléphone), 24 (moyen), 32 (large). Dans une feuille : 20.
- Rayons : 8 (case, étiquette), 12 (champ), 20 (carte, panneau, tuile du +), 28 (haut des feuilles), pilule (bouton, pastille, avatar).
- Tailles : cible tactile 48 × 48 ; bouton 44 (dans une carte), 52 (bas de feuille), 64 (plage de nuit), 92 (côté d'une tétée, la nuit), 120 (contraction). Ce sont des minimums : tout grandit avec la taille de texte du téléphone.
- Traits : filet 1 px ; contour de bouton 1,5 px. Aucune ombre : les niveaux viennent des fonds.
- Carte type : intérieur 16, 8 entre les lignes, rayon 20, 12 entre deux cartes.

## 4. Icônes

Lucide (licence ISC) + six icônes Serelina dessinées sur la même grille (24, trait 2, bouts arrondis, sans remplissage). Taille 24 dans l'interface, 28 dans les tuiles du +. Couleur : celle du texte, jamais une couleur de donnée. Fichiers dans `assets/svg/icones/`.

| Usage | Icône |
|---|---|
| Aujourd'hui, Journal, Tendances, Foyer, Noter | lucide sun, calendar, chart-line, users, plus |
| Tétée, biberon, couche, sortie, tummy time, tire-lait | serelina tetee, biberon, couche, sortie, tummy-time, tire-lait |
| Sommeil, médicament, température, contraction, congeler | lucide moon, pill, thermometer, activity, snowflake |
| Réglages, fermer, retour, modifier, supprimer | lucide settings, x, chevron-left, pencil, trash-2 |

Une icône seulement si elle distingue (pas d'icône répétée sur trois boutons du même type).

## 5. Composants

- **Boutons** : pilule. Principal plein ; secondaire en contour (ou plein Indigo dans une carte Nuit) ; désactivé : contour et texte-3, jamais de fond grisé ; texte ; alerte (rouge, restreint) ; géant 120.
- **Retour d'appui (K2)** : celui de la plateforme. iPhone : l'élément passe à 50 % d'opacité à l'appui, puis revient en 250 ms ; Compose ne le fournit pas, l'effet est écrit une fois dans `FadeIndication.kt`. Android et web : fourni par Compose (Material 3 : onde de la couleur du texte, voile de 8 % au survol et 10 % à l'appui, donc toujours plus pâle qu'une sélection, à 12 %).
- **Pastilles, sélecteur segmenté** : sélection remplie de la couleur du texte (jamais le Sable). Pastilles de filtre (Journal) : plus petites (13/600), sur une ligne qui défile ; une coche quand plusieurs peuvent être choisies.
- **Champs** : rayon 12 ; focus contour 2 px texte ; erreur bloquante en rouge (K1).
- **Case à cocher** (rayon 8), **interrupteur** (piste couleur du texte quand actif).
- **Valeurs sans clavier** : + / − avec le pas écrit, roue.
- **Listes** : ligne de 52 minimum. Ligne destructive : icône rouge, texte rouge en clair, Crème en sombre.
- **Carte du minuteur** : point de la couleur de donnée, chrono 56 ; en pause, chrono en texte-3 et « Reprendre » en principal ; deux minuteurs empilés ; mini-barre de 56 sur les autres onglets.
- **Frises** : 24 h glissante avec légende compacte ; Journal jour / semaine / mois.
- **Graphiques** : barres fines, extrémité arrondie de 4, quadrillage discret, moyenne en pointillé texte-2, bulle à l'appui ; un seul axe ; textes en couleur de texte.
- **Feuilles** (téléphone) : montent du bas, rayon 28, poignée, fond assombri ; en sombre, la feuille est Nuit et son contenu suit la règle des cartes. Panneau à droite en tablette et web.
- **Mot posé sur l'écran** (« Mise à jour… ») : pilule de 44 centrée, Indigo plein en clair ; en sombre et la nuit, couleur de carte avec un filet. Sans rond d'attente.
- **Valeur pré-remplie** : toujours dire d'où elle vient.
- **Navigation** : barre d'onglets (5 colonnes, 12 de marge, actif en couleur de texte Semibold, inactifs texte-3), rail, barre latérale (actif : voile de la couleur du texte à 12 %). Un libellé d'onglet trop long pour sa colonne rétrécit un peu, il n'est jamais coupé (« Aujourd'hui » à 320 de large).

**Dans le code** : tout est dans `serelina/clients/ui`, paquets `theme` (jetons) et `components`. La page de démonstration (`showcase`) les montre tous : dans une version de test, appui long sur le logo de l'écran de bienvenue. Les icônes se régénèrent avec `serelina/clients/ui/tools/icones.py`.

Une note avec une icône (« Le rôle est choisi à l'invitation… ») a toujours son cadre dans l'app, même quand une planche la montre sans. Une ligne qui se déplie sur place a un chevron vers le bas, puis vers le haut ; vers la droite, il mène ailleurs.

## 6. Logo

Le logo n'apparaît pas dans l'interface au quotidien (règle d'Apple) : ouverture de l'app (la fleur et les points tournent en sens inverse, `decisions.md`, « Ouverture de l'app »), bienvenue, À propos, barre latérale du web, site, icône d'app. Le + reste un +. Fichiers dans `assets/svg/`.

Bandeau des e-mails (B-118) : `serelina-bandeau-email.svg`, le logo horizontal sur fond sombre, centré sur une bande Indigo. Planche `HF-Emails`.

Taille dans l'icône d'app (P-22) : le symbole occupe 72 % de la largeur visible, sur iOS comme sur Android, où il reste dans la zone sûre (55 sur 66). Le PNG de l'iPhone (`AppIcon.appiconset/icone-1024.png`) se tire de `serelina-icone-app-1024.svg`, sans transparence ; les fichiers Android reprennent les SVG `serelina-android-*`.
