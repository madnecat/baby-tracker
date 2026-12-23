# Ouvert et à faire — Serelina v1.0

État au 23 décembre 2026.

## Design

**B-011 « Adapter le design aux décisions prises » : planches à jour le 22 déc.** Les écrans qui manquaient ont été dessinés par groupe, validés par Thomas, puis intégrés dans les planches HF : foyer et personnes, congélateur et médicaments, Aujourd'hui et croissance. Les corrections simples sont faites aussi. La maquette des e-mails se fait dans B-118 « E-mails aux couleurs de Serelina ».

Les planches HF font foi. Les planches basse fidélité (`Foyer`, `Tailles-Foyer`, `Tendances`, `Today`, `Tailles-Web`…) gardent d'anciens choix. On ne « supprime » pas un enfant, on écrit « Supprimer le profil de Léa ».

### À trancher

- (B-107) H3.5 ne permet pas de retirer une pause de tétée (la 0.20 le permettait) : soit dessiner « Retirer » sur chaque pause (l'API acceptera alors `pauses` en `PATCH` d'une tétée terminée), soit accepter la perte.

- (B-119) une personne retirée qui note quelque chose dans son nouveau foyer vide ne peut plus être réinvitée (`ALREADY_IN_HOUSEHOLD`), même si elle efface tout : une poche jetée ou un médicament retiré compte encore.

### Consignes pour les cartes d'écran

Rien à redessiner avant de coder : chaque carte lit sa liste au démarrage, et « À trancher » juste au-dessus. Un report vers une carte d'écran s'écrit ici, dans sa liste.

#### C-204 (Bienvenue, compte, onboarding)

- (C-216) états que l'app sait distinguer, pas encore dessinés : l'ouverture, avant de savoir qui est connecté ; serveur injoignable à l'ouverture, avec « Réessayer » et sans proposer de se reconnecter ; panne pendant la connexion (H7.9).
- (C-216) choisir Bienvenue ou Aujourd'hui d'après l'état de la session ; retirer l'écran d'essai « Connexion et temps réel ».
- (C-203) clavier sous un champ : pas encore géré, ni dans `ScrollingColumn` (réservée aux écrans à onglets) ni dans le gabarit à écrire ici ; cette carte est la première à mettre des champs dans un écran.
- (C-202) champs : déclarer leur contenu (e-mail, nouveau mot de passe) pour le remplissage automatique ; ne pas garder le mot de passe dans l'état sauvegardé d'Android ; liens dans le texte des cases de consentement (le lecteur d'écran, qui doit lire le libellé puis le texte saisi, se vérifie dans P-19 « Accessibilité : lecteur d'écran et grand texte », après la v1.0).
- (B-105) H7.8 « Invitation reçue » n'a pas d'état pour `INVITATION_INVALID` (lien expiré, annulé ou déjà utilisé) ni pour `ALREADY_MEMBER` (`ALREADY_IN_HOUSEHOLD` est déjà dans `audit-design.md`) ; ni de texte quand `inviterName` manque (compte de qui invite supprimé) : « Invitation à rejoindre le foyer de Léa ». Le texte « Aujourd'hui et le + seulement » vaut pour un aidant : écrire celui d'un parent.
- (B-106) roues de date bornées comme l'API (fuseau du foyer) dans H7.4 (naissance jamais après aujourd'hui) et H7.4 bis (date prévue de 6 semaines avant à 300 jours après aujourd'hui).
- messages d'erreur du compte, codes déjà renvoyés par l'API (B-103) mais sans état dessiné. H7.9 « Connexion » : `INVALID_CREDENTIALS` (e-mail ou mot de passe faux, sans dire lequel), `TOO_MANY_ATTEMPTS` (trop d’essais depuis ce réseau, réessayer plus tard), `EMAIL_NOT_VERIFIED` (proposer d'aller sur H7.2 bis « Confirmer l'adresse » avec l'adresse tapée, pour renvoyer le lien) et `ACCOUNT_BLOCKED` (déjà listé dans `audit-design.md`). H7.2 « Le compte » : `CONSENT_REQUIRED` en filet de sécurité (le bouton reste inactif sans les deux cases) et `TOO_MANY_ATTEMPTS` (un e-mail de confirmation est déjà parti il y a moins d'une minute : aller sur H7.2 bis). H6.7 « Mot de passe » : `CURRENT_PASSWORD_WRONG` et `TOO_MANY_ATTEMPTS` (5 essais en 15 minutes).
- lien de confirmation d'adresse expiré ou déjà utilisé (`TOKEN_INVALID` sur `POST /auth/verify-email`, lien valable 24 h) : aucun écran. H7.15 « Lien expiré » ne parle que du mot de passe oublié (« plus d'une heure »). Ajouter une variante « Lien de confirmation expiré » qui mène à « Renvoyer l'e-mail » (adresse à retaper si l'appareil ne la connaît pas) ou à la connexion.
- (B-114) compte bloqué : en plus de H7.9, H7.13 « Nouveau mot de passe » reçoit aussi `ACCOUNT_BLOCKED`. Le message donne une adresse de contact : un compte bloqué ne peut plus exporter ni supprimer ses données dans l'app.
- (B-119) H7.6 et H7.8 : « Aujourd'hui et le + seulement » oublie le congélateur ; reprendre le texte de H5.5 (« le congélateur s'il y a des poches »).

