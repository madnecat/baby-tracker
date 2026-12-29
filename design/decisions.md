# Décisions — Serelina v1.0

État au 23 décembre 2026. Les options écartées restent visibles sur le canvas (planches marquées « écarté »).

**Les maquettes haute fidélité suivent ces décisions** depuis le 22 déc. (carte B-011 « Adapter le design aux décisions prises »). Les cas d'erreur et états vides laissés aux cartes d'écran sont dans `todo.md`.

## Produit et identité

- Refonte complète de Baby Tracker 0.20, qui devient **Serelina v1.0**. Les fonctions de la 0.20 restent (la v1.0 en reprend au moins toutes les fonctions), la forme change.
- Apps iOS et Android pour le grand public, **en priorité** ; le site web ensuite (14 déc.), sans page de présentation.
- Gratuit et open source, sans modèle économique. Le don viendra après la v1.0 : **« Soutenir Serelina » est retiré de la v1.0 (14 déc.)**, aucune ligne « bientôt » dans les Réglages.
- Nom : Serelina, inventé, multilingue. Promesse : « Tout noter d'une main, tout comprendre d'un coup d'œil. » Signature : le carnet calme des premiers mois (en anglais « The calm journal for the first months. »).
- Public : les deux parents à égalité, ton neutre voire masculin, jamais « rose ».
- Ton : calme, précis, simple. L'app ne s'adresse pas à l'utilisateur ; vouvoiement si nécessaire. Phrases courtes, chiffres d'abord, prénom de l'enfant. Accords selon le sexe de l'enfant, neutres si non précisé.
- Identité : symbole E5 (douze points qui grandissent en cercle, cinq pétales ronds), couleurs « Aube » (indigo → ardoise → sable), logotype SERELINA en Inter Medium capitales espacées.

## Données, serveur, méthode

- Toutes les données sur le serveur de Thomas, hébergé au Royaume-Uni, sécurisées et sauvegardées. Une base PostgreSQL pour tous les foyers, isolés par une règle de la base (2026-12-08, `docs/v1/base-de-donnees.md`) ; la 0.20 garde sa base SQLite par foyer.
- **v1.0 = une API seule, sans tâche planifiée.** Pas de notifications, pas de rappels, pas d'e-mails de rappel. Seuls e-mails : confirmation d'adresse, mot de passe oublié, et « vous avez déjà un compte » quand on s'inscrit avec une adresse déjà confirmée (ajouté par Thomas le 14 déc., B-115 ; `docs/v1/emails.md`). Les sauvegardes nocturnes restent une tâche de l'infrastructure (CronJob Kubernetes), hors API.
- Ce qui se calcule « à la volée » à l'ouverture d'un écran reste permis (ex. poches qui périment).
- La 0.20 reste en ligne jusqu'à ce que la v1.0 ait fait ses preuves. Code dans `madnecat/baby-tracker`.
- Refonte de l'algorithme de sommeil : chantier séparé, après le redesign.
- **Comptes repris de la 0.20 (14 déc.)** : créés complets, sans écran de consentement ni de confirmation ; le parent se connecte avec son e-mail et son mot de passe de la 0.20 (`docs/v1/migration-0.20.md`).
- **Accessibilité après la v1.0 (22 déc.)** : les essais au lecteur d'écran et en grand texte sont reportés à P-19 (Accessibilité : lecteur d'écran et grand texte). Ce qui est déjà codé reste.
- Méthode : basse fidélité avant toute haute fidélité ; décisions une par une ; on suit les standards de l'industrie plutôt que d'inventer.
- **La v1.0 ne fait que ce qui est dessiné (8 déc.).** Rendez-vous, diversification et premières fois sont reportés après la v1.0 (`docs/v1/backlog.md`, « Après la v1.0 »).
- **Médicaments : noms suggérés seulement (21 déc.)**. L'app suggère des noms (paracétamol, ibuprofène, vitamine D, fer) mais ne pré-remplit ni dose, ni écart entre deux prises, ni maximum : la famille les saisit toujours, l'app ne donne aucun conseil de prise (Thomas).
- **Temps sur le ventre (tummy time) : gardé dans l'API v1.0 (21 déc.)**, « ça ne coûte rien » (Thomas). Dans les apps, selon l'avancement (sa feuille n'est pas dessinée, `audit-design.md`).

## Navigation

- **Un téléphone reste en portrait (22 déc.)**, iPhone et Android. Une tablette et un pliant ouvert tournent librement.
- Barre du bas : Aujourd'hui · Journal · + · Tendances · Foyer.
- Avatar en haut à droite : changer de personne (enfants, puis parents) et ouvrir les Réglages.
- Le + ouvre une feuille avec un sélecteur de personne, ouvert sur la personne affichée. Pas d'appui long sur +, pas de recherche en v1.0.
- Choisir un parent bascule toute l'app sur lui (son Aujourd'hui, son Journal, ses Tendances).
- **Parents non genrés (6 déc.)** : un parent a un prénom, un rôle (parent ou aidant) et ses fonctions activées. « Grossesse et contractions » est une fonction de la personne enceinte. « Maman » et « Papa » ne sont que des prénoms d'exemple dans les maquettes.

## Aujourd'hui

