# Ouvert et à faire — Serelina v1.0

État au 29 décembre 2026.

## Design

**B-011 « Adapter le design aux décisions prises » : planches à jour le 22 déc.** Les écrans qui manquaient ont été dessinés par groupe, validés par Thomas, puis intégrés dans les planches HF : foyer et personnes, congélateur et médicaments, Aujourd'hui et croissance. Les corrections simples sont faites aussi. La maquette des e-mails est la planche `HF-Emails` (H11, B-118).

Les planches HF font foi. Les planches basse fidélité (`Foyer`, `Tailles-Foyer`, `Tendances`, `Today`, `Tailles-Web`…) gardent d'anciens choix. On ne « supprime » pas un enfant, on écrit « Supprimer le profil de Léa ».

### À trancher


- (C-202) en sombre, l'icône rouge d'une ligne destructive (`#B3261E`, voulue par la charte) est à 2,5 à 2,8 pour 1 sur le fond, sous les 3 pour 1 conseillés pour une icône. Le texte à côté, en Crème, se lit bien.

- (C-203) pliant à moitié ouvert pendant un minuteur (chrono en haut, boutons en bas) : pas géré, et aucun pliant pour l'essayer. À faire avant la sortie sur Android, ou à abandonner.

### Consignes pour les cartes d'écran

Rien à redessiner avant de coder : chaque carte lit sa liste au démarrage, et « À trancher » juste au-dessus. Un report vers une carte d'écran s'écrit ici, dans sa liste.

#### P-20 (Peaufinage des écrans)

Faite le 29 déc. Restent deux manques mis de côté, à reprendre si le besoin se confirme.

- (C-207) un biberon, une couche, une température ou une prise de plus de 24 h ne peuvent pas s'ajouter : la roue de « Quand » s'arrête à 24 h, et « Ajouter après coup » ne dessine que des durées. À ouvrir si le besoin se confirme.
- (C-211) une contraction oubliée ne peut pas s'ajouter après coup : la frise va par pas de 5 min, plus long qu'une contraction. À ouvrir si le besoin se confirme.

#### P-26 (App Android : version à installer et premier essai)

- (C-212) Le minuteur sur l'écran verrouillé n'a jamais tourné sur un téléphone Android : la question d'Android au premier minuteur, le chrono, les trois boutons app fermée, l'effacement d'une carte.

#### Publication sur les stores

Les images, la note au relecteur d'Apple et son compte de démonstration (`docs/v1/stores.md`), la fiche de l'App Store (`docs/v1/fiche-app-store.md`) sont faits (C-214, P-32). Il reste :

- (P-14) Adresses à donner aux stores : `/confidentialite` et `/conditions`. Pour le lien de suppression du compte exigé par Google : la partie « Supprimer votre compte, ou quitter un foyer » de `/confidentialite`.
- (C-215) `assetlinks.json` (`serelina/deploy/k3s/base/site`) : y mettre l'empreinte SHA-256 de la clé de signature de Google Play, pas celle d'envoi. Sans elle, un lien n'ouvre pas l'app Android directement.
- (C-210) Licence AGPL : faire confirmer par P-30 (Relecture juridique des textes publics) la réutilisation des tables de croissance de l'OMS ([usage non commercial, source citée](https://www.who.int/about/policies/publishing/copyright)). Les [conditions de l'OMS sur ses données](https://www.who.int/about/policies/publishing/data-policy/terms-and-conditions) demandent une citation complète (titre, année, date de consultation, pays) et limitent l'usage de son nom, alors qu'« À propos » n'affiche que « source : OMS » : dire si les libellés de l'app (« courbes OMS », « Croissance (OMS) ») suffisent et sont permis. Vérifier aussi les conditions du scanner de QR code de Google sur Android, qui n'est pas libre.
- (C-204) badges App Store et Google Play, et liens légaux, au pied de la connexion en grand écran (H10.16) : pas affichés.

#### C-217 (Écrans d'administration)

- écran « Serveur » (H10.18, `Tailles-Web` 42.4), au-delà de « cron sur la machine » déjà listé dans `audit-design.md` : « Taille des sauvegardes 2,4 Go · 30 jours » ne correspond pas à ce qui est gardé (7 sauvegardes de nuit quotidiennes, 4 hebdomadaires, 12 mensuelles, et les 10 dernières d'avant migration, `docs/v1/operations.md`) : retirer « 30 jours » ou dire ce qui est gardé ; la taille est celle de toutes les sauvegardes gardées dans Google Drive (B-116). L'exemple « cette nuit 03:00 » : la sauvegarde part à 4 h 15, heure de Paris. Aucun état dessiné pour une sauvegarde échouée (`backup_runs.status = failed`, sans taille) ni pour « aucune sauvegarde encore ».
- (B-114) H10.18 « Serveur », en plus de la ligne sur les sauvegardes plus haut : après un échec, montrer aussi la date et la taille de la dernière réussie. Une sauvegarde « OK » vieille de plus d'un jour doit se voir. « Espace disque libre » est relevé pendant la sauvegarde : le dire.
- (B-114) H10.19 : états manquants : compte bloqué, pas confirmé (sans foyer), administrateur (ni bloquer ni supprimer), aucun compte à cette adresse, journal vide. « Dernière connexion » devient « Dernier usage », vide sans session ouverte. Dessiner la confirmation : mot de passe de l'admin, et motif (abus, demande RGPD, autre) pour bloquer et supprimer ; erreurs « mot de passe faux » et « trop d'essais ». « Réversible : vérifié à chaque connexion » devient « Réversible. Ferme ses sessions et annule ses invitations en attente. » Journal : « demande RGPD », sans « par e-mail ». Avant de supprimer, dire si le foyer part aussi (`lastParent`).
- (B-114) H10.18 « Annonce » : retirer les pastilles Info, Maintenance, Nouvelle version ; un champ Message par langue (l'un vide : l'autre s'affiche) ; « Du » vide = tout de suite, « Au » vide = jusqu'au retrait. Montrer l'annonce programmée, en cours ou terminée, avec « Retirer ». Publier remplace la précédente et la remontre à ceux qui l'avaient fermée : le dire. L'aperçu, fait par l'app, montre le message entier (500 caractères, plusieurs lignes). Changer l'exemple « les saisies attendent la fin » : pas de hors-ligne en v1.0.

#### P-27 (Mettre l'app web en ligne)

- (P-14) Garder `/confidentialite` et `/conditions` (`serelina/deploy/k3s/base/site`), en français et en anglais.
- (C-204) Aperçu d'un lien d'invitation dans une messagerie (demande de Thomas du 23 déc.) : titre, courte description et image de la marque, par les balises Open Graph du HTML servi. Le même pour toutes les invitations : le jeton est derrière le `#`, le serveur ne le voit pas, donc ni nom ni enfant.
- (C-215) Sur téléphone, un bouton « Ouvrir dans l'app » par `serelina://open/…` (iPhone) ; dans Safari, un lien https vers le même site resterait dans le navigateur.
- (C-204) « Lien copié » s'affiche même si le navigateur a refusé la copie : ne le dire qu'après la réussite.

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

- (C-201) le SVG du mot-symbole rogne le S de quelques dixièmes : agrandir son cadre.
- Badges officiels App Store et Google Play : à prendre chez Apple et Google (non redessinés), une fois l'app publiée (`docs/v1/stores.md`)

## Actions de Thomas

- Identifiant d'app
- Réserver « Serelina » sur l'App Store et Google Play
- Recherche de marque (TMview)
