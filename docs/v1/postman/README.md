# Scénarios Postman de bout en bout (local)

Des scénarios enchaînés qui testent l'API v1 comme le ferait l'app, contre le serveur lancé par `docker compose up` dans `serelina/`. Ils lisent les e-mails dans Mailpit, comme un parent qui clique le lien.

- `serelina-e2e.postman_collection.json` : la collection (format Postman v2.1).
- `serelina-local.postman_environment.json` : l'environnement « Serelina — local » (`baseUrl` = http://localhost:8090, `mailpitUrl` = http://localhost:8025, `timezone` = Europe/Paris, `adminEmail` et `adminPassword` = le compte administrateur de démo).

## Lancer

1. Démarrer le serveur local : `cd serelina && docker compose up --build`.
2. Une fois par base, créer le compte administrateur de démo du scénario 17 (l'API ne sait pas le faire) : `docker compose exec -T db psql -U postgres -d serelina < local/admin-demo.sql`, depuis `serelina/`.
3. Dans Postman : **Import**, puis glisser les deux fichiers de ce dossier. Déjà importés : réimporter aussi l'environnement, il a deux variables de plus (`adminEmail`, `adminPassword`).
4. En haut à droite, choisir l'environnement **Serelina — local**.
5. Clic droit sur la collection **Serelina v1 — scénarios de bout en bout** → **Run collection** (le Collection Runner), puis **Run**. On peut aussi lancer un seul dossier, ou une requête à la main dans l'ordre.

Chaque dossier est un scénario **indépendant** : sa première requête (« Préparer ») tire une adresse e-mail neuve (`…@example.test`). On peut donc relancer autant de fois qu'on veut, sans vider la base.

**La CI les lance tous** (`serelina-ci.yml`, job « Image du backend et scénarios Postman ») à chaque PR qui touche `serelina/` ou un des deux fichiers `.json`. Un scénario en échec met la PR en rouge : inutile de rejouer toute la collection à la main.

Pour les lancer sans ouvrir Postman, exactement comme la CI, depuis `serelina/` (étapes 1 et 2 faites) :

```sh
docker compose run --rm scenarios
```

Pour un seul scénario, avec Node.js :

```sh
cd docs/v1/postman
npx newman run serelina-e2e.postman_collection.json -e serelina-local.postman_environment.json --folder "4. Mot de passe oublié"
```

## Les scénarios

| Dossier | Ce qu'il vérifie |
|---|---|
| 1. Inscription → confirmation → /me → déconnexion | inscription (`202`), lien lu dans Mailpit, confirmation avec le fuseau (foyer créé, rôle parent), `/me`, déconnexion, session fermée, lien à usage unique, reconnexion |
| 2. Connexion → me déconnecter de mes autres appareils | compte en anglais, trois sessions, « me déconnecter de mes autres appareils » ferme les deux autres |
| 3. Changement de mot de passe | mot de passe actuel faux, nouveau trop court, changement : la session qui change reste, l'autre est fermée, ancien mot de passe refusé |
| 4. Mot de passe oublié | demande (deux fois : un seul e-mail), vérification du lien, lien inconnu, nouveau mot de passe : toutes les anciennes sessions fermées, lien à usage unique |
| 5. Cas d'erreur | `X-Requested-With` manquant, langue `de`, e-mail invalide, mot de passe trop court, consentement non coché, renvoi du lien dans la minute, connexion avant confirmation, mauvais mot de passe, `/me` sans session, lien inventé, **limite de tentatives** (10 mauvais mots de passe, puis `TOO_MANY_ATTEMPTS`) |
| 7. Foyer : inviter un aidant, rôles, retirer un membre (B-105) | deux comptes ; écran Foyer (`GET /households/{h}`) ; invitation d'un aidant (lien `…/invitation#token=…`), visible en attente ; « Invitation reçue » sans compte (`inspect`) ; acceptation (son foyer vide disparaît : `404`) ; un aidant n'a pas l'écran Foyer (`403`) ; lien à usage unique (`410`) ; retirer le dernier parent est refusé (`LAST_PARENT`) ; corriger un rôle : retirer l'aidant (il retrouve un foyer vide à lui), puis le réinviter comme parent |
| 8. Invitation à la création du compte, annulation (B-105) | annuler une invitation (puis `410` à la lecture, `404` à la 2e annulation), lien inventé ; inscription avec `invitationToken` : la confirmation de l'adresse fait rejoindre le foyer comme aidant |
| 9. Enfants, jour J et fonctions à la carte (B-106) | un parent et un aidant ; enfant né (essentiels activés d'office), enfant à venir sans prénom (date prévue calculée au moment du lancement), deux dates refusées ; « Grossesse et contractions » sur la fiche du parent, fonction d'enfant refusée sur une fiche adulte ; croissance activée, profil modifié (référence OMS) ; jour J (puis `ALREADY_BORN`), contractions masquées ; l'aidant voit les enfants et leurs fonctions mais n'en ajoute pas (`403`) ; suppression d'un enfant |
| 10. Saisies et minuteurs (B-107) | un parent et un aidant ; tétée démarrée côté gauche, renvoi du même identifiant (`200`, rien ne change), même identifiant pour un autre type (`EVENT_ID_CONFLICT`), 2e tétée (`TIMER_LIMIT_REACHED`), pause (deux fois : une seule), reprise, changement de côté, arrêt (temps de chaque côté calculé par le serveur), puis `TIMER_NOT_RUNNING` ; qualité après la tétée ; biberon de l'aidant (« qui a saisi ») ; refus (`details` invalides, fonction non activée, heure dans le futur) ; sommeil démarré dans le passé, arrêté par l'aidant, début corrigé ; l'aidant ne supprime que ses saisies ; « Annuler » recrée la saisie ; fiche du parent (`404` pour l'aidant). Le temps réel (WebSocket) n'est pas dans Postman : tests Kotlin (`LiveTest`) et `operations.md` |
| 11. Médicaments (B-108) | un parent et un aidant ; noms suggérés (le nom seulement, ni dose ni délai) ; paracétamol de Léa par nom suggéré, vitamine D « Autre… » une fois par jour ; refus (nom suggéré inconnu, intervalle et « une fois par jour » ensemble, aidant qui ajoute une fiche) ; dose donnée il y a 40 min → prochaine dose 6 h après l'heure réelle ; l'aidant voit les fiches et donne une dose ; modifier la fiche ; fiche du parent (`404` pour l'aidant) ; retirer (`204`, puis `404`), rajouter (`200`, même fiche, ses prises comptent), les prises restent ; en double : `MEDICATION_ALREADY_EXISTS` |
| 12. Croissance (B-109) | un parent et un aidant ; « Croissance » activée pour Léa ; courbes OMS filles sans mesure (centiles 3 à 97, médiane du poids à la naissance 3 232 g) ; mesure de naissance, pesée à 1 mois avec une note ; refus (avant la naissance, sans valeur) ; correction (formulaire complet : la note est vidée) ; l'aidant n'a pas cet écran (`403`), fiche adulte (`404`) ; suppression (`204`, puis `404`) ; Sam, sexe non précisé : pas de courbes avant le choix de la référence (H4.7), puis courbes garçons ; « Croissance » non activée (`FEATURE_DISABLED`) |
| 13. Congélateur du foyer (B-110) | un parent et un aidant ; congélateur là dès la création du foyer, vide ; l'aidant ne congèle pas (`403`) ; trois poches congelées par le parent (numéro, jour et date limite à 4 mois proposés, note), refus (numéro d'une poche encore congelée, quantité, date limite passée) ; vue Congélateur (résumé, prochain numéro, dernière quantité) ; modifier ; « Décongeler du lait » pour 90 ml (suggestion et autre option) ; décongeler tout ou rien (`FREEZER_BAG_NOT_FROZEN`), l'aidant annule sa propre décongélation (puis `FREEZER_UNDO_UNAVAILABLE` sur une poche jamais décongelée), l'aidant ne jette pas (`403`), le parent jette (deux fois : `FREEZER_BAG_NOT_FROZEN`), historique ; dans la vue de l'aidant, « Annuler » seulement sur ce qu'il a décongelé |
| 14. Contractions (B-111) | un parent et un aidant ; « Grossesse et contractions » activée sur la fiche du parent ; vue vide ; une fausse alerte il y a 4 h, trois contractions (une légère) et une en cours, notées par les saisies ; vue contractions : dernière heure (4, écart moyen 16 min, durée moyenne 1 min), deux séries (la plus récente en cours), série ouverte en détail ; « Terminée », intensité forte après coup, « Annuler » un appui par erreur (la série est recalculée) ; l'écart de la série sur Aujourd'hui ; ouvrir l'ancienne série par `?series=` ; série inconnue (`404`) ou mal formée (`400`) ; l'aidant n'a pas cet écran (`403`) |
| 15. Aujourd'hui, Tendances, Journal, préférences (B-112) | un parent et un aidant, Léa ; un sommeil, une tétée des deux côtés et une couche ; Aujourd'hui du parent (cartes triées, chaque carte annoncée a son champ, 24 h, dernier côté et côté proposé au +, prochain sommeil estimé) et de l'aidant (pas de numéro de poche, fiche adulte `404`) ; Tendances 7 jours, un graphique en grand sur 30 jours, période inconnue (`400`), fonction coupée (`404`), aidant (`403`) ; Journal du jour, filtré, semaine du lundi au dimanche, mois, vue inconnue (`400`) ; préférences par défaut, ordre fixe et graphiques choisis (les Tendances suivent), fièvre non masquable (`400`), préférences de l'aidant à lui, fiche adulte refusée à l'aidant (`400`) |
| 16. Réglages, export, suppression du compte (B-113) | un parent et un aidant, Léa ; prénom, unités et apparence changés (la fiche du parent suit), « Auto », langue inconnue (`400`) ; plage de nuit et fuseau du foyer, nuit vide (`400`), aidant (`403`) ; export JSON (sans l'adresse de l'autre membre) et CSV (ZIP), format inconnu (`400`), aidant (`403`) ; suppression du compte : mauvais mot de passe (`400`), puis `204`, session fermée, connexion refusée, l'aidant retrouve un foyer vide à lui |
| 17. Administration et annonce (B-114) | un parent et le compte administrateur de démo ; `403` pour un parent ; vue d'ensemble, foyers sans prénom ni adresse ; recherche par adresse exacte ; mauvais mot de passe administrateur, motif inconnu ; blocage (session fermée, `ACCOUNT_BLOCKED` à la connexion), déblocage ; compte administrateur protégé (`409`) ; suppression (le foyer aussi), journal ; annonce publiée, lue sans connexion, retirée ; serveur |
| 6. « Vous avez déjà un compte » | réinscription sur une adresse confirmée : refusée dans la minute (un e-mail par minute et par adresse), puis `202` et l'e-mail « vous avez déjà un compte », sans lien ; le mot de passe de l'inconnu ne marche pas |

Le scénario 6 attend que la limite d'un e-mail par minute soit passée (une requête « Attendre la fin de la minute » se rejoue toute seule) : c'est le plus lent. Les scénarios 7 et 8 (B-105), 9 (B-106) puis 10 (B-107), 11 (B-108), 12 (B-109), 13 (B-110), 14 (B-111), 15 (B-112), 16 (B-113) et 17 (B-114) sont après lui dans la collection ; chacun utilise deux comptes (`tokenA` pour le parent, `tokenB` pour la personne invitée ; dans le 17, `tokenAdmin` pour l'administrateur).

## Comment c'est fait (l'équivalent .NET : des tests d'intégration HTTP, mais dans Postman)

- **Variables enchaînées** : les scripts de l'onglet *Tests* de chaque requête vérifient le code HTTP et le `code` d'erreur, puis rangent ce qui sert à la suite (jetons de session `tokenA`, `tokenB`, `tokenC`, jeton du lien) dans les variables de la collection.
- **Mode app** : chaque requête envoie `X-Client: android`, donc la connexion renvoie le jeton dans le corps, et les requêtes connectées l'envoient en `Authorization: Bearer` (onglet *Authorization*). Le mode web (cookie `__Host-session`, marqué `Secure`) ne marche pas sur `http://localhost` dans Postman : il est couvert par les tests Kotlin.
- **Toutes les écritures** envoient `X-Requested-With: serelina`, sauf la requête qui vérifie justement le refus.
- **Adresse IP fictive** : chaque requête envoie `CF-Connecting-IP` avec une adresse inventée par scénario. Le serveur croit cet en-tête quand la requête vient du réseau Docker (comme derrière Cloudflare en prod) : les limites par adresse IP (20 e-mails par heure, 10 mauvais mots de passe) ne s'accumulent donc pas d'une exécution à l'autre. Le test de la limite utilise sa propre adresse, pour ne bloquer que lui.
- **Mailpit** : `GET /api/v1/search?query=to:"<adresse>"` trouve l'e-mail par son titre (rejoué tant qu'il n'est pas arrivé, car les e-mails partent en arrière-plan), puis `GET /api/v1/message/<id>` lit le texte et garde le jeton qui suit `#token=`.

## Convention : chaque carte d'API met à jour ces scénarios

Toute carte qui ajoute ou change une route (B-105 invitations, B-107 saisies et minuteurs, etc.) ajoute ou adapte ici son scénario de bout en bout, dans la même PR. En local, lancer seulement le ou les dossiers concernés ; la CI de la PR joue toute la collection. Un nouveau scénario = un nouveau dossier qui commence par « Préparer », pour rester indépendant des autres.
