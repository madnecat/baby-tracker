# Ouvert et à faire — Serelina v1.0

État au 27 décembre 2026.

## Design

**B-011 « Adapter le design aux décisions prises » : planches à jour le 22 déc.** Les écrans qui manquaient ont été dessinés par groupe, validés par Thomas, puis intégrés dans les planches HF : foyer et personnes, congélateur et médicaments, Aujourd'hui et croissance. Les corrections simples sont faites aussi. La maquette des e-mails est la planche `HF-Emails` (H11, B-118).

Les planches HF font foi. Les planches basse fidélité (`Foyer`, `Tailles-Foyer`, `Tendances`, `Today`, `Tailles-Web`…) gardent d'anciens choix. On ne « supprime » pas un enfant, on écrit « Supprimer le profil de Léa ».

### À trancher


- (C-202) en sombre, l'icône rouge d'une ligne destructive (`#B3261E`, voulue par la charte) est à 2,5 à 2,8 pour 1 sur le fond, sous les 3 pour 1 conseillés pour une icône. Le texte à côté, en Crème, se lit bien.

- (C-203) pliant à moitié ouvert pendant un minuteur (chrono en haut, boutons en bas) : pas géré, et aucun pliant pour l'essayer. À faire avant la sortie sur Android, ou à abandonner.

- (C-204) phrase de marque en anglais, à valider par Thomas : « Log everything one-handed, understand it all at a glance. »

### Consignes pour les cartes d'écran

Rien à redessiner avant de coder : chaque carte lit sa liste au démarrage, et « À trancher » juste au-dessus. Un report vers une carte d'écran s'écrit ici, dans sa liste.

#### P-20 (Peaufinage des écrans)

Les détails relevés pendant les essais, à reprendre avant la sortie.

- (C-206, essai de Thomas sur iPhone, 23 déc.) la roue de la température : son animation est un peu sèche, à adoucir.
- (C-207) un biberon, une couche, une température ou une prise de plus de 24 h ne peuvent pas s'ajouter : la roue de « Quand » s'arrête à 24 h, et « Ajouter après coup » ne dessine que des durées. À ouvrir si le besoin se confirme.
- (C-211) une contraction oubliée ne peut pas s'ajouter après coup : la frise va par pas de 5 min, plus long qu'une contraction. À ouvrir si le besoin se confirme.
- (C-210) à l'inscription depuis les États-Unis, le Liberia ou la Birmanie, choisir d'office les unités impériales. Pour l'instant, tout le monde commence en métrique.
- (P-14) La case de l'accord santé, à l'inscription, ne parle que des enfants. L'app garde aussi des données de santé des parents (médicaments, contractions, allaitement) : écrire « de mon foyer » à la place de « de mes enfants », dans les deux langues.
- (P-14) « Mentions légales » dans « À propos » (H6.10) : ouvrir `https://serelina.candelaresi.fr/conditions#mentions`.
- (P-14) Ouvrir les pages légales dans la langue de l'app : ajouter `?lang=fr` ou `?lang=en` à leur adresse (`LegalLinks.kt`). Sans lui, c'est la langue du téléphone.

#### P-26 (App Android : version à installer et premier essai)

- (C-212) Le minuteur sur l'écran verrouillé n'a jamais tourné sur un téléphone Android : la question d'Android au premier minuteur, le chrono, les trois boutons app fermée, l'effacement d'une carte.

#### C-214 (Stores)

- (P-14) Adresses à donner aux stores : `/confidentialite` et `/conditions`. Pour le lien de suppression du compte exigé par Google : la partie « Supprimer votre compte, ou quitter un foyer » de `/confidentialite`.
- (C-215) `assetlinks.json` (`serelina/deploy/k3s/base/site`) : y mettre l'empreinte SHA-256 de la clé de signature de Google Play, pas celle d'envoi. Sans elle, un lien n'ouvre pas l'app Android directement.
- (C-210) Licence AGPL : vérifier avant la publication les conditions de réutilisation des tables de croissance de l'OMS, et celles du scanner de QR code de Google sur Android, qui n'est pas libre.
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
- PNG aux tailles exigées par les stores : à générer depuis `assets/svg/` au moment du développement
- Badges officiels App Store et Google Play : à prendre chez Apple et Google (non redessinés)

## Actions de Thomas

- Identifiant d'app
- Réserver « Serelina » sur l'App Store et Google Play
- Recherche de marque (TMview)
