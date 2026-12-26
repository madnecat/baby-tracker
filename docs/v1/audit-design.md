# Audit du design — écarts entre les planches et les décisions

Carte **B-010 · Audit des écrans et du design**. Ce document liste les écarts entre :

- les planches **basse fidélité** de `design/canvas/` (`Today`, `Journal`, `Tendances`, `Foyer`, `Enfants`, `Onboarding`, `Reglages`, `Compte-MotDePasse`, `Contractions`, `Nav-B-*`, `Tailles-*`) ;
- les planches **haute fidélité** (`HF-*`, écrans numérotés H1.1 à H10.23) ;
- `design/decisions.md` et `design/design-system.md` ;
- les décisions plus récentes de `docs/v1/` (API, base de données, migration, plan).

Il ne corrige rien. Les corrections se font dans **B-011 · Adapter le design**, une fois cette liste validée par Thomas.

## Quelle version fait foi

Quand deux sources se contredisent, la plus récente gagne :

1. les décisions de Thomas écrites dans `docs/v1/` (9 au 14 décembre) ;
2. `design/decisions.md` et `design/design-system.md` (6 décembre) ;
3. la haute fidélité (`HF-*`) ;
4. la basse fidélité.

Une exception : quand la haute fidélité contredit une décision, c'est la décision qui gagne, même si la planche est plus récente.

Les noms d'écrans (H2.2, H5.4…) sont ceux écrits sous chaque maquette haute fidélité.

---

## 1. Écarts déjà tranchés par Thomas

Déjà listés dans `docs/v1/api.md` (section « À revoir dans le design ») ou dans les décisions du 9 décembre. Rien à décider : B-011 applique.

| Écran | Ce que montre la planche | Ce qui fait foi |
|---|---|---|
| H7.10 « Le jour J » | « Date et heure » de naissance | La date seule, pas d'heure |
| H5.3 Profil d'un enfant | Ligne « Photo · aucune » | À supprimer : jamais de photo d'enfant |
| H1.2, H1.9, H1.10, H3.4, H9.12, H9.13, `Tailles-Web` | « Vaccin 4 mois », « doses et rendez-vous », cercles « rendez-vous ou première fois » | Peuvent rester dessinés, marqués « après la v1.0 » (P-01 rendez-vous, P-03 premières fois) |
| H6.3 Fonctions | « Diversification à partir de 4–6 mois » | Idem, marquée « après la v1.0 » (P-02 diversification). Aussi dans `Nav-B-Saisie` (tuile du +) et `Foyer` (profil) en basse fidélité |
| H10.17 Admin · foyers | « 128 fichiers SQLite », taille de base et version par foyer, « Foyer #0042 », « Compte #0187 » | Les chiffres de `GET /admin/overview` et `/admin/households` (une base PostgreSQL pour tous les foyers, pas de numéro court) |
| H10.18 Admin · annonce | Pastilles Info / Maintenance / Nouvelle version ; « cron sur la machine » | Pas de type d'annonce ; un texte **par langue** ; la sauvegarde est un CronJob Kubernetes |
| H6.8 Données (et `Reglages` 4) | « une base par foyer » | Une base pour tous les foyers, chaque foyer isolé |
| H7.3 quinquies Foyer sans enfant | « Nom du foyer » modifiable, « Le foyer de Léa » | Pas de nom de foyer |
| H6.5 Unités | Trois choix séparés (volume, poids et taille, température) | Une seule préférence : métrique ou impérial |
| H10.15, H10.17 à H10.19, `Tailles-Web` | Adresses en `baby.candelaresi.fr` | La v1.0 vit sur `serelina.candelaresi.fr` jusqu'à la bascule |

## 2. Nouveaux écarts, écran par écran

Pour chacun : ce qui fait foi. Aucun ne demande de décision de Thomas, sauf ceux renvoyés à la section 4.

### Aujourd'hui