- (C-201) contraste du Crème sur le bas du dégradé, à trancher avant de coder : sur H7.1, « Gratuit · open source… », « Se connecter », « Scanner le QR code » et « Français » sont entre 2,6 et 3,8 pour 1, sous le minimum de 4,5. Même défaut en paysage sur l'écran provisoire de C-201 (« Réessayer » descend à 3,5). Pistes : texte Indigo en bas, ou dégradé décalé.
- (C-201) phrase de marque en anglais, à valider par Thomas : « Log everything one-handed, understand it all at a glance. »
- (C-201) deux tailles pour le mot-symbole de l'écran de bienvenue : H7.1 (22 px, retenue dans l'app) et `serelina-logo-vertical-sur-fond-sombre.svg` (bien plus grand). Le SVG du mot-symbole rogne aussi le S de quelques dixièmes : agrandir son cadre.

#### C-205 (Aujourd'hui)

- (C-216) états que l'app sait distinguer, pas encore dessinés ; cet écran sert de modèle aux autres : premier chargement ; échec sans rien à montrer ; dernière réponse gardée, avec la mention qu'elle n'est pas à jour.
- (C-216) chronos calés sur l'heure du serveur (`serverNow`).
- (C-202) frise des 24 h : à écrire avec cet écran, qui fournit ses données.
- (B-112) `PUT …/display-preferences` doit devenir un `PATCH` avant la sortie des apps (`docs/v1/api.md`).
- (C-202) à trancher : les planches disent qu'un appui sur une carte ouvre son détail, mais aucun détail n'est dessiné pour « Prochain sommeil ». Sans destination, une carte ne réagit pas à l'appui (retour de Thomas du 22 déc.).
- (B-119) carte Congélateur de l'aidant à 0 poche (il vient de prendre la dernière et peut encore annuler) : ne pas écrire « 0 poche · 0 ml · décongeler du lait », mais par exemple « Aucune poche · annuler la décongélation ». L'app la retire d'elle-même à `undoableUntil` : aucun avis n'arrive à ce moment-là.
- (B-107) une carte de minuteur s'affiche même si sa fonction a été désactivée entre-temps (contraction en cours au jour J), pour pouvoir l'arrêter : l'API accepte toujours l'arrêt.

- (C-203) « Changer de personne » en large : H10.8 dessine une bulle qui part du bloc en bas de la barre latérale ; le contenu provisoire s'ouvre dans le panneau de droite. H6.2 montre encore « Soutenir Serelina », retiré de la v1.0.
- (C-203) la nuit, la barre d'onglets s'efface (H1.15 à H1.17 : icônes seules, + en contour) et le « + Noter » d'un aidant est en Indigo (H1.21). Aujourd'hui, les deux gardent leur dessin habituel : à faire avec l'écran de nuit, et décider si cela vaut pour les autres onglets.

#### C-206 (Saisie)

