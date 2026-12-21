# Ouvert et à faire — Serelina v1.0

État au 14 décembre 2026.

## Design à reprendre

- B-011 « Adapter le design » : corriger les maquettes selon `docs/v1/audit-design.md` (écarts, écrans manquants, les trois choix du 14 déc.). Attend le travail sur le front.
- B-011 (vu par B-105, 20 déc.) : H5.1 montre « Papi · Invitation en attente » alors qu'une invitation n'a pas de nom (H5.2 ne demande que le rôle, l'API ne stocke que le rôle et la date limite) : écrire le rôle à la place (« Aidant · invitation en attente · expire dans 5 j »).
- B-011 (vu par B-105) : la personne retirée d'un foyer retrouve un foyer vide à elle (décision de Thomas du 20 déc.) ; H5.6 « Pour revenir, il faudra une nouvelle invitation » reste juste.
- B-011 (vu par B-105, relecture design) : à sa prochaine ouverture, la personne retirée arrive sur Aujourd'hui sans enfant (H7.3 bis), parent de son foyer vide, sans rien qui dise pourquoi. Décider s'il faut un message ; l'API ne le signale pas aujourd'hui (à ajouter si l'écran est dessiné).
- B-011 (vu par B-105) : se retirer soi-même (un parent quitte le foyer, permis s'il reste un autre parent) et se passer soi-même aidant ne sont pas dessinés : H5.5 sur sa propre ligne (« Thomas · vous ») doit dire « Quitter le foyer » et prévenir qu'on perd l'accès au Foyer ; `LAST_PARENT` (dernier parent) n'a pas de message.
- B-011 (vu par B-105) : H5.7 « Changer de personne » ne liste que les fiches adultes des parents actuels (`accountId` présent dans `GET /me`) ; la fiche d'un parent retiré ou devenu aidant reste dans le foyer avec ses saisies (contractions, médicaments), sans entrée dans H5.7. Dire où on la retrouve (Journal seulement ?), ou l'accepter ainsi.
- B-011 (vu par B-105) : H7.8 « Invitation reçue » n'a pas d'état pour `INVITATION_INVALID` (lien expiré, annulé ou déjà utilisé) ni pour `ALREADY_MEMBER` (`ALREADY_IN_HOUSEHOLD` est déjà dans `audit-design.md`) ; ni de texte quand `inviterName` manque (compte de qui invite supprimé) : « Invitation à rejoindre le foyer de Léa ». Le texte « Aujourd'hui et le + seulement » vaut pour un aidant : écrire celui d'un parent.
- B-011 (vu par B-105) : `Tailles-Foyer` 40.1 montre « l'invitation à droite » quand on la choisit dans la liste : le lien et le QR code ne se remontrent pas (le jeton n'est donné qu'à la création, seul son hachage est gardé). Le détail d'une invitation en attente : son rôle, « expire dans 5 j » et « Annuler », comme H5.1 ; pour un nouveau QR code, « Inviter ».
- B-011 (vu par B-105) : H5.2 et H7.6 affichent le QR code tout de suite avec le rôle en pastilles ; changer de rôle remplace l'invitation (l'ancienne est annulée, `api.md`). Rien à redessiner, mais la légende peut le dire.
- B-011 (vu par B-106, 20 déc.) : supprimer un enfant (`DELETE …/persons/{p}`, efface toutes ses saisies, mesures et médicaments, sans retour) n'a aucun écran : H5.3 n'a ni ligne « Supprimer cet enfant », ni confirmation qui dise ce qui part. Ajouter la ligne en bas de H5.3 et la confirmation, sur le modèle de H5.6 « Retirer du foyer » (couleur de la confirmation à choisir).
- B-011 (vu par B-106) : un enfant à venir sans prénom (permis par H7.4 bis) n'est dessiné nulle part : libellé et initiale de l'avatar dans H5.1, H5.7, le sélecteur du + et la carte « La naissance ». Le ton exclut « bébé » : par ex. « À venir · prévu le 12 oct. ». H5.3 n'existe qu'en version « née » : dessiner la fiche d'un enfant à venir (« Date prévue », prénom facultatif, lien vers H7.10).
- B-011 (vu par B-106) : H7.5 « Ce qui sera suivi » regroupe « Tétée et biberon » sur une ligne, alors que H6.3 a deux interrupteurs et l'API deux fonctions (`breastfeeding`, `bottle`) : faire deux lignes dans H7.5, comme H6.3. Un nouvel enfant a 5 fonctions actives (les essentiels).
- B-011 (vu par B-106) : roues de date bornées comme l'API (fuseau du foyer) : naissance jamais après aujourd'hui (H7.4, H7.10, H5.3) ; date prévue entre 6 semaines avant et 10 mois après aujourd'hui (H7.4 bis). H7.10 : « Maintenant » devient « Aujourd'hui · Hier · Autre… » (date seule) ; le prénom y est obligatoire s'il n'y en a pas encore.
- B-011 (vu par B-106) : légende de H7.10 « les contractions se masquent, les essentiels s'activent » : l'API masque « Grossesse et contractions » sur les fiches adultes seulement s'il ne reste plus d'enfant à venir, et les essentiels sont déjà actifs dès l'ajout d'un enfant à venir (un choix fait avant est gardé). Ajuster le texte.
- B-011 (vu par B-106) : après H7.4 bis (enfant à venir), personne n'a « Grossesse et contractions » : aucune fiche adulte ne l'a par défaut, et H7.5 ne montre que les fonctions de l'enfant. Dessiner où la personne enceinte l'active (écran « Fonctions d'un parent », déjà manquant dans `audit-design.md`, ou une ligne dans H7.5 « Grossesse et contractions · pour [parent] »). L'API ne refuse jamais l'activation sur une fiche adulte.
- B-011 (vu par B-107, 20 déc.) : la qualité d'une tétée est une seule pastille (H2.6, « une pastille, ou pas du tout ») ; la 0.20 en permettait plusieurs. Les tétées reprises de la 0.20 gardent la plus parlante (`migration-0.20.md`). Choix confirmé par Thomas le 21 déc. : rien à redessiner.
- B-011 (vu par B-107) : deux minuteurs au plus par personne, jamais deux du même type (`TIMER_LIMIT_REACHED`) : pas d'écran pour ce refus (troisième minuteur, ou « Tétée » alors qu'une tétée tourne déjà sur un autre téléphone). Proposer d'ouvrir le minuteur en cours plutôt qu'un message d'erreur (l'erreur ne dit pas lequel : l'app recharge Aujourd'hui pour le trouver).
- B-011 (vu par B-107) : l'état « en pause » existe dans `Ref-Minuteur` §1 (carte) mais pas en haute fidélité : H2.3, la mini-barre (H2.4) et l'écran verrouillé (H2.5, où « Pause » doit devenir « Reprendre ») sont à aligner sur ce modèle.
- B-011 (vu par B-107) : retirer « Pause » du minuteur de sommeil dans H2.10 et dans `Ref-Minuteur` §1 (deux cartes « Sommeil en cours ») : seule la tétée se met en pause (`pause`, `resume`, `switchSide`), comme dans la 0.20 ; sommeil, sortie, temps sur le ventre et contraction ne font que s'arrêter (« Réveil », « Terminer »). Un réveil puis un nouveau sommeil font deux saisies. Les autres planches (Aujourd'hui, Nav-B) n'ont déjà que « Réveil ».
- B-011 (vu par B-107) : H3.5 ne permet pas de retirer une pause de tétée (la 0.20 le permettait) : soit dessiner « Retirer » sur chaque pause (l'API acceptera alors `pauses` en `PATCH` d'une tétée terminée), soit accepter la perte.
- B-011 (vu par B-107) : H3.5 : chiffres incohérents (« 14:02 → 14:29 », 3 min de pause, côtés 15 + 12 = 27 min) : écrire « 14:02 → 14:32 » ; la durée d'une tétée affichée = somme des côtés. Reprendre aussi les deux rangées de H2.6 (qualité : quatre pastilles ; « Après » : deux), au lieu d'une rangée mêlée.
- B-011 (vu par B-107) : le lieu d'une sortie (repris de la 0.20) n'est ni saisi ni affiché : l'afficher en lecture dans le détail d'une sortie du Journal, sans champ de saisie (zéro clavier).
- B-011 (vu par B-108) : unités fixées par B-108 : `ml`, `mg`, `g`, goutte (`drop`), comprimé (`tablet`), traduites par l'app (une fiche reprise de la 0.20 peut en avoir une autre, affichée telle quelle). Ajouter « g » à H2.14 (paracétamol adulte 1 g, H1.14) et un choix d'unité à H2.15 et H2.16 ; un pas de ± selon l'unité (0,5 ne va ni aux gouttes ni à 400 mg).
- B-011 (vu par B-108) : H2.15 : le « Préréglage » devient « Nom suggéré » : il ne remplit que le nom ; dose, écart entre deux prises, « 1 fois / jour » et maximum restent vides, toujours saisis par le parent (décision du 21 déc. : aucun conseil de prise), pour un enfant comme pour un adulte ; corriger l'exemple 2,5 ml et retirer « (selon le pays) ». H2.13 : sur une fiche sans dose habituelle, « Donner » ouvre la feuille d'une dose (H2.14) au lieu d'enregistrer une prise sans quantité.
- B-011 (vu par B-108) : H2.15 et H2.16 : quand « 1 fois / jour » est choisi, masquer « Maximum par 24 h » (l'API le refuse).
- B-011 (vu par B-109, 21 déc.) : dessiner la feuille « + mesure » de H4.6 (déjà listée dans `audit-design.md`) : date (Aujourd'hui · Hier · Autre…, roue bornée de la naissance à aujourd'hui, fuseau du foyer), poids, taille, tour de tête au + / −, chacun facultatif (au moins une valeur : un état « non mesuré » par ligne, pré-rempli avec la dernière mesure). Bornes de l'API : poids 200 g à 60 kg, taille 15 cm à 1,80 m, tour de tête 15 à 70 cm. En impérial : lb et oz pour le poids, in pour la taille et le tour de tête (H6.5), avec un pas qui retombe sur des grammes et des millimètres entiers.
- B-011 (vu par B-109) : H4.6 ne dit pas comment corriger ou supprimer une mesure (`PUT`, `DELETE …/growth/{id}`, définitif) : toucher une ligne de « Mesures » ouvre la même feuille, avec « Supprimer » et une confirmation sans rouge (modèle de H2.17).
- B-011 (vu par B-109) : la note d'une mesure (`notes`, 500 caractères, reprise de la 0.20) n'est dessinée nulle part. Zéro clavier : l'afficher en lecture dans la feuille d'une mesure, sans champ de saisie (comme le lieu d'une sortie). La feuille la renvoie telle quelle à l'enregistrement.
- B-011 (vu par B-109) : les lignes de « Mesures » (H4.6) montrent « 5,9 kg · 60 cm » : écrire aussi le tour de tête, et le cas d'une mesure partielle (« 38 cm de tour de tête » seul). La plus récente en haut (l'API les donne de la plus ancienne à la plus récente).
- B-011 (vu par B-109) : H4.7 montre les courbes derrière la question « Quelle référence ? » ; l'API n'en donne aucune tant que la référence n'est pas choisie. Dessiner le graphique vide derrière la feuille. La feuille n'a pas de « Plus tard » : elle revient à chaque ouverture de Croissance tant qu'il n'y a pas de choix (« demandé une seule fois » = jusqu'au choix).
- B-011 (vu par B-109) : les tables OMS reprises de la 0.20 s'arrêtent à 24 mois pour la taille (taille couchée) et à 60 mois pour le poids et le tour de tête. Dessiner l'onglet Taille après 24 mois (les points seuls, et une ligne « courbes OMS jusqu'à 2 ans ») et le même cas après 5 ans.
- B-011 (vu par B-109) : « Croissance (OMS) » est dans le catalogue de H4.5, mais sa carte dans la liste des Tendances (H4.1) n'est pas dessinée. Proposer une carte « Croissance › dernière mesure le 2 déc. · 5,9 kg · 60 cm », sans centile, qui ouvre H4.6, et la carte vide (« Aucune mesure · + mesure »). Elle ne suit pas la période 7 j / 30 j / 3 mois.
- B-011 (vu par B-109) : un enfant à venir n'a ni mesure ni courbe (l'API refuse une mesure avant la naissance) : ne pas proposer Croissance, ou dessiner l'état vide « Les courbes commenceront à la naissance ».
- B-011 (vu par B-108) : H2.13 et H2.14 : le nom suggéré est le nom traduit seul (« Paracétamol ») : retirer « (sirop) », ou décider d'un champ « forme ».
- B-011 (vu par B-108) : H2.16 : afficher la valeur actuelle quand elle n'est pas une pastille (« toutes les 5 h », « max 2 », fiches reprises de la 0.20), ou une pastille « Autre… » ; bornes de l'API : 15 min à 92 jours, 1 à 24.
- B-011 (vu par B-108) : H2.13 : dessiner « Vitamine D · donnée aujourd'hui à 8:15 » (bouton désactivé jusqu'à minuit, fuseau du foyer), la ligne d'un « à la demande », et choisir entre « possible depuis 14:00 » et « possible maintenant » (H1.14) quand l'heure est passée depuis longtemps.
- B-011 (vu par B-108) : mode aidant : H2.13 sans « Ajouter un médicament », H2.14 sans lien vers la fiche (réservé aux parents ; l'aidant lit les fiches et donne une dose).
- B-011 (vu par B-108) : « Ajouter » un médicament déjà dans la liste répond `MEDICATION_ALREADY_EXISTS` : proposer d'ouvrir sa fiche (H2.16). Un médicament retiré puis rajouté revient avec ses prises (la prochaine dose en tient compte) : rien à dessiner.
- B-011 (vu par B-107) : en impérial, la roue de H2.18 montre les dixièmes de °C convertis (pas d'environ 0,2 °F), bornée de 86 à 113 °F (30,0–45,0 °C, bornes de l'API).
- B-011 (vu par B-107) : H2.7 : une consistance choisie désactive « Pipi » (l'API refuse une consistance sans selles).
- B-011 (vu par B-107) : la ligne « Côté » de H2.3 disparaît après le premier « Changer » ou « Pause » (ensuite, l'API ne déplace plus le côté en cours par `firstSide`).
- B-011 (vu par B-107) : H2.12 « une zone vide » : l'API refuse deux minuteurs du même type en cours, pas deux saisies passées qui se chevauchent ; c'est l'écran d'ajout après coup qui doit l'empêcher.
- B-011 (vu par B-107) : une carte de minuteur s'affiche même si sa fonction a été désactivée entre-temps (contraction en cours au jour J), pour pouvoir l'arrêter : l'API accepte toujours l'arrêt.
- B-011 (vu par B-107) : le refus « cette saisie est désactivée » (`FEATURE_DISABLED`, fonction retirée sur un autre téléphone pendant que la feuille était ouverte) n'a pas de message.
- B-011 : la durée du lien « mot de passe oublié » est arrêtée côté backend (1 heure, usage unique, B-115 `EmailLinkValidity`) : retirer « À confirmer : durée du lien » de la planche Compte-MotDePasse.
- B-011 : un troisième e-mail « vous avez déjà un compte » (décision du 14 déc., B-115) : les planches Onboarding et Recap-Compte disent encore « deux e-mails », et la page « ★ Décisions » de l'artifact des designs est à mettre à jour.
- B-011 : H6.7 « Mot de passe » montre encore trois champs (actuel, nouveau, « Confirmer ») sans « Afficher » : passer à deux champs, l'actuel et le nouveau avec « Afficher » (décision du 14 déc., déjà suivie par `POST /me/password` de B-103). Dans la légende, la règle s'appelle `PASSWORD_TOO_SHORT` (code d'erreur), pas `PASSWORD_MIN_LENGTH`.
- B-011 : messages d'erreur du compte, codes déjà renvoyés par l'API (B-103) mais sans état dessiné. H7.9 « Connexion » : `INVALID_CREDENTIALS` (e-mail ou mot de passe faux, sans dire lequel), `TOO_MANY_ATTEMPTS` (trop d’essais depuis ce réseau, réessayer plus tard), `EMAIL_NOT_VERIFIED` (proposer d'aller sur H7.2 bis « Confirmer l'adresse » avec l'adresse tapée, pour renvoyer le lien) et `ACCOUNT_BLOCKED` (déjà listé dans `audit-design.md`). H7.2 « Le compte » : `CONSENT_REQUIRED` en filet de sécurité (le bouton reste inactif sans les deux cases) et `TOO_MANY_ATTEMPTS` (un e-mail de confirmation est déjà parti il y a moins d'une minute : aller sur H7.2 bis). H6.7 « Mot de passe » : `CURRENT_PASSWORD_WRONG` et `TOO_MANY_ATTEMPTS` (5 essais en 15 minutes).
- B-011 : lien de confirmation d'adresse expiré ou déjà utilisé (`TOKEN_INVALID` sur `POST /auth/verify-email`, lien valable 24 h) : aucun écran. H7.15 « Lien expiré » ne parle que du mot de passe oublié (« plus d'une heure »). Ajouter une variante « Lien de confirmation expiré » qui mène à « Renvoyer l'e-mail » (adresse à retaper si l'appareil ne la connaît pas) ou à la connexion.
- B-011 : écran « Serveur » (H10.18, `Tailles-Web` 42.4), au-delà de « cron sur la machine » déjà listé dans `audit-design.md` : « Taille des sauvegardes 2,4 Go · 30 jours » ne correspond pas à ce qui est gardé (7 sauvegardes de nuit quotidiennes, 4 hebdomadaires, 12 mensuelles, et les 10 dernières d'avant migration, `docs/v1/operations.md`) : retirer « 30 jours » ou dire ce qui est gardé ; la taille est celle de toutes les sauvegardes gardées dans Google Drive (B-116). L'exemple « cette nuit 03:00 » : la sauvegarde part à 4 h 15, heure de Paris. Aucun état dessiné pour une sauvegarde échouée (`backup_runs.status = failed`, sans taille) ni pour « aucune sauvegarde encore ».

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