- Uniquement des cartes, chacune ouvre son détail.
- Frise glissante des dernières 24 h (maintenant à droite) avec une **légende compacte toujours visible**, résumé de la nuit le matin, prochain sommeil (estimation), dernières fois, à venir.
- Cartes contextuelles (température récente, poches qui périment, prochaine dose…) et suggestions de fonctions une seule fois.
- Plage de nuit unique et réglable : résumé du matin, mode nuit (sombre même en thème clair), ordre des cartes. « Modifier les cartes » en bas de la liste.
- « Il y a… » se compte depuis la fin, pour une tétée, un sommeil ou une contraction. Contractions : seulement des faits (« écart 11 → 5 min »), ni « plus rapprochées », ni « irrégulières ».
- La nuit, un geste par appui (Thomas, 22 déc.) : pendant un sommeil, le seul bouton est « Réveil » ; la tétée se lance ensuite. Une tétée n'arrête jamais un sommeil toute seule. Pendant une tétée, le chrono remplace « Dernière tétée », sans question sur la qualité à l'arrêt.
- L'annonce s'affiche en haut d'Aujourd'hui pour tous les membres et sur l'accueil sans connexion ; cachée la nuit. La carte s'appelle « Température », jamais « Fièvre ».
- (C-205) Une carte sans détail ne réagit pas à l'appui (Thomas, 22 déc.) : « Prochain sommeil », et « Résumé de la nuit », « Dernières fois », « À venir » et « Médicaments », dont le détail n'est pas dessiné.
- (C-205) Le résumé de la nuit n'apparaît pas tant que rien n'a jamais été noté.
- (C-205) Pas d'heure en haut d'Aujourd'hui, de jour comme de nuit : le système l'affiche juste au-dessus (essai de Thomas du 23 déc., remplace H1.1 et H1.5).
- (C-205) La nuit, le titre est « Nuit » et non le prénom, que l'avatar dit déjà ; le prénom s'écrit au-dessus s'il y a plusieurs enfants (Thomas, 23 déc., remplace H1.5).
- (C-215) Le titre et l'avatar restent à la même place d'un onglet à l'autre (Thomas, 26 déc.) : la petite ligne au-dessus du titre garde sa place même vide (Journal, Nuit), et tient sur une ligne.
- (C-205) Les heures d'une liste ont toujours deux chiffres (« 06:30 », « endormie à 01:52 ») : les planches se contredisent.
- (C-205) Un aidant lit « éveillée depuis 1 h 35 » (H1.11), pas « réveillée à 13:50 » (H5.8) : l'heure se compte sans calcul.
- (C-205) En large, la carte Température mène à la courbe (« Courbe › ») au lieu de « si besoin » (H9.2, H9.4).
- (C-205) Un bouton touché montre qu'il attend jusqu'à ce que l'écran soit à jour ; pendant ce temps, les autres boutons attendent aussi.
- (C-205) Trois états, modèle des autres écrans : premier chargement ; échec sans rien à montrer, avec « Réessayer » ; dernière réponse gardée, avec l'heure à laquelle elle a été reçue.
- (C-205) Grands écrans : les cartes se rangent en colonnes, chacune dans la colonne la plus courte ; la frise prend toute la largeur.
- (C-205) La frise place ses heures à leur vraie position (les planches les espacent également).
- (C-205) Nuit : le thème de nuit vaut pour tous les onglets, la barre s'efface et le + passe en contour. Avant la première réponse du serveur, l'app se fie à la dernière plage de nuit reçue, gardée sur l'appareil (Thomas, 25 déc., C-219). Si elle n'en a aucune (premier lancement, déconnexion, aidant), elle suppose la nuit de 19 h à 7 h à l'heure de l'appareil, la plage d'un nouveau foyer. (Thomas, 26 déc.) La plage de nuit est celle du foyer : ses couleurs valent pour toutes les personnes affichées. Un parent (planche H1.14) et un enfant à venir gardent le contenu de leur écran de jour, aux couleurs de nuit.
- (C-205) Pas de « Pause » sur un sommeil : seule une tétée a une pause.
- (C-205) Température élevée : le numéro d'appel suit le fuseau du foyer (15 en France, 111 au Royaume-Uni) ; ailleurs, aucun numéro.
- (C-205) « Modifier les cartes » : réservé aux parents, pour un enfant né. Déplacer une carte passe l'ordre à « Fixe ». « Automatique » ne règle que l'ordre : une carte éteinte reste masquée, et l'écran le dit (essai de Thomas du 23 déc.).
- (C-205) Congélateur vidé à l'instant par un aidant : « Aucune poche », avec « Annuler » tant que c'est possible.
- (C-205) L'app rouvre sur la dernière personne affichée sur cet appareil.

## Ouverture de l'app

Maquette animée validée par Thomas le 25 déc. 2026 (C-219). La fleur du logo tourne dans un sens, les points dans l'autre.