- **Mode aidant dessiné deux fois, différemment** : H1.11 (sans frise, titre « Mode aidant · Nounou ») et H5.8 (avec la frise des 24 h et l'étiquette « Nounou · aidant »). **Fait foi : H5.8**, plus récente et fidèle à la basse fidélité (`Foyer` 3, « mini-frise »). B-011 aligne H1.11.
- **Suggestion « nuit et siestes » à deux endroits** : carte dans Aujourd'hui (H1.6) et dans Tendances (H4.3). **Fait foi** : une seule suggestion, visible aux deux endroits ; « Plus tard » ou « Activer » l'efface partout (« une seule fois », `decisions.md`).
- **Mode nuit** : la haute fidélité (H1.5) ajoute un gros bouton « Tétée · droite » absent de la basse fidélité. **Fait foi : H1.5** (repris en `Tailles-Today` 36.3).

### Le + et la saisie

- **Tuile « Contraction » hors grossesse** : elle apparaît pour Maman alors que Léa a 3 mois (H2.2), et pour Thomas dans « Le + sans enfant » (H7.3 sexies). **Fait foi : `decisions.md`** : les contractions sont une fonction de la personne enceinte, avant la naissance. B-011 retire la tuile de ces deux écrans.
- **Tire-lait** : présent dans le + de Maman en basse fidélité (`Nav-B-Plus`). **Fait foi : `decisions.md`** (pas de séances de tire-lait). Déjà absent de la haute fidélité.
- **Fermeture automatique après la contraction** : H8.3 affiche « se ferme seule dans 7 s », sa légende et la basse fidélité disent 10 s. **Fait foi : 10 s.** (Remplacé par C-211 : l’intensité se choisit sur l’écran, sans feuille.)

### Foyer

- **« Ajouter un enfant » depuis Foyer (H5.4)** : pastilles « Déjà né / À venir » et une autre mise en page. **Fait foi : H7.4 et H7.4 bis**, l'écran de l'onboarding (« le même écran sert dans Foyer → Ajouter un enfant », et décision O1 : pas de choix né / à venir). B-011 remplace H5.4.
- **Référence OMS** : H4.7 dit « modifiable ensuite dans la fiche de l'enfant », mais la fiche (H5.3) n'a pas ce champ. **Fait foi : `api.md`** (référence OMS gardée dans la fiche). B-011 l'ajoute à H5.3, visible seulement si le sexe est « non précisé ».

### Réglages

- **Fonctions d'un enfant** : la ligne « Tire-lait et congélateur » (H6.3, H7.5) mélange une fonction absente de la v1.0 et le congélateur, qui appartient au foyer. Voir la question 2.

### Contractions

- **Bouton de 120** : H8 le décrit « rayon 28 », le design system le range parmi les boutons en pilule. **Fait foi : `design-system.md`** (pilule), sauf avis contraire de Thomas en relisant B-011.

### Tablettes et web, administration

- **Capitales** : « ADMINISTRATION », les en-têtes du tableau des foyers (H10.17) et « SERELINA · MAMAN » sur l'écran verrouillé (H8.7). **Fait foi : `design-system.md`** (pas de capitales dans l'app ; seul le logotype en a).
- **Menu de l'admin** : cinq entrées (Vue d'ensemble, Foyers, Comptes, Annonce, Serveur) pour trois pages dessinées. **Fait foi : `api.md`** et **C-217 · Administration web minimale** : B-011 réduit le menu à trois pages (Foyers avec la vue d'ensemble en tête, Comptes, Annonce et serveur).
- **Bloquer un compte** : bouton en basse fidélité, interrupteur en haute fidélité (H10.19). **Fait foi : H10.19.**

## 3. États et écrans qui manquent

Ni la basse ni la haute fidélité ne les dessinent, alors que l'API ou les décisions les prévoient. B-011 les ajoute, au plus simple.

| Manque | Pourquoi il faut un écran | Proposition |
|---|---|---|
| Feuilles **Sortie** et **Tummy time** | Tuiles du + (H2.1) sans feuille dessinée | Même modèle que Sommeil : « Commence maintenant » ou « Il y a… », puis minuteur |
| Saisie d'une **mesure de croissance** | « + mesure » dans H4.6, sans feuille | Poids, taille, tour de tête au + / −, date, sans clavier |
| **Fonctions d'un parent** | Réglages s'ouvre « sur le parent s'il est choisi » (H6.1), mais seule la version enfant existe | Même écran que H6.3, avec « Médicaments et température » et « Grossesse et contractions » |
| **Jeter une poche** : la confirmation | H5.10 dit « avec confirmation », non dessinée | Même confirmation que « Retirer un médicament » (H2.17), sans rouge |
| **Invitation refusée** : compte déjà dans un foyer non vide | Erreur `ALREADY_IN_HOUSEHOLD` (un foyer par compte en v1.0) | Un message sur l'écran « Invitation reçue » (H7.8) |
| **Compte bloqué** | Erreur `ACCOUNT_BLOCKED` à la connexion | Un message sur l'écran de connexion (H7.9) |
| **Bannière d'annonce dans l'app** | Seul l'aperçu de l'admin la montre (H10.18) | La bannière en haut d'Aujourd'hui, fermable |
| **Modifier son prénom ou son e-mail** | La ligne du compte (H6.1) a un chevron, sans écran derrière | À trancher avec la question 1 |

## 4. Questions pour Thomas

Posées une par une dans le fil le 2026-12-14 ; les trois sont tranchées.

1. **Changer de mot de passe (H6.7)** : trois champs (actuel, nouveau, confirmer), alors que « mot de passe oublié » n'en a qu'un avec « Afficher ». *Recommandé* : deux champs, l'actuel et le nouveau avec « Afficher », comme le mot de passe oublié. **Décidé par Thomas le 2026-12-14 : deux champs, l'actuel et le nouveau avec « Afficher ».**
2. **Où activer le congélateur** : la ligne « Tire-lait et congélateur » est dans les fonctions de chaque enfant, alors que le congélateur appartient au foyer. *Recommandé* : retirer la ligne des fonctions de l'enfant et mettre un seul interrupteur « Congélateur » pour tout le foyer, dans Foyer → Congélateur. Il commande la vue Congélateur, la tuile du + et la carte « poches qui périment ». Conséquence : `pumping_freezer` est remplacé par `households.freezer_enabled` (reporté dans `base-de-donnees.md` et `migration-0.20.md`). **Décidé par Thomas le 2026-12-14 : un seul interrupteur pour le foyer.** **Remplacé le 2026-12-22 : toujours actif, sans interrupteur (B-119).**
3. **« Soutenir Serelina » (H6.2)** : ligne visible mais inactive, « bientôt ». Apple refuse souvent les fonctions annoncées et pas prêtes. *Recommandé* : retirer la ligne de la v1.0 ; elle reviendra avec le modèle de don. **Décidé par Thomas le 2026-12-14 : retirée de la v1.0.**

## 5. Ce qui ne demande aucun écran

- **Comptes repris de la 0.20** (décision du 14 décembre) : créés complets, sans écran de consentement ni de confirmation. Le parent se connecte avec son e-mail et son mot de passe de la 0.20 (`migration-0.20.md`). Rien à dessiner.
- **Android et iOS en priorité, le web ensuite** (décision du 14 décembre) : ne change pas les planches. Les écrans web et d'administration (H10.15 à H10.19) restent valables, pour plus tard.