- feuilles **Sortie** et **Temps sur le ventre** : pas dessinées. Même modèle que Sommeil (H2.9 ; `docs/v1/audit-design.md`). Temps sur le ventre : selon l'avancement (`decisions.md`).
- (C-216) états que l'app sait distinguer, pas encore dessinés : saisie non enregistrée faute de réseau. Elle a pu passer quand même : renvoyer avec le même identifiant, l'API ne crée alors pas de doublon.
- (C-203) pliant à moitié ouvert pendant un minuteur (chrono en haut, boutons en bas) : pas encore géré.
- (C-202) règle du 22 déc. : une feuille de saisie se remplit, puis « Enregistrer » la ferme. **H2.13 Médicaments** ne la suit pas (« Donner » note la dose habituelle sans autre étape) : à trancher avec Thomas.
- (C-202) composants à ajouter avec leur écran : bouton principal à deux lignes (« Dort maintenant », « démarre le minuteur »), ligne de liste avec un bouton à droite (« Donner », de 44 et non 40 : minimum de la charte).
- (C-202) contraste à trancher : en sombre, l'icône rouge d'une ligne destructive (`#B3261E`, voulue par la charte) est à 2,5 à 2,8 pour 1 sur le fond, sous les 3 pour 1 conseillés pour une icône. Le texte à côté, en Crème, se lit bien.
- (B-119) H7.3 sexies « Le + sans enfant » : ajouter la tuile « Congeler une poche », toujours là pour un parent.
- (B-106) un enfant à venir sans prénom : le libellé « À venir » et son icône (H5.1) sont à reprendre dans le sélecteur du + et la carte « La naissance ».
- (B-107) deux minuteurs au plus par personne, jamais deux du même type (`TIMER_LIMIT_REACHED`) : pas d'écran pour ce refus (troisième minuteur, ou « Tétée » alors qu'une tétée tourne déjà sur un autre téléphone). Proposer d'ouvrir le minuteur en cours plutôt qu'un message d'erreur (l'erreur ne dit pas lequel : l'app recharge Aujourd'hui pour le trouver).
- (B-107) l'état « en pause » existe dans `Ref-Minuteur` §1 (carte) mais pas en haute fidélité : H2.3, la mini-barre (H2.4) et l'écran verrouillé (H2.5, où « Pause » doit devenir « Reprendre ») sont à aligner sur ce modèle.
- (B-107) le refus « cette saisie est désactivée » (`FEATURE_DISABLED`, fonction retirée sur un autre téléphone pendant que la feuille était ouverte) n'a pas de message.
- (B-107) en impérial, la roue de H2.18 montre les dixièmes de °C convertis (pas d'environ 0,2 °F), bornée de 86 à 113 °F (30,0–45,0 °C, bornes de l'API).

#### C-207 (Journal)

- (C-202) frises du Journal : à écrire avec cet écran, qui fournit leurs données.
- (C-203) le Journal se sépare en liste et détail dès 500 de large.
- (C-202) petite taille du sélecteur segmenté (13/600, marge 7), aussi pour C-208 (Tendances).
- (B-107) le lieu d'une sortie (repris de la 0.20) n'est ni saisi ni affiché : l'afficher en lecture dans le détail d'une sortie du Journal, sans champ de saisie (zéro clavier).
- (B-112) H3.4 Mois : seul le résumé du sommeil est dessiné. Pour « Repas » et « Couches », l'API donne la moyenne par jour et celle du mois d'avant, pas de « plus longue nuit » : dessiner ces deux résumés (« 8 repas par jour · + 1 par rapport à octobre »).
- (B-117) tétée « des deux côtés » reprise de la 0.20, sans temps par côté : dans H3.1 et H3.5, afficher la durée moins les pauses (pas la somme des côtés) et « commencée à gauche · répartition non notée » ; dans H1.1, « Tétée » sans dernier côté ; dans « Côtés de tétée » (Tendances), une ligne « N tétées sans répartition ».
- (B-117) une saisie sans auteur peut venir d'un parent qui n'a pas de compte Serelina : un texte neutre plutôt que « ancien membre ».

#### C-208 (Tendances)