- **App lancée** : l'écran de marque, dont la fleur tourne, jusqu'à la première réponse. La marque est à la place qu'elle a sur Bienvenue, pas au centre. L'écran de lancement du téléphone reste un Indigo uni, même la nuit, sans logo (règle d'Apple).
- **Retour après 30 min ou plus** : la fleur, sur le fond de l'écran (pas le dégradé, qui ferait passer du clair au foncé puis au clair), pendant qu'Aujourd'hui se met à jour derrière. De 0,8 s, pour ne pas clignoter, à 2,5 s. Un appui la passe. 30 min est notre choix : ni Apple ni Google ne donnent de durée.
- **iPhone** : pendant qu'il rouvre l'app, iOS montre un instant l'ancien écran, une image prise en la quittant. On le garde (Thomas, 25 déc., après essai). Piste écartée : remplacer cette image par la fleur immobile après 20 s d'absence. La fleur passerait alors aussi, sans tourner, à chaque retour entre 20 s et 30 min, et iOS seul choisit quand il refait l'image.
- **Retour plus rapide** : pas de fleur. La première réponse arrive en fondu.
- **Réseau lent** : après 2,5 s, l'ancien écran avec « Mise à jour… » au-dessus de la barre d'onglets (en haut la nuit, où le bas est aux gros boutons), puis le nouveau en fondu. **Sans réseau** : la fleur n'attend pas, l'ancien écran dit « Pas de connexion · à jour à … ».
- **Une feuille, ou une ligne du Journal, est ouverte** : pas de fleur, une saisie commencée ne se cache pas.
- **La nuit** : fond Nuit, logo atténué, plus lent, départ plus doux. L'app le sait avant la réponse, grâce à la plage de nuit gardée sur l'appareil.
- **Passage nuit / jour, app ouverte** : en une seconde, le contenu s'efface, le fond change, le nouveau contenu apparaît ; les deux écrans ne se mélangent pas. Il attend qu'une feuille ouverte se ferme. Changer de personne n'est pas un passage : l'écran change tout de suite.
- **« Réduire les animations »** (réglage du téléphone) : le logo est immobile, seuls restent les fondus ; un lancement qui dure affiche « Mise à jour… ». Android, qui coupe toutes les animations, n'a pas de fondu non plus.

## Journal

- Trois zooms : jour, semaine, mois. Jours de minuit à minuit, trait du « maintenant ».
- Jour : jusqu'à trois frises compactes, sorties en bande de contexte hachurée, liste filtrable avec l'avatar de qui a saisi.
- Semaine : sept frises verticales côte à côte.
- Mois : une petite barre par jour (valeur), qui remplace la carte de chaleur (impossible sans nouvelles nuances). L'anneau des rendez-vous ou premières fois attend ces fonctions, après la v1.0.
- Correction en glissant les poignées sur la frise (zoomée pendant le geste) ; oubli ajouté en dessinant le créneau.
- Supprimer une saisie : couleur normale, sans rouge.
- (C-207) Une seule date choisie pour les trois zooms : passer du mois au jour ouvre ce jour. Pas de flèche « Après » une fois au présent ; toucher la date ramène à aujourd'hui.
- (C-207) Les frises restent entières quand la liste est filtrée. Toucher une saisie sur la frise ouvre son détail. Une nuit commencée la veille est dans la liste du jour, « depuis la veille ».
- (C-207) Corriger et ajouter sont des écrans avec « ‹ Journal », pas une feuille par-dessus la frise : la frise agrandie reste visible, et les poignées ne se battent pas avec le geste qui ferme la feuille. Début et Fin s'ouvrent aussi en roue, pour qui ne peut pas glisser.
- (C-207) Bornes de la correction : pas après maintenant, 5 min au moins. Une saisie instantanée n'a qu'une poignée ; un minuteur en cours, que son début. Un créneau posé sur une autre saisie du même type est refusé avec une phrase.
- (C-207) « Ajouter après coup » est aussi un bouton sous la liste : le geste seul ne se devine pas. Tétée ajoutée : « Côté » est facultatif.
- (C-207) Tétée allongée : le temps ajouté va au premier côté (début avancé) ou au dernier (fin repoussée). Raccourcie, ses deux côtés réduisent dans la même proportion.
- (C-207) Détail : rien ne part sans « Enregistrer », qui n'apparaît que si quelque chose a changé. Les côtés, les pauses et le lieu d'une sortie se lisent sans se changer.
- (C-207) Supprimer demande une confirmation, au lieu d'un « Annuler » après coup : remettre la saisie perdrait son auteur et ses pauses.
- (C-207, Thomas, 24 déc. 2026) Pas de moyen de retirer une pause d'une tétée terminée en v1 : c'est rare, on peut effacer la tétée et la noter à nouveau. Après la v1 : P-21 (Retirer une pause d'une tétée terminée).
- (C-207, Thomas, 25 déc. 2026) La nuit, la barre du téléphone est la même sur tous les onglets : sans fond ni libellés, + en contour (H1.5). L'icône de l'onglet affiché ressort un peu.
- (C-207, Thomas, 25 déc. 2026) Plus long sommeil de nuit : un sommeil qui touche les heures de nuit du foyer compte en entier, et un réveil de moins de 10 min ne le coupe pas (comme la 0.20). Même calcul dans le Journal, les Tendances et le résumé de la nuit d'Aujourd'hui.
- (C-207, Thomas, 25 déc. 2026) Sur téléphone, les Réglages s'ouvrent sans la barre d'onglets (contrairement à H6.1) : on en sort par le retour, vers l'onglet d'où on vient. À toutes les tailles, quitter les Réglages par un onglet les ferme : y revenir ne les rouvre pas.
- (C-207, Thomas, 25 déc. 2026) « Nuit », dans les Réglages provisoires, donne tout le rendu de la vraie nuit à n'importe quelle heure, pour l'essayer. Depuis C-210, ce choix est tout en bas des vrais Réglages, dans les versions de test seulement.
- (C-207, Thomas, 25 déc. 2026) Frise agrandie : son cadre s'arrête à maintenant, avec le même trait que dans le jour, et elle montre au plus une heure et demie à venir. Une saisie ne finit jamais plus tard que maintenant.
- (C-207, Thomas, 25 déc. 2026) Sur toutes les frises (jour, frise agrandie, semaine, dernières 24 h), une tétée est une barre à sa vraie durée, au lieu d'un trait à son début. Un biberon, instantané, reste un trait.
- (C-207, Thomas, 25 déc. 2026) Les heures d'une saisie se corrigent dans son détail : la frise agrandie, ses poignées, Début et Fin y remplacent la frise du jour et « Modifier les heures » (H3.5, H3.6, H2.11, H9.9, H9.10). Un seul « Enregistrer », à côté de « Supprimer », apparaît après un changement et envoie tout. Durée et côtés suivent la poignée.
- (C-207, 25 déc. 2026) « Enregistrer » dans le détail d'une saisie revient au Journal sur téléphone, comme une feuille se ferme ; la saisie corrigée y est marquée deux secondes, sur la frise et dans la liste. À côté de la liste (tablette), le détail reste ouvert. Un envoi raté reste sur le détail, avec le message.
- (C-207) Semaine et mois : sur téléphone, toucher un jour l'ouvre ; en tablette et au-delà, il montre ses chiffres et « ouvrir le jour ». Les barres du mois partent de zéro.
- (C-207) Filtrée sur les couches ou les médicaments, la liste ne propose pas « Ajouter après coup » : ils n'ont pas de durée.
- (C-207) Tablette et ordinateur : pas de date au-dessus du titre, elle est déjà dans la ligne des flèches. « Cette semaine » n'a pas le plus long sommeil de nuit (un sommeil d'affilée, pas le total d'une nuit), que l'API ne donne que pour le mois.
- (C-207) Fiche d'un parent : le jour seulement, sans frises.
- (C-207) Aujourd'hui : « Résumé de la nuit » ouvre le Journal filtré sur le sommeil ; « Dernières fois » et « Dernières 24 h » ouvrent le Journal du jour.

## Minuteurs

- Ne bloquent jamais l'app. Carte en haut d'Aujourd'hui, mini-barre sur les autres onglets, écran verrouillé (Live Activity iOS, notification en cours Android).
- Deux minuteurs possibles en même temps (ex. sortie et sommeil), empilés.
- (C-212) Écran verrouillé : les boutons agissent sans ouvrir l'app. iPhone verrouillé, iOS demande Face ID ou le code à l'appui (vu sur l'iPhone de Thomas) : Apple l'impose, une app ne peut pas l'éviter. Sur iPhone, à partir d'iOS 17 ; avant, pas de carte. Texte et boutons dans la langue de l'app, écrits dans la police du système. Tailles de texte fixes, réduites au besoin : iOS coupe une carte à 160 points. Dynamic Island : le repère et le chrono ; dépliée, le prénom, le titre et les mêmes boutons.
- (C-212) **Seulement les minuteurs lancés par ce compte** : sans serveur de notifications, rien ne préviendrait l'autre téléphone de l'arrêt, et sa carte mentirait. De même, un minuteur arrêté sur un autre appareil reste affiché jusqu'à la prochaine ouverture de l'app ou au prochain appui.
- (C-212) Une carte fermée à la main ne revient pas pour ce minuteur (ou pour cette série de contractions). Sur iPhone, iOS arrête une carte au bout de 8 heures : elle est remplacée à la prochaine ouverture de l'app. Un téléphone redémarré pendant un minuteur perd sa carte, pas le minuteur.
- (C-212) La carte d'un minuteur est toujours sombre et opaque, lisible sur tout fond d'écran et douce la nuit (H2.5) ; celle des contractions suit le thème du téléphone (H8.7). En pause : « Reprendre », en plein, et « Arrêter ». La mini-barre dit aussi « Tétée en pause · gauche », le chrono en texte-3.
- (C-212) Contractions : la carte s'ouvre à la première contraction lancée par ce compte et reste jusqu'à la fin de la série. Sur iPhone, elle reste ensuite sans la moyenne, jusqu'à la prochaine ouverture de l'app : iOS ne permet pas de la fermer seule. Entre deux, le temps depuis la dernière est un chrono (« 2:15 ») et non « 2 min » : le système le fait avancer seul. En-tête comme les minuteurs : le prénom sans capitales, et sans l'heure.
- (C-212) Sans réseau, l'appui est réessayé quelques secondes, puis la carte dit « Connexion impossible. Réessayez. ». L'heure envoyée est celle de l'appui.
- (C-212) Après « Arrêter » depuis l'écran verrouillé, la feuille « Comment ça s'est passé ? » d'une tétée ne s'ouvre pas : la qualité se dit dans le Journal.

## Saisies

- Zéro clavier : pastilles, roues, + / −, valeurs pré-remplies. Seules exceptions : le nom d'un médicament « Autre… », la dose (22 déc. : l'app ne propose plus aucune dose, + / − ne suffit pas), le numéro et la note facultative d'une poche.
- Toute valeur pré-remplie dit d'où elle vient ; le pas est écrit sur les boutons (−10 / +10).
- Tétée : un appui, carte du minuteur directe, côté suggéré pré-choisi, qualité facultative à l'arrêt, dans une feuille qui reste ouverte jusqu'à « Enregistrer » ou la croix ; la tétée est déjà enregistrée (22 déc., remplace la fermeture seule après 6 s).
- **Choisir le côté d'une tétée (Thomas, 23 déc., remplace « côté suggéré pré-choisi »)** : un duo « Gauche / Droite », le côté suggéré mis en avant. Pendant la tétée, il remplace « Changer » (H1.3, H1.16) : le jour, le sélecteur segmenté, au-dessus du chrono pour ne pas se confondre avec « Arrêter » ; la nuit, deux gros boutons tout en bas, qui la lancent aussi. La nuit, un seul bouton plein à la fois : « Arrêter » est secondaire, et n'est jamais là où on vient de lancer (un double appui la couperait). De jour, on la lance depuis « Noter » (C-206).
- **Une feuille de saisie se remplit, puis « Enregistrer » la ferme (22 déc.)** : aucun choix n'enregistre ni ne ferme à lui seul. Les minuteurs (tétée, sommeil) démarrent toujours en un appui.
- **Tuiles de « Noter » (22 déc.)**, dans toutes les langues : un texte n'est jamais tronqué ; il passe à la ligne entre deux mots et la tuile grandit. Si un mot ne tient pas dans une demi-ligne, toutes les tuiles passent sur une colonne.
- Couche : trois grands boutons texte (Pipi, Selles, Les deux), sans icône répétée. Le choix reste affiché ; la consistance, facultative, n'apparaît que pour Selles et Les deux (22 déc., remplace l'enregistrement en un appui).
- Biberon pré-rempli avec le dernier volume. Sommeil : « Dort maintenant » ou « Endormie il y a… ».
- Pas de « pour qui ? » dans les feuilles : l'en-tête montre l'avatar et le prénom.
- Médicaments : intervalle et maximum sur la fiche ; prochaine dose recalculée selon l'heure de prise. « Repère indicatif, pas un avis médical. » Fiche modifiable (écran « Modifier un médicament », planche 25 bis), retrait sans rouge.
- **Éviter une double prise (22 déc.)** : trop tôt, pas de bouton « Donner », ligne atténuée avec « pas avant 12:30 ». Toucher la ligne ouvre un écran « Plus tôt que prévu sur la fiche », dont le bouton principal est « Ne rien noter » ; noter une dose déjà donnée reste possible, en petit, sans heure choisie d'avance. L'app ne bloque jamais une dose vraiment donnée. Sinon, toucher la ligne ouvre la dose (plus d'appui long).
- Rappel sur chaque écran où une dose se règle ou se note : « Repère indicatif, pas un avis médical. En cas de doute, demander à un médecin. » (attendu par Apple).
- L'unité vient de la fiche ; elle ne se change pas en notant une dose.
- (C-206) **« Donner »** : gardé comme sur H2.13. Un appui note la dose habituelle à l'heure de l'appui, puis « Annuler » reste 30 s. Avant de noter, l'app relit les doses : si un autre parent vient d'en donner une, elle ouvre l'avertissement au lieu de noter. Gardé après l'essai de Thomas (23 déc.) : c'est la seule exception à « Enregistrer ».
- (C-206) Double prise d'un médicament « à la demande » : une dose notée il y a moins d'une heure ouvre le même avertissement, titré « Une dose vient d'être notée ». Cette heure est une règle de l'app, pas du serveur : elle prévient, elle ne refuse rien. Quelle que soit la règle de la fiche, si plus rien n'attend la prochaine dose et que la dernière date de plus longtemps (on en note une à une heure passée), le titre est « Une dose est déjà notée ».
- (C-206) Fiche d'un médicament : aucune valeur proposée. Les roues de « Autre… » partent du plus prudent (24 h entre deux doses, 1 dose par jour).
- (C-206) « Noter » : choisir une autre personne dans la feuille ne change pas la personne affichée dessous, sauf si on lance un minuteur pour elle (sa carte est sur son Aujourd'hui). La tuile « Plus… » de H2.1 n'est pas faite : elle ne menait à rien.
- (C-206) Un minuteur déjà en cours : sa tuile dit « en cours » et y mène. Avec deux minuteurs, la feuille l'explique et propose « Voir les minuteurs », au lieu d'un refus.
- (C-206) Sortie et Temps sur le ventre : même feuille que Sommeil. La tuile Contraction n'ouvre pas de feuille : la contraction commence à l'appui, et l'app montre Aujourd'hui de cette personne, avec « Terminée » (C-211, essai de Thomas du 26 déc.).
- (P-20, essai de Thomas du 23 déc.) La roue : une valeur grandit et se détache peu à peu en arrivant au milieu, au lieu de changer d'un coup ; lancée, elle ralentit et se pose plus doucement. Pour toutes les roues.
- (C-206) Points de départ sans saisie d'avant : 100 ml pour un biberon, 37,0 °C pour une température. « Quand » : à l'instant, il y a 10 min, il y a 30 min, ou une roue sur 24 h par pas de 5 min.
- (C-206) La quantité se tape aussi au clavier en touchant le nombre (souligné de points), en plus de − / +. Un nombre trop grand ne se tape pas ; un nombre vide bloque « Enregistrer ».
- (C-206) Un nom suggéré tapé sous « Autre… » (« paracetamol ») ouvre la fiche existante, ou crée la fiche suggérée : jamais deux fiches pour un même médicament.
- (C-206) La feuille de fin de tétée s'ouvre à l'arrêt, sauf si une autre saisie est en cours : elle ne chasse jamais ce qu'on est en train de remplir.
- (C-206) Enfant à venir : « Noter » explique que les saisies commencent à la naissance, avec « Noter la naissance » et « Congeler une poche ».
- (C-206) Réseau coupé pendant « Enregistrer » : la feuille reste remplie et réessayer n'enregistre jamais deux fois. Feuille déjà fermée quand l'envoi échoue : « Pas enregistré ? » s'ouvre, avec « Noter de nouveau ». « Donner » resté sans réponse n'est repris tel quel que pendant 5 min ; après, c'est une nouvelle dose, avec l'avertissement si besoin.

## Congélateur (6 déc.)

- Repris de la 0.20 sans rien ajouter : poches numérotées (numéro à écrire sur la poche), date limite calculée à 4 mois et modifiable, note facultative, quantité de 1 à 500 ml ; la date limite est le dernier jour où la poche se donne (« à donner jusqu'au », « dernier jour ») ; liste triée par date limite, historique (décongelée, périmée, jetée) ; modifier, décongeler, jeter ; « Décongeler du lait » propose jusqu'à 3 options de poches entières en privilégiant celles qui périment ; annulation possible pendant une heure.
- **Le congélateur appartient au foyer** : vue « Congélateur » dans l'onglet Foyer, à côté de « Personnes ».
- **Toujours actif, sans interrupteur (22 déc.)** (remplace l'interrupteur du 14 déc.) : la vue Congélateur du Foyer et la tuile « Congeler une poche » du + (parents) sont toujours là. La carte « poches qui périment » et la carte Congélateur de l'aidant n'apparaissent que s'il y a des poches (celle de l'aidant reste aussi tant qu'il peut annuler sa décongélation ; elle est là aussi la nuit, H1.21). Rien à activer à l'inscription. La ligne « Tire-lait et congélateur » disparaît des fonctions de l'enfant.
- La tuile « Congeler une poche » est dans le +, quelle que soit la personne choisie.
- Carte de rappel « poches qui périment » dans Aujourd'hui, calculée à l'ouverture (pas d'e-mail).
- L'aidant y accède par une carte Congélateur dans son Aujourd'hui, **de jour comme de nuit** (Thomas, 22 déc.) : c'est sa seule entrée, et il peut décongeler tout le temps. La nuit, c'est la seule carte ajoutée au bloc de nuit (H1.21).
- **Droits de l'aidant (21 déc.)** : un aidant ne tire pas de lait, il n'a pas de stock à gérer. Il voit le congélateur, décongèle des poches et annule **sa propre** décongélation. Congeler, modifier, jeter, et annuler la décongélation d'un autre sont réservés aux parents.
- Jeter une poche : couleur normale avec confirmation.
- Pas de séances de tire-lait (absentes de la 0.20).
- (C-206) La date limite d'une poche se règle jusqu'à 12 mois après le jour de congélation.
- (C-206, essai de Thomas) Clavier : toucher hors d'un champ ou tirer le contenu vers le bas le ferme, partout dans l'app. Dans une feuille, ce premier geste ne ferme que le clavier, la saisie reste. Pas de bouton « OK » au-dessus du clavier des chiffres de l'iPhone, qui n'a pas de touche pour valider : toucher ailleurs suffit (Thomas, 23 déc.).
- (C-209) Un aidant voit l'historique, avec « Annuler » seulement sur ce qu'il a décongelé lui-même : le serveur le dit (`undoableUntil`). Congélateur vide : ni « Décongeler du lait » ni « Congeler une poche » pour lui.
- (C-209) Avec assez de largeur, l'historique passe à droite des poches. « Tout l'historique » se déplie sur place.
- (C-209) « Décongeler du lait » part du dernier biberon de la personne affichée, sinon de 120 ml, et le dit. À côté de la liste, les poches de l'option choisie y sont mises en évidence.
- (C-209) La feuille d'une poche ouvre un réglage à la fois. Changer la congélation déplace la date limite, sauf si elle a été choisie à la main. Tant que rien n'est changé, le bouton principal est « Décongeler cette poche » ; ensuite, « Enregistrer ». Une poche partie entre-temps : « Cette poche n'est plus au congélateur ».
- (C-209) Pour un enfant à venir, la carte d'Aujourd'hui et son profil demandent « Bébé est né ? », avec « Noter la date, le prénom et le sexe » dessous : « Enregistrer la naissance » se comprenait mal (Thomas, à l'essai, 26 déc.). La carte reste toujours visible.
- (C-209) Une ligne qui se déplie sur place a un chevron vers le bas, puis vers le haut ; vers la droite, il mène ailleurs. Sur une grande fenêtre, la poche ouverte à côté est marquée dans la liste.
- (C-209) Corriger une poche n'envoie que ce qui a changé : deux parents ne s'écrasent pas.

## Tendances

- Par défaut : sommeil total et nombre de sommeils, repas comptés (tétées et biberons empilés), couches.
- Périodes glissantes 7 j / 30 j / 3 mois. Catalogue à la carte, « Personnaliser » en bas de la liste ; nuit et siestes en option.
- Pas de norme ni de verdict, sauf les courbes OMS avec leur avertissement toujours visible ; référence demandée si sexe non précisé.
- Une mesure de croissance n'enregistre que les valeurs touchées : la taille et le tour de tête ne sont pas pré-remplis, pour ne pas créer de fausses mesures.
- (C-208) Graphiques d'office, dans l'ordre : sommeil, nuit et siestes, repas, couches, croissance. Les deux en option arrivent dès que leur fonction est activée, sans passer par « Personnaliser ».
- (C-208) Moyenne : les jours finis seulement, et l'écran le dit (légende du premier trait en pointillés, notes du détail). Pas de trait sur les barres empilées : on ne saurait pas de quoi il est la moyenne.
- (C-208, Thomas, 26 déc.) Toucher une barre ou glisser sur le graphique montre une bulle (le jour et ses chiffres), **directement dans la liste** ; au survol aussi, sur le web. Le reste de la carte ouvre le graphique en grand. La bulle se ferme en touchant ailleurs, en retouchant la même barre ou en faisant défiler : dans la 0.20, on ne pouvait plus la fermer. Dans la liste, elle se pose au-dessus des barres et n'en cache aucune.
- (C-208, Thomas, 26 déc.) Le graphique en grand prend la hauteur que l'écran laisse, avec une échelle à gauche ; ses trois chiffres restent visibles sans défiler. Au téléphone il s'arrête à 420 de haut ; sur tablette et ordinateur, à 480, et les explications tiennent dessous (planches H4.4, H10.2, H10.24).
- (C-208, Thomas, 26 déc.) Un graphique commence à la première saisie, pas avant, avec une semaine au moins.
- (C-208) La période se choisit une fois : la même pour la liste et les détails. En en changeant, les anciens graphiques restent jusqu'à l'arrivée des nouveaux.
- (C-208) Température : toujours les dernières 48 h, un losange par prise de médicament, sans seuil de fièvre (pas de verdict). « Courbe › » d'Aujourd'hui l'ouvre, même si ce graphique n'est pas affiché.
- (C-208) « Personnaliser » n'a pas le « OK » de H4.5 : chaque geste s'applique tout de suite. Le dernier graphique ne se retire pas. Le choix vaut pour tout le compte : un graphique qu'une personne n'a pas y reste pour les autres.
- (C-208) « + mesure » est aussi sur la carte Croissance quand il y a déjà des mesures (H4.12 ne l'y mettait qu'avant la première) : un appui de moins. Taille et tour de tête s'ajoutent d'un appui, chacun à part.
- (C-208) Mesure en unités impériales : deux réglages, livres et onces.
- (C-208) Une valeur notée par erreur se retire de sa mesure (« Retirer »), sauf la dernière : c'est alors la mesure qui se supprime. La carte Croissance garde le dernier poids et la dernière taille, même s'ils ne sont pas du même jour ; elle montre la courbe du poids sans l'ouvrir (Thomas, 26 déc., planche H4.12).
- (C-208) Fenêtres d'éveil : barres en contour, l'envers du sommeil. Sur les courbes de l'OMS, les unités (kg, cm) ne sont pas écrites sur l'axe : la carte et la liste les donnent déjà.
- (C-208) « N tétées sans répartition » dans le détail de « Côtés de tétée » : celles reprises de la 0.20 n'ont pas de temps par côté.
- (C-208) Un parent n'a que la température : pas de « Personnaliser ». En large, la croissance prend tout l'écran (H10.4), pas la colonne de droite.

## Foyer et partage

- Deux rôles : parent (tout) et aidant. Aidant : pas d'onglets, Aujourd'hui et le + (enfants), plus la carte Congélateur.
- **Le rôle d'un membre ne change pas (22 déc.)** : il est choisi à l'invitation. En cas d'erreur, annuler l'invitation ou retirer la personne, puis l'inviter à nouveau. Un aidant n'y perd que ses réglages d'affichage ; un parent repart aussi avec une fiche neuve (l'ancienne, avec ses contractions, médicaments et températures, reste dans l'export).
- **Un aidant ne quitte pas un foyer lui-même (22 déc.)** : il n'a pas l'onglet Foyer ; c'est un parent qui le retire. Ni écran, ni changement d'API.
- Invitation par QR code ou lien, 7 jours, usage unique, annulable.
- Fonctions à la carte, activées par enfant (et par parent pour ses propres fonctions). Exception : le congélateur, au foyer et toujours actif.
- Pas de nom de foyer ; jamais de photo d'enfant. La référence OMS reste dans la fiche de l'enfant, visible seulement si le sexe est « non précisé ».
- **On supprime un profil, pas un enfant (22 déc.)** : « Supprimer le profil de Léa », jamais « Supprimer cet enfant ». Pour un enfant à venir : « Retirer ce profil », sans rouge.
- Ajouter un enfant : uniquement dans Foyer. Sexe : fille, garçon ou non précisé.
- (C-209) Une invitation en attente tient sur sa ligne, avec « Annuler », à toutes les tailles : son QR code ne se remontre pas, une fiche n'apporterait rien (`Tailles-Foyer` 40.1).
- (C-209) « Inviter » s'ouvre dans le Foyer, à droite de la liste en grand ; chaque ouverture fait un nouveau QR code. « Ajouter un enfant » reprend l'écran des premiers pas, pas la feuille de H5.4.
- (C-209) Le sexe se change sur place dans le profil. Prénom et date ont leur feuille.
- (C-209) « Fonctions » d'une personne s'ouvre par-dessus sa fiche, et « Retour » y ramène, aussi en grand. Chaque interrupteur s'applique tout de suite. « Nuit et siestes séparées » ne se touche pas sans Sommeil.
- (C-209) Pas de « Nom du foyer » (H7.3 quinquies) : il s'écrit avec les prénoms des enfants.
- (C-209) « L'accès au foyer a pris fin » (H5.16) ne nomme pas l'enfant : l'appareil ne garde aucune donnée sur une personne. Pas affiché à qui part de lui-même.
- (C-209) Une personne qui a déjà noté quelque chose dans son foyer ne peut pas en rejoindre un autre : c'est voulu (Thomas, 26 déc.). L'invitation refusée le dit.

## Compte, onboarding, réglages

- Bienvenue : créer un compte, se connecter, rejoindre par invitation.
- Compte : prénom, e-mail, mot de passe (**12 caractères minimum**, règle du backend), consentement santé explicite non pré-coché. Vérification de l'e-mail obligatoire.
- Onboarding en trois étapes passables : enfant (pastille « À venir », pas de choix né / à venir), fonctions, inviter. Le même écran sert dans Foyer → Ajouter un enfant. Le jour J : la date de naissance seule, pas d'heure.
- **Mot de passe oublié (6 déc.)** : adresse → « Vérifiez vos e-mails » (même message que le compte existe ou non) → nouveau mot de passe, **un seul champ avec « afficher »** → connecté, autres appareils déconnectés ; lien valable 1 heure, usage unique.
- (C-204) Bienvenue, contraste : en bas du dégradé, le texte est en Indigo et « Se connecter » devient un bouton Indigo plein ; le milieu du dégradé (ardoise) descend plus bas. Tout est à 4,5 pour 1 au moins dès 375 de large (4,2 pour le début du lien d'invitation à 320).
- (C-204) L'enfant n'est créé qu'à la fin de « Ce qui sera suivi » : revenir en arrière ne laisse ni doublon ni enfant à moitié rempli. « Passer » sur cette étape crée l'enfant avec les réglages par défaut ; « Passer » sur « L'enfant » mène à « L'autre parent ».
- (C-205) Après l'inscription, « Retour » sur « Confirmer l'adresse » (H7.2 bis) mène à Bienvenue, pas au formulaire : le compte existe déjà (Thomas, 23 déc.). « Modifier l'adresse » ramène au formulaire.
- (C-205) Un compte bloqué voit où écrire : serelina@candelaresi.fr (H7.9, H7.13).
- (C-204) Date de naissance : aucune pastille choisie au départ, une date fausse passerait inaperçue.
- (C-204) L'invitation se scanne ou se colle : le champ « Lien d'invitation » est toujours là, pour qui a reçu un message. Il accepte aussi les liens des e-mails.
- (C-204) Changer de rôle refait l'invitation et annule la précédente, sauf si elle a déjà été partagée. « Passer » devient « Terminer » après un partage.
- (C-204) États ajoutés sur le modèle des planches : ouverture, serveur injoignable, lien de confirmation expiré, invitation expirée ou annulée, déjà membre du foyer, déjà dans un autre foyer, compte bloqué, trop d'essais.
- (P-20, Thomas, 27 déc.) Bienvenue : une seule phrase sous la marque, « Le carnet calme des premiers mois. ». « Gratuit, open source, sans pub » n'y est plus : c'était trop lourd.
- (P-20, Thomas, 29 déc.) Un écran ouvert par un lien d'e-mail a toujours « Retour » : vers l'écran d'avant ; si l'app vient de s'ouvrir, Bienvenue, ou l'app si l'on est connecté. Pendant l'envoi du nouveau mot de passe, il attend la réponse : le serveur l'a peut-être déjà changé. « Mot de passe modifié » (H7.14) garde son seul bouton : c'est la fin du parcours.
- (P-16) Le lien de confirmation (H7.2 bis) demande le mot de passe de l'inscription quand l'app ne l'a plus : fermée entre-temps, ou autre appareil. Sur le modèle de H7.2 bis et H7.9, pas de planche.
- (C-204) Mot de passe affiché : l'icône devient un œil barré, « Masquer le mot de passe » (absent des planches, accord de Thomas du 23 déc.).
- (C-204) La marque est à la même place à l'ouverture et sur Bienvenue : elle ne saute pas de l'une à l'autre.
- (C-204) Un message d'erreur arrive et repart en douceur, en poussant la suite.
- (C-204) Un aidant dans un foyer sans enfant voit seulement qu'un parent doit en ajouter un.
- (C-204) Copier un lien a l'icône « copier », puis une coche ; l'icône de partage reste au partage.
- (P-30, Thomas, 29 déc.) L'accord santé, le même pour un parent et un aidant : « J'accepte que Serelina enregistre les données de santé que je saisis, et celles que mon foyer saisit sur moi, pour les partager avec mon foyer. Je peux retirer cet accord dans les Réglages, ce qui supprime mon compte. » La feuille « Consentement santé » des Réglages dit la même chose. L'autre case dit aussi « J'ai au moins 16 ans ».
- (P-30, Thomas, 29 déc.) Aucun numéro d'urgence dans « À propos » ni dans les conditions : ils changent d'un pays à l'autre. « En cas d'urgence, appelez les secours. »
- (P-30, Thomas, 29 déc.) Une ligne en bas de la vue contractions : « En cas de doute, appeler la maternité. » Elle ne dépend jamais des chiffres. Rien de tel sur Croissance.
- (P-30, Thomas, 29 déc.) La carte « Croissance (OMS) » s'appelle « Croissance ». La source complète des courbes et celle des 4 mois du lait congelé sont dans « À propos », pas sur les écrans.
- (C-204) La touche de validation du clavier le ferme toujours, dans tous les champs. À l'inscription, elle n'envoie pas : elle laisse voir les cases à cocher (essai de Thomas du 23 déc.).
- (C-204) « Ouvrir la messagerie » propose les messageries installées (demande de Thomas du 23 déc.). Sur iPhone, qui n'a pas de sélecteur : une feuille avec Mail, Gmail, Outlook, Yahoo Mail, Proton Mail et Spark, celles qui sont là ; une seule s'ouvre directement. Sur iPad aussi, une feuille du bas : les écrans de compte n'ont pas de panneau à droite. Sur Android : le sélecteur du système.
- (C-204) Partager une invitation envoie une phrase, qui invite et à quoi, puis le lien. Rien de plus : ni description de l'app, ni durée, qui reste écrite sur l'écran (Thomas, 23 déc.). Il est dans la langue de l'app de la personne qui invite, ne tutoie ni ne vouvoie, et ne donne jamais le nom de l'enfant. Là où le partage n'existe pas, « Copier le lien » copie le lien seul.
- (C-204) Un bouton qui envoie garde sa couleur et montre un indicateur d'attente, sans se désactiver : il clignoterait.
- (C-215) Cible, avec P-27 (Mettre l'app web en ligne) : sur téléphone ou ordinateur, si l'app ne s'ouvre pas, le même lien se termine dans l'app web : nouveau mot de passe, confirmation, invitation (Thomas, 26 déc.). Pas de page provisoire en attendant.
- **Changer de mot de passe (14 déc.)** : deux champs, le mot de passe actuel et le nouveau avec « Afficher », comme le mot de passe oublié.
- Réglages par l'avatar : enfant affiché, plage de nuit, langue, unités (une seule préférence : métrique ou impérial), apparence (clair, sombre, auto par défaut), compte (mot de passe, « Me déconnecter de mes autres appareils », qui existe déjà dans le backend), données (hébergement UK, export CSV / JSON, consentement retirable), aide (e-mail pré-rempli), à propos (pas un dispositif médical, open source, source OMS).
- Suppression du compte dans l'app, immédiate et définitive, export mis en avant, confirmation par mot de passe ; le foyer reste s'il a un autre parent.
- **Supprimer son compte emporte sa fiche (21 déc.)** : quand un parent supprime son compte et que le foyer reste, sa fiche adulte part avec ses contractions, ses médicaments et ses températures, comme ses anciennes fiches (foyer quitté, ou avant d'y devenir aidant). Conséquence dans le code : ses saisies pour les autres personnes (enfants, autre parent) restent, sans auteur (« ancien membre ») ; si c'était le dernier parent, tout le foyer part et chaque aidant retrouve un foyer vide à lui (suite de la décision du 20 déc.).
- (C-210) Réglages : une ligne, un écran. « Langue » et « Apparence » sont séparées (H6.6 les réunissait) ; « Soutenir Serelina » n'y est plus. Sur une grande fenêtre, la liste reste à côté et aucun onglet n'est allumé (H10.9).
- (C-210) Langue, unités et apparence s'appliquent tout de suite, sans « Enregistrer ». Sans réseau, l'ancien choix revient et une note le dit.
- (C-210) Langue, unités et apparence suivent le compte : à la connexion, elles remplacent celles de l'appareil. À la déconnexion, la langue reste, l'apparence redevient « Auto ».
- (C-210) La plage de nuit se choisit de demi-heure en demi-heure et ne s'applique qu'avec « Enregistrer » : elle change l'écran de tout le foyer.
- (C-210) Fuseau : on ne propose que celui de l'appareil, et rien s'il est le même. Une liste de villes n'apporterait rien : on change de fuseau en voyageant ou en déménageant.
- (C-210) « Mot de passe oublié ? » envoie l'e-mail d'un appui, à l'adresse du compte, écrite dessous ; puis une minute d'attente. Aussi sur « Supprimer mon compte », sinon on ne pourrait plus le supprimer.
- (C-210) L'export choisit d'abord un format (« Pour un tableur » ou « Copie complète »), puis ouvre la feuille de partage. « Exporter d'abord » l'ouvre avant de supprimer un profil, de quitter le foyer ou de supprimer son compte ; parents seulement.
- (C-210) Retirer le consentement santé, c'est supprimer son compte : sa feuille le dit et mène à cet écran.
- (C-210) Supprimer son compte attend de savoir s'il y a un autre parent : le texte n'est pas le même quand tout le foyer part.
- (C-210) Les réponses de l'aide et les licences se déplient sur place.
- (C-210, Thomas, 25 déc.) « À propos » finit par la version de l'app et celle du serveur ; sans réseau, celle de l'app seule.
- (C-210) L'avertissement médical anglais dit « the emergency services », pas « 15 » : le numéro dépend du pays.
- (C-210) Un aidant n'a ni la personne affichée, ni la plage de nuit, le fuseau ou l'export. Planche H6.16.
- (C-210, Thomas, 26 déc.) Licence du code : **AGPL version 3**, fichier `LICENSE` à la racine, pour les deux versions. Chacun peut lire et réutiliser le code ; qui publie sa version, ou la fait tourner en ligne, partage aussi son code. « Open source », dans « À propos », est donc exact. Titulaire : le compte GitHub madnecat.
- (C-210) L'adresse e-mail s'écrit sous « E-mail », pas à droite (H6.14) : une longue adresse n'y tiendrait pas. « Données et confidentialité » garde le titre court « Données » dans son écran.
- (P-20) « Mentions légales » (H6.10) ouvre la partie du même nom des conditions, sur le site.
- (P-20) Les pages légales s'ouvrent dans la langue de l'app, pas dans celle du téléphone.
- (P-20) Un compte créé sur un appareil réglé aux États-Unis, au Liberia ou en Birmanie commence en unités impériales ; partout ailleurs, Royaume-Uni compris, en métrique. Sur le web, toujours en métrique : le navigateur ne dit pas le pays. Limites acceptées : un Android réglé en « English (United States) » passe pour américain ; un compte confirmé par « Mot de passe oublié » reste en métrique.
- (C-210) Changer de langue garde l'écran ouvert et ce qui est en cours.
- (C-210, Thomas, 26 déc.) Pendant la plage de nuit, l'écran « Apparence » n'ajoute aucun message : la note « La nuit est à part » suffit.
- (C-210) Le rendu de nuit à toute heure reste dans les versions de test, tout en bas des Réglages.

## Contractions

- Fonction de la personne enceinte, avant la naissance ; n'importe quel parent peut noter pour elle.
- Un très grand bouton (pilule de 120), intensité facultative à l'arrêt ; carte « Dernière heure » ; graphique de série ; nouvelle série après 1 h sans contraction.
- Totalement neutre : aucun repère, aucune consigne, aucun bouton d'appel.
- (C-211) **Intensité sur l'écran, sans feuille** (Thomas, 26 déc.) : trois choix juste au-dessus du grand bouton, un appui enregistre, un second appui l'enlève. Ils restent 10 min après la fin, ou jusqu'à la contraction suivante. Rien ne se ferme tout seul. Elle se corrige aussi dans le détail, au Journal.
- (C-211) Le grand bouton reste au même endroit du début à la fin, en bas d'Aujourd'hui (en large, à gauche des cartes, avec l'intensité et le graphique de la série dessous), dès que la personne suit ses contractions, même avant la première. « Annuler (appui par erreur) » efface la contraction en cours. Un second appui dans la demi-seconde ne compte pas.
- (C-211) Vue Contractions : les onglets 1 h / 2 h / « Depuis 02:15 » n'existent que pour une série en cours ; une série passée montre son graphique et son résumé. La liste des contractions est sous chaque vue. Graphique à partir de deux écarts ; une intensité non dite y est un petit cercle vide. Les moyennes sont arrondies (30 s pour un écart, 5 s pour une durée). « Toutes les 5 min environ… » disparaît quand la dernière contraction est plus loin que deux écarts : la phrase ne serait plus vraie. Pas de nombre « par 10 min » (Thomas, 26 déc.).
- (C-211, essai de Thomas du 26 déc.) Dans une série, chaque ligne ouvre le détail de la contraction, le même que depuis « Jour » ; le retour ramène à la série. Le détail règle le **début** (à la minute, toute la contraction se déplace) et la **durée** (à 5 s près), au lieu du début et de la fin à 5 min près : une contraction dure environ 1 min. Une contraction qu'on a oublié d'arrêter se raccourcit ainsi.
- (C-211) Journal d'un parent : « Contractions / Jour » au lieu de « Jour / Semaine / Mois ». Il s'ouvre sur les séries pour qui suit ses contractions ; après la naissance, l'historique y reste.

## Tablettes, pliants, web

- Trois classes : compacte (< 600), moyenne (600–840), large (> 840). Changement de classe en direct sans perdre l'état.
- Compact : barre en bas ; moyen : rail avec libellés ; large : barre latérale avec « + Noter », minuteur, personne affichée en bas.
- Le + ouvre un panneau à droite : par-dessus en moyen, à côté sans assombrir en large ; pas d'épinglage.
- (C-203) Panneau à côté seulement s'il reste au moins 360 à l'écran, donc à partir de 1024 ; entre 840 et 1024, il passe par-dessus. Liste et détail côte à côte dès que l'écran a 500 de large, panneau et barre déduits.
- (C-203) Chaque onglet garde ses écrans ouverts ; toucher l'onglet déjà affiché ramène à son premier écran. (C-205) On passe d'un onglet à l'autre en fondu, d'où qu'on vienne (essai de Thomas du 23 déc.). Android : le retour depuis un autre onglet mène d'abord à Aujourd'hui.
- (C-203) Le rappel d'un minuteur ne s'affiche pas sur Aujourd'hui, qui a déjà sa carte. En moyen, il est en haut du contenu (H9.9), pas en bas.
- (C-205) « Changer de personne » n'écrit pas « médicaments » à côté d'un parent (H1.12) : la fonction est ouverte à tous, le mot n'apprendrait rien. Sans anneau autour de l'avatar choisi, comme en H5.7 : la coche suffit.
- (C-205) Au survol et à l'appui, le fond du retour fait 32 de haut, pour ne pas toucher le titre (essai de Thomas du 23 déc.) ; le doigt garde 48.
- (C-205) Dans un menu, le voile d'une ligne reste à 8 du bord et ses coins suivent ceux du menu. La personne affichée se reconnaît à la coche et au gras, sans fond gris (H10.8 en avait un) : au survol d'une autre ligne, on aurait cru deux choix (essai de Thomas du 23 déc.).
- (C-205) Un sélecteur segmenté qui prend toute la largeur la partage à parts égales : « Automatique / Fixe » et « Parent / Aidant » compris.
- (C-205) En large, « Changer de personne » est un menu au-dessus du bloc en bas de la barre latérale (H10.8), pas un panneau.
- (C-205) En large, le rappel d'un minuteur dans la barre latérale a un bouton « Arrêter » (absent des planches ; à juger par Thomas dans l'app).
- (C-203) Un aidant garde l'avatar en haut à droite à toutes les tailles, même en large (absent de H10.10) : c'est son seul accès aux Réglages.
- (C-203) Le retour en haut d'un écran (« ‹ Foyer ») est en 17 normal avec un chevron de 24, au lieu de 15 et 20 sur les planches : la taille habituelle sur iPhone (essai de Thomas du 22 déc.).
- (C-203) Une feuille tirée vers le bas se ferme si on la lâche au-delà de la moitié de sa hauteur, ou d'un geste rapide même court ; sinon elle remonte (demande de Thomas du 22 déc.).
- (C-203) iPad : glisser depuis le bord gauche ne ferme pas le panneau posé à côté, pour ne pas perdre la saisie ; la croix le ferme. Le « + Noter » d'un aidant n'est que sur Aujourd'hui, pas sur ses Réglages.
- Pliant à moitié ouvert : seulement pendant un minuteur (chrono en haut, boutons en bas).
- Web : une adresse par écran, survol, raccourcis ; sans connexion → connexion directe, « Télécharger l'app » et badges officiels des stores.
- Administration dans l'app web, derrière le compte de Thomas : chiffres seulement, trois pages (Foyers avec la vue d'ensemble en tête, Comptes, Annonce et serveur) ; bloquer un compte par un interrupteur, supprimer ; annonce sans type, un texte par langue, affichée en bannière fermable en haut d'Aujourd'hui. Pas de capitales dans l'app : seul le logotype en a.

## Design system (résumé, détail dans `design-system.md`)

- D1 couleurs des données « piste 1 » ; D3 sombre en Crème + transparences ; D4 fond Indigo, cartes Nuit en creux ; D5 rouge d'alerte restreint ; D6 barre d'onglets B.
- T1 Medium pour le 11 pt ; T2 titre 34 ; T3 chrono 56 ; T4 chrono toujours avec deux-points, heure du jour selon la langue.
- E1 marges 16 ; E2 rayon des cartes 20. I1 Lucide ; I2 jeu d'icônes Serelina.
- K1 erreurs bloquantes en rouge ; K2 retour d'appui : le standard de chaque plateforme. Fourni par Compose sur Android et le web ; sur iPhone, écrit dans C-202 (Design system en Compose).
- Le + reste un + (pas le logo) : standard de l'industrie, règle d'Apple sur le logo.

## Technique déjà arrêtée côté clients

- Clients en Kotlin : Compose Multiplatform (Android, iOS, web), le web en bêta accepté.
- Projets séparés dans le même dépôt : backend, web, Android, iOS, avec des bibliothèques communes.

## Technique arrêtée côté backend

- Backend en Kotlin / Ktor, en conteneur dans Kubernetes (k3s), déploiement sans coupure (2026-12-07, ADR `docs/v1/adr-001-backend.md`).
- Toute la logique métier reste sur le serveur ; le seul code partagé avec les clients est le contrat d'API (formats et codes d'erreur), vérifié par un test d'architecture.
- La v1.0 démarre sur `serelina.candelaresi.fr` à côté de la 0.20 (`baby.candelaresi.fr`) jusqu'à la bascule.
- Architecture (2026-12-08, `docs/v1/architecture.md`) : toute la v1.0 dans `serelina/` ; web sur `serelina.candelaresi.fr`, API sur `api-serelina.candelaresi.fr` ; images construites par GitHub Actions et publiées dans GHCR ; la 0.20 reste en Docker Compose, sans y toucher, jusqu'à ce que toutes les familles aient migré ; aucun détail d'exploitation de la vraie instance dans le dépôt public.