- (C-202) graphiques : à écrire avec cet écran, qui fournit leurs données. Petite taille du sélecteur segmenté : voir C-207 (Journal).
- (B-112) `display-preferences` en `PATCH` : voir C-205 (Aujourd'hui).
- (C-203) grand écran (H10.2) : liste à gauche et graphique à droite, en large seulement.
- (B-112) H4.1 montre trois graphiques par défaut ; l'API en ajoute un quatrième, « Nuit et siestes », dès que la fonction est activée (suggestion H4.3, « Activer »). Dessiner la liste par défaut avec « Nuit et siestes » sous « Sommeil par jour ». Une fiche adulte n'a que la température : la dessiner (Tendances d'un parent, aujourd'hui non dessinées).

#### C-209 (Foyer et congélateur)

- (B-119) à régler avant de coder : la personne retirée qu'on ne peut plus réinviter (« À trancher », plus haut).
- (C-203) le Foyer se sépare en liste et détail dès 500 de large. Clavier sous un champ : voir C-204.
- (B-119) H5.22 (aidant) avec un congélateur vide : l'historique et « Annuler », sans « Décongeler du lait » ni « Congeler une poche ». H5.2 et H10.5 disent ce que voit un aidant : reprendre le texte de H5.5.
- (B-105) `Tailles-Foyer` 40.1 montre « l'invitation à droite » quand on la choisit dans la liste : le lien et le QR code ne se remontrent pas (le jeton n'est donné qu'à la création, seul son hachage est gardé). Le détail d'une invitation en attente : son rôle, « expire dans 5 j » et « Annuler », comme H5.1 ; pour un nouveau QR code, « Inviter ».

#### C-210 (Réglages)

- (C-216) états que l'app sait distinguer, pas encore dessinés : déconnexion impossible sans réseau, la personne reste connectée.
- (C-202) thème « Auto » qui suit le téléphone : sur l'iPhone, `SerelinaApp.swift` impose le thème pour colorer l'heure et la batterie, donc Compose ne voit pas le réglage du téléphone.
- (C-203) grand écran (H10.9) : liste et réglage côte à côte, sans retour ni onglet allumé. Clavier sous un champ : voir C-204.
- (B-113) les Réglages d'un **aidant** ne sont pas dessinés (H6.1 à H6.11 sont ceux d'un parent). Sans « Fiche de Léa », « Fonctions à la carte », « Plage de nuit » ni « Exporter » (réservés aux parents) ; avec langue, unités, apparence, compte, consentement, aide, à propos et suppression (H6.11 sans « Exporter d'abord »).
- (B-113) H6.11 : ajouter « Mot de passe oublié ? » comme en H6.7 (sinon un parent qui l'a oublié ne peut pas supprimer son compte ici), le mot de passe faux, « trop d'essais » (compteur commun avec H6.7) ; après la suppression, retour à Bienvenue (H7.1). L'aidant d'un foyer supprimé arrive sur un foyer vide sans explication, comme le membre retiré (note de B-105).
- (B-113) H6.8 : l'export ouvre un choix de format, puis la feuille de partage. « CSV » : un ZIP, un tableau par sujet, pour un tableur ; « JSON » : un seul fichier, complet. Dire que les titres de colonnes sont en anglais et les valeurs en métrique. Dessiner l'attente et l'échec (hors ligne), aussi pour « Exporter d'abord » de H6.11.

#### P-14 (Politique de confidentialité)

- (B-113) Y écrire aussi que les sauvegardes chiffrées gardent une copie des données supprimées, un an au plus.

#### C-211 (Contractions)

- (C-202) H8.3 « Après » se ferme seule (« 7 s » sur le dessin, « 10 s » dans le texte), alors que Thomas a retiré cette fermeture à l'arrêt d'une tétée le 22 déc. À trancher avec lui.
- (B-111) H8.4 onglets « 1 h / 2 h / Depuis 02:15 » : les onglets 1 h et 2 h comptent les contractions de la série la plus récente **commencées** dans la fenêtre (une fenêtre de 2 h qui touche la fin d'une série précédente ne la compte pas) ; « Depuis 02:15 » est la série ouverte. Préciser dans la légende ; dessiner ce que montrent les onglets 1 h et 2 h quand on ouvre une série passée depuis H8.6 (ils parlent de maintenant).
- (B-111) états vides et cas limites des contractions, aucun dessiné : carte « Dernière heure » (H8.1, H8.7) sans contraction dans l'heure ou avec une seule (pas d'écart moyen), aucune contraction du tout (H8.1, H8.4, H8.6), ligne « Depuis 02:15 · 18 contractions » quand aucune série n'est en cours (à masquer ?), une série passée ouverte depuis H8.6 (« un appui ouvre la série dans la vue 4 / 5 ») : les onglets 1 h et 2 h parlent de maintenant, pas de cette série (n'afficher que la série ?).

#### C-217 (Écrans d'administration)

- écran « Serveur » (H10.18, `Tailles-Web` 42.4), au-delà de « cron sur la machine » déjà listé dans `audit-design.md` : « Taille des sauvegardes 2,4 Go · 30 jours » ne correspond pas à ce qui est gardé (7 sauvegardes de nuit quotidiennes, 4 hebdomadaires, 12 mensuelles, et les 10 dernières d'avant migration, `docs/v1/operations.md`) : retirer « 30 jours » ou dire ce qui est gardé ; la taille est celle de toutes les sauvegardes gardées dans Google Drive (B-116). L'exemple « cette nuit 03:00 » : la sauvegarde part à 4 h 15, heure de Paris. Aucun état dessiné pour une sauvegarde échouée (`backup_runs.status = failed`, sans taille) ni pour « aucune sauvegarde encore ».
- (B-114) H10.18 « Serveur », en plus de la ligne sur les sauvegardes plus haut : après un échec, montrer aussi la date et la taille de la dernière réussie. Une sauvegarde « OK » vieille de plus d'un jour doit se voir. « Espace disque libre » est relevé pendant la sauvegarde : le dire.
- (B-114) H10.19 : états manquants : compte bloqué, pas confirmé (sans foyer), administrateur (ni bloquer ni supprimer), aucun compte à cette adresse, journal vide. « Dernière connexion » devient « Dernier usage », vide sans session ouverte. Dessiner la confirmation : mot de passe de l'admin, et motif (abus, demande RGPD, autre) pour bloquer et supprimer ; erreurs « mot de passe faux » et « trop d'essais ». « Réversible : vérifié à chaque connexion » devient « Réversible. Ferme ses sessions et annule ses invitations en attente. » Journal : « demande RGPD », sans « par e-mail ». Avant de supprimer, dire si le foyer part aussi (`lastParent`).
- (B-114) H10.18 « Annonce » : retirer les pastilles Info, Maintenance, Nouvelle version ; un champ Message par langue (l'un vide : l'autre s'affiche) ; « Du » vide = tout de suite, « Au » vide = jusqu'au retrait. Montrer l'annonce programmée, en cours ou terminée, avec « Retirer ». Publier remplace la précédente et la remontre à ceux qui l'avaient fermée : le dire. L'aperçu, fait par l'app, montre le message entier (500 caractères, plusieurs lignes). Changer l'exemple « les saisies attendent la fin » : pas de hors-ligne en v1.0.

## Petites décisions encore ouvertes

- Modèle de don (mis de côté ; « Soutenir Serelina » retiré de la v1.0 le 14 déc.)
- Langues prioritaires (la liste des langues dans les maquettes est provisoire)
- Option « mon propre serveur » ?

## Plus tard (hors v1.0)

- Rendez-vous, diversification alimentaire, premières fois : non dessinés, reportés le 8 déc. (`docs/v1/backlog.md`, « Après la v1.0 »)
- Notifications et rappels (médicaments, rendez-vous, saisies des autres) : demandent des tâches planifiées
- Écran « veilleuse » sur pliant posé, la nuit
- Export PDF pour le pédiatre
- Vue « tous les enfants », garde partagée, recherche
- Refonte de l'algorithme de sommeil
- Liste des appareils connectés (sessions) — la v1.0 garde seulement « Me déconnecter de mes autres appareils »

## Assets

- PNG aux tailles exigées par les stores : à générer depuis `assets/svg/` au moment du développement
- Badges officiels App Store et Google Play : à prendre chez Apple et Google (non redessinés)

## Actions de Thomas

- Identifiant d'app
- Réserver « Serelina » sur l'App Store et Google Play
- Recherche de marque (TMview)
