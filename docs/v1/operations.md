# Exploitation de la v1.0 sur le VPS (B-116)

- **Carte** : B-116 (déploiement de la v1 à côté de la 0.20)
- **S'appuie sur** : `architecture.md` (coexistence sur le VPS, dépôt public), `adr-001-backend.md` (k3s), `base-de-donnees.md` (comptes PostgreSQL, sauvegarde avant migration), `logs.md` (logs de PostgreSQL, alerte de sauvegarde), `emails.md` (SMTP de prod)
- **Les fichiers** : `serelina/deploy/k3s/` (manifestes et scripts), `serelina/deploy/backup/` (image de la sauvegarde)

## En bref

- La v1.0 tourne dans **k3s** sur le VPS, **à côté de la 0.20** qui reste en Docker Compose. Les deux ne partagent rien : ni conteneur, ni réseau, ni tunnel, ni données, ni sauvegardes.
- **Rien ne se lance tout seul**, sauf la sauvegarde de la nuit et le renouvellement mensuel des journaux. Thomas lance chaque étape en SSH, avec les scripts de `serelina/deploy/k3s/scripts/`. Ceux qui déploient, restaurent ou migrent vérifient que la 0.20 répond **avant et après**, et s'arrête à la première erreur.
- **Ce qui tourne** : PostgreSQL (une copie, son disque sur le VPS), l'API (deux copies), le site des liens d'app (C-215), le connecteur du tunnel Cloudflare `serelina`, et chaque nuit une sauvegarde.
- **Mise à jour** : `scripts/deploy.sh`, sans rien d'autre, trouve la dernière version du serveur, fait une sauvegarde, joue les migrations, puis remplace les copies de l'API une par une, sans coupure.
- **Secrets** : créés une fois sur le VPS par `scripts/create-secrets.sh`, jamais dans le dépôt.

```mermaid
flowchart LR
  U[Familles] --> CF[Cloudflare]
  CF -->|tunnel 0.20| C1[cloudflared 0.20]
  CF -->|tunnel serelina| C2[serelina-tunnel]
  subgraph DC [Docker Compose - 0.20 jamais touchée]
    C1 --> A1[app 0.20]
  end
  subgraph K3S [k3s - namespace serelina]
    C2 -->|port 8080| API1[serelina-api, 2 copies]
    C2 -->|port 8080| SITE[serelina-site]
    API1 --> DB[(serelina-db PostgreSQL)]
    MIG[Job serelina-migrate] --> DB
    BK[CronJob serelina-backup] --> DB
  end
  BK -->|chiffré par restic| R2[Cloudflare R2, Union européenne]
  G[GHCR, images de la CI] -.->|téléchargées par k3s| API1
```

Les deux blocs tournent sur le même VPS. Les noms publics `api-serelina.candelaresi.fr` et `serelina.candelaresi.fr` arrivent par le tunnel `serelina` ; la sauvegarde tourne chaque nuit.

## k3s, expliqué à partir de .NET et de Docker Compose

k3s est un Kubernetes complet, mais livré en un seul programme, fait pour une seule machine. On lui décrit **ce qu'on veut** (« deux copies de l'API, une base, une sauvegarde chaque nuit ») dans des fichiers YAML, et il fait en sorte que ce soit vrai : il démarre, redémarre et remplace les conteneurs tout seul. C'est la différence avec Docker Compose, qui lance ce qu'on lui dit puis ne surveille presque plus rien.

| Mot de k3s | Ce que c'est | L'équivalent qu'on connaît |
|---|---|---|
| **Pod** | un conteneur qui tourne (parfois plusieurs, collés) | un conteneur de `docker compose ps` |
| **Deployment** | « garde N copies de cette image en vie, et remplace-les une par une quand l'image change » | un service de docker compose avec `replicas`, plus le déploiement sans coupure |
| **StatefulSet** | comme un Deployment, mais chaque copie garde son nom et son disque | le service `db` de docker compose et son volume |
| **PersistentVolumeClaim** | « il me faut 10 Go de disque qui survivent aux redémarrages » | un volume Docker nommé |
| **Service** | un nom stable dans le réseau interne (`serelina-db`, `serelina-api`), qui envoie vers les copies prêtes | le nom d'un service sur le réseau de docker compose |
| **Job** | un conteneur qu'on lance une fois, jusqu'à ce qu'il finisse | `docker compose run --rm migrate`, ou `dotnet ef database update` lancé par le déploiement |
| **CronJob** | un Job lancé à heure fixe | une tâche planifiée Windows, une ligne de crontab |
| **Secret** | des valeurs sensibles (mots de passe, jetons), montées comme fichiers ou variables | `secrets/options.json` de la 0.20, ou les *user secrets* de .NET |
| **ConfigMap** | des fichiers de configuration non sensibles | un `appsettings.json` monté dans le conteneur |
| **Namespace** | un dossier de ressources ; tout Serelina est dans `serelina` | un projet docker compose (`name:`) |
| **NetworkPolicy** | un pare-feu entre conteneurs : qui peut parler à qui | les `networks` de docker compose, en plus strict |
| **Sondes** (`readinessProbe`, `livenessProbe`) | k3s appelle `/health/ready` et `/health/live` : une copie pas prête ne reçoit pas de trafic, une copie bloquée est redémarrée | le `healthcheck` de docker compose, mais k3s agit dessus |
| **kubectl** | la ligne de commande pour tout voir et tout changer | `docker compose` / `docker` |
| **Kustomize** (`kubectl kustomize`) | assemble plusieurs fichiers YAML en un seul ensemble | `docker compose config` |

Trois commandes suffisent pour regarder : `kubectl -n serelina get pods` (ce qui tourne), `kubectl -n serelina logs <pod>` (ses logs), `kubectl -n serelina describe pod <pod>` (pourquoi il ne démarre pas). Et `scripts/status.sh` résume tout.

**Pourquoi des images dans GHCR** : k3s ne construit pas d'images, il les télécharge. La CI construit et teste l'image de l'API et celle de la sauvegarde à chaque merge dans `main` qui touche `serelina/`, et les publie avec le commit comme étiquette : `ghcr.io/madnecat/serelina-backend:<commit>` et `ghcr.io/madnecat/serelina-backup:<commit>`. Ce qui tourne en prod est exactement ce qui a été testé.

## Ce qu'il y a dans le dépôt

```
serelina/deploy/
├── backup/                     image de la sauvegarde (PostgreSQL 18 + restic + curl)
│   ├── Dockerfile
│   ├── lib.sh                  commun aux quatre scripts : logs JSON, réglages de restic
│   ├── backup.sh               pg_dump → restic → Cloudflare R2 ; ligne dans backup_runs ; e-mail si échec
│   ├── restore.sh              restic → pg_restore, en une seule transaction
│   └── snapshots.sh            la liste des sauvegardes (restic snapshots)
└── k3s/
    ├── base/                   ce qui tourne en permanence (kubectl kustomize base)
    │   ├── namespace.yaml      le namespace serelina, conteneurs sans droits obligatoires
    │   ├── postgres.yaml       la base (StatefulSet), son disque, son nom serelina-db
    │   ├── postgres/           scripts joués à la création de la base (comptes, mots de passe), et pg_hba.conf : qui peut s'y connecter
    │   ├── api.yaml            l'API (Deployment, 2 copies, sondes, limites) et son nom serelina-api
    │   ├── site.yaml           le site des liens (nginx, 1 copie), ses fichiers dans site/ (C-215)
    │   ├── tunnel.yaml         le connecteur du tunnel Cloudflare « serelina »
    │   ├── backup.yaml         la sauvegarde de la nuit (CronJob)
    │   └── network-policies.yaml  qui peut parler à qui
    ├── jobs/                   ce qui se lance une fois : migration, restauration, liste des sauvegardes, import de la 0.20
    └── scripts/                ce que Thomas lance en SSH (voir plus bas)
```

Rien de propre à notre instance dans ces fichiers (règle du dépôt public, `architecture.md`) : ni secret, ni adresse du VPS. Seule exception, `base/site/` : il nomme notre app et son domaine, publics par nature ; pour sa propre instance, on remplace ces fichiers. Le nom de domaine est réglé dans Cloudflare, les secrets sont créés sur le VPS.

## Mise en place, une seule fois

Toutes les commandes se lancent **sur le VPS, en SSH**, depuis **un clone du dépôt réservé à la v1.0**, à côté de celui de la 0.20. Pourquoi un clone à part : la 0.20 construit son image à partir de son propre clone (`deploy/compose/`, `build: ../..`). Si on faisait `git pull` dans ce clone-là pour la v1.0, la prochaine reconstruction de la 0.20 prendrait sans le vouloir le code de `main`. Ce clone de la 0.20, on n'y touche donc plus.

```sh
git clone https://github.com/madnecat/baby-tracker.git ~/serelina
cd ~/serelina/serelina/deploy/k3s
```

Pour que chaque vérification de la 0.20 passe aussi par Internet (son tunnel compris), ajouter une ligne à `~/.bashrc`, puis rouvrir la session SSH :

```sh
export CHECK_020_URL=https://baby.candelaresi.fr/   # une page publique de la 0.20
```

`scripts/check-020.sh` vérifie alors trois choses : le conteneur de l'app 0.20 est « healthy », son connecteur `cloudflared` tourne, et l'adresse publique répond. Il utilise `sudo docker` si l'utilisateur n'est pas dans le groupe `docker`.

### 1. Vérifier que la machine est prête

```sh
scripts/preflight.sh
```

Il ne change rien. Il vérifie que la 0.20 est en bonne santé, que les réseaux de Docker ne chevauchent pas ceux de k3s (`10.42.0.0/16` pour les pods, `10.43.0.0/16` pour les Services), que les ports de k3s sont libres, et affiche le pare-feu, la mémoire et le disque. Le pare-feu ne doit laisser entrer que SSH.

### 2. Installer k3s

```sh
scripts/check-020.sh avant
sudo ufw allow from 10.42.0.0/16 to any comment 'k3s pods'
sudo ufw allow from 10.43.0.0/16 to any comment 'k3s services'
curl -sfL https://get.k3s.io | INSTALL_K3S_VERSION=v1.37.3+k3s1 sh -s - \
  --disable traefik --disable servicelb --secrets-encryption
scripts/check-020.sh après
```

- **Les deux `ufw allow`** : seulement les adresses internes de k3s (pods, Services), jamais Internet. Les conteneurs de k3s parlent à l'API de k3s, qui tourne sur la machine : sans ces règles, ufw bloque ces échanges et les conteneurs système ne démarrent pas.
- **`INSTALL_K3S_VERSION`** : une version figée (la dernière stable au 15 décembre 2026), suivie par la checklist de `veille.md`.
- **`--disable traefik --disable servicelb`** : pas de serveur web d'entrée ni de ports 80 / 443 ouverts sur la machine. Tout arrive par le tunnel Cloudflare, qui parle directement au Service de l'API. (`architecture.md` prévoyait Traefik ; il ne sert à rien tant que le tunnel fait le tri des adresses.)
- **`--secrets-encryption`** : les Secrets sont chiffrés sur le disque du VPS.
- Le VPS doit utiliser les cgroups v2 (le cas d'Ubuntu récent : `stat -fc %T /sys/fs/cgroup` affiche `cgroup2fs`) ; k3s 1.37 refuse de démarrer sinon.

Puis donner à son utilisateur le droit de parler à k3s (le fichier ne doit être lisible que par lui) :

```sh
mkdir -p ~/.kube
sudo cp /etc/rancher/k3s/k3s.yaml ~/.kube/config && sudo chown "$USER" ~/.kube/config && chmod 600 ~/.kube/config
echo 'export KUBECONFIG=~/.kube/config' >> ~/.bashrc && source ~/.bashrc   # sinon le kubectl de k3s lit /etc/rancher/k3s/k3s.yaml (root seulement)
kubectl get nodes        # une ligne, STATUS Ready
```

**Ubuntu 26.04 : corriger le profil AppArmor des conteneurs.** Sur Ubuntu, AppArmor empêche deux processus d'un même conteneur de s'envoyer des signaux. Le profil chargé par le containerd de k3s ne reconnaît pas l'étiquette que leur donne Ubuntu (`cri-containerd.apparmor.d//&unconfined`). PostgreSQL ne démarre alors jamais : la création de la base reste bloquée, puis `pg_ctl: could not send stop signal … Permission denied`. Le symptôme se voit avec `sudo dmesg | grep 'apparmor="DENIED".*signal'`. C'est un bogue connu ([containerd#14485](https://github.com/containerd/containerd/issues/14485), [k3s#15079](https://github.com/k3s-io/k3s/issues/15079)). On installe le profil corrigé du dépôt. Il remplace celui de containerd dans le noyau, y compris pour les conteneurs qui tournent déjà, sans redémarrer k3s :

```sh
sudo apparmor_parser -Q -K ../host/apparmor-cri-containerd && echo "syntaxe ok"
sudo cp ../host/apparmor-cri-containerd /etc/apparmor.d/cri-containerd-serelina
sudo apparmor_parser -r /etc/apparmor.d/cri-containerd-serelina
```

Le fichier est dans `/etc/apparmor.d/`, donc Ubuntu le charge à chaque démarrage, avant k3s ; containerd voit alors un profil déjà chargé à ce nom et le garde. À retirer quand une version de k3s embarquera un containerd corrigé (checklist de `veille.md`).

**Vérifier depuis le Mac** que rien de k3s n'est joignable depuis Internet (les deux commandes doivent échouer) :

```sh
nc -vz -w 5 <adresse du VPS> 6443
nc -vz -w 5 <adresse du VPS> 10250
```

### 3. Le tunnel Cloudflare « serelina »

Dans le tableau de bord Cloudflare (Zero Trust → Networks → Tunnels) :

1. Créer un tunnel **`serelina`** (type Cloudflared). Ne pas toucher au tunnel de la 0.20. Pour « OS et architecture », prendre Debian, 64 bits : on n'installe rien avec ces commandes, seul le jeton sert.
2. Copier le **jeton** du connecteur (la longue valeur après `--token`). Il sert à l'étape 5.
3. Le bouton « Next » reste bloqué tant qu'aucun connecteur n'est branché (le nôtre ne démarre qu'à l'étape 6) : quitter l'assistant, ouvrir le tunnel, onglet **Published application routes** → ajouter **`api-serelina.candelaresi.fr`** → service **`http://serelina-api.serelina:8080`** (le formulaire exige le préfixe `http://`). Le tunnel reste « Inactive » jusqu'au premier déploiement, c'est normal.

4. Au même endroit, une seconde route pour le site des liens (C-215) : **`serelina.candelaresi.fr`** → service **`http://serelina-site.serelina:8080`**. À ajouter une fois `scripts/deploy.sh` passé avec une version qui a le site (0.31.0 ou plus). Rien ne doit se mettre devant ce nom : ni Cloudflare Access, ni redirection, ni page de vérification (« Bot Fight Mode »), sinon Apple ne peut pas lire son fichier.

Vérifier depuis n'importe quel ordinateur, dans un clone du dépôt (avec `jq` installé) : `.github/scripts/site-test.sh https://serelina.candelaresi.fr`. Puis ce que voit Apple, qui peut mettre jusqu'à un jour à prendre un changement : `curl https://app-site-association.cdn-apple.com/a/v1/serelina.candelaresi.fr`.

**Avant de donner l'app iPhone à une famille**, essayer les liens avec la version de TestFlight : la version de test ne les reçoit pas. Demander « Mot de passe oublié », vérifier que le lien de l'e-mail commence bien par `https://serelina.candelaresi.fr/` (le fournisseur d'e-mails ne doit pas le réécrire), puis le toucher depuis Mail, app fermée puis ouverte.

### 4. Les images de GHCR

k3s télécharge les images sans identifiant : elles doivent être **publiques** (le code l'est déjà). Sur GitHub : Profil → Packages → `serelina-backend`, puis `serelina-backup` → Package settings → Change visibility → Public. Vérifier depuis le VPS :

```sh
docker pull ghcr.io/madnecat/serelina-backend:main && docker pull ghcr.io/madnecat/serelina-backup:main
```

### 5. Les secrets

```sh
scripts/create-secrets.sh
```

Il tire au hasard les mots de passe de la base et la clé des tentatives de connexion, puis demande : le jeton du tunnel, le serveur SMTP (le même fournisseur que la 0.20 convient), l'adresse d'expédition, l'adresse qui reçoit l'alerte « la sauvegarde a échoué », et l'accès à Cloudflare R2 pour les sauvegardes : l'identifiant du compte, le bucket (créé avec la juridiction « Union européenne », qui ne se change plus ensuite) et une clé « Object Read & Write » limitée à ce bucket.

À la fin, il affiche **le mot de passe des sauvegardes** : le ranger tout de suite dans le gestionnaire de mots de passe. Sans lui, les sauvegardes sont illisibles.

Il crée cinq Secrets dans k3s, et n'écrit rien sur le disque :

| Secret | Contenu | Utilisé par |
|---|---|---|
| `serelina-db` | mots de passe de `postgres`, `serelina_app`, `serelina_owner`, `serelina_backup` | la base (à sa création), la sauvegarde, la restauration |
| `serelina-options` | `options.json` (API) et `options-migrate.json` (migration) | l'API, le Job de migration |
| `serelina-tunnel` | le jeton du tunnel | le connecteur du tunnel |
| `serelina-backup` | le mot de passe restic | la sauvegarde, la restauration |
| `serelina-backup-env` | dépôt restic, clé de Cloudflare R2, SMTP de l'alerte | la sauvegarde, la restauration |

Dans les options, `trustedProxies` vaut `["10.42."]` (le réseau des pods de k3s) : l'API croit l'en-tête `CF-Connecting-IP` du tunnel, et compte les tentatives de connexion par vraie adresse. Seul le tunnel peut joindre l'API (`network-policies.yaml`), donc personne d'autre ne peut se faire passer pour lui.

**Le représentant dans l'Union européenne** : la politique de confidentialité donne son nom (article 27 du RGPD), qui n'est pas dans le dépôt. Le poser une fois sur le VPS, avant le déploiement de la 0.38.0 :

```sh
read -rp 'Nom : ' NOM && kubectl -n serelina create configmap serelina-representative --from-literal=name="$NOM"
```

`deploy.sh` l'écrit dans la page, et s'arrête avant de changer quoi que ce soit s'il manque. Pour le changer : `kubectl -n serelina delete configmap serelina-representative`, la même commande, puis `scripts/deploy.sh`. L'adresse `representant-ue@candelaresi.fr` est une redirection chez OVH.

### 6. Le premier déploiement

```sh
scripts/deploy.sh
```

Il choisit lui-même la version à déployer (voir « Mettre à jour »).

Le script prend les manifestes **tels qu'ils sont dans ce commit** (pas ceux de la copie de travail) : images et manifestes vont toujours ensemble. Au premier déploiement : la base est créée (comptes et mots de passe), une première sauvegarde crée le dépôt restic, le Job de migration crée les tables, puis l'API devient prête. À la fin, il affiche la version de l'API, et vérifie la 0.20.

Depuis le Mac :

```sh
curl https://api-serelina.candelaresi.fr/v1/version
```

### 7. Répéter une restauration (données fictives, avant J1)

C'est la condition du jalon J1 (`plan.md`) : une sauvegarde qu'on n'a jamais restaurée ne compte pas. La base de prod est encore vide de vraies familles (la reprise de la 0.20 est B-117), on répète donc dessus avec un compte fictif :

Les sauvegardes lancées à la main sont étiquetées `manual` et on garde les 10 dernières : elles n'effacent ni celle de la nuit, ni la précédente faite à la main.

1. `scripts/backup-now.sh` : sauvegarde **A**, sans compte.
2. Créer un compte fictif depuis le Mac :
   ```sh
   curl -i https://api-serelina.candelaresi.fr/v1/auth/signup -H 'Content-Type: application/json' \
     -H 'X-Requested-With: serelina' -H 'X-Client: android' \
     -d '{"displayName":"Essai","email":"essai@example.test","password":"essai-restauration-2026","language":"fr","healthConsent":true,"termsAccepted":true}'
   ```
   (réponse `202`).
3. `scripts/backup-now.sh` : sauvegarde **B**, avec le compte.
4. `scripts/snapshots.sh` : noter les identifiants de A et B.
5. `scripts/restore.sh <A>` : le compte a disparu (`scripts/status.sh` ou `kubectl -n serelina exec serelina-db-0 -- psql -U postgres -d serelina -c 'SELECT count(*) FROM serelina.accounts'`).
6. `scripts/restore.sh <B>` : le compte est revenu, l'API répond.
7. `scripts/restore.sh <A>` pour repartir d'une base vide.

Cette suite a été jouée dans un conteneur de test (PostgreSQL 18.7, images de la PR) : création de la base, migration, API, sauvegarde, restauration, règles par ligne et droits intacts après la restauration.

### 8. Les e-mails ne doivent pas arriver en spam

Dans la zone DNS de `candelaresi.fr` (chez Cloudflare), pour le domaine d'expédition :

- **SPF** : un enregistrement `TXT` sur le domaine d'expédition qui autorise le fournisseur SMTP (sa documentation donne la valeur, par exemple `v=spf1 include:<fournisseur> ~all`). S'il existe déjà pour la 0.20, ne pas en créer un second : il ne doit y en avoir qu'un.
- **DKIM** : la clé publique donnée par le fournisseur, en `TXT` (ou `CNAME`) sur `<sélecteur>._domainkey`.
- **DMARC** : `TXT` sur `_dmarc` : `v=DMARC1; p=none; rua=mailto:<adresse admin>` pour commencer, puis `p=quarantine` quand les rapports sont propres.

Vérifier en s'inscrivant avec une vraie adresse Gmail : l'e-mail de confirmation doit arriver en boîte de réception, et « Afficher l'original » doit dire `SPF: PASS`, `DKIM: PASS`, `DMARC: PASS`. Le lien de l'e-mail mène à `serelina.candelaresi.fr/verify-email` (`webOrigin`, `emails.md`) : il ouvre l'app (étape 3).

### 9. Renouveler les journaux chaque mois

k3s garde les journaux d'un conteneur tant qu'il n'est pas remplacé, et la politique de confidentialité promet 90 jours au plus (`logs.md`). Une seule fois, une fois la 0.38.0 déployée :

```sh
scripts/renew-logs.sh            # essai : remplace les conteneurs un par un, sans coupure
scripts/renew-logs.sh schedule   # puis le 1er de chaque mois à 4 h 45, par la crontab ; le relancer ne crée pas de doublon
```

`crontab -l` montre la ligne. Le résultat du dernier passage est dans `~/renew-logs.log` ; personne n'est prévenu d'un échec. `scripts/status.sh` donne l'âge de chaque copie : plus de 31 jours pour l'API, le tunnel ou le site, et le passage du mois n'a pas eu lieu.

## Mettre à jour

```sh
cd ~/serelina/serelina/deploy/k3s
scripts/deploy.sh
```

Pas de `git pull` ni de commit à donner. Avant l'étape 1, le script :

1. met le clone à jour avec `main`, et repart avec ses propres scripts à jour si quelque chose a bougé ;
2. cherche le dernier commit de `main` dont les deux images sont publiées. Un merge qui ne touche que les apps, les outils, la doc ou le numéro de version ne publie pas d'image : il est sauté ;
3. affiche la version en ligne et celle qu'il va déployer.

Si le serveur a changé mais que ses images ne sont pas publiées (la CI `serelina-ci` tourne encore, ou a échoué), il s'arrête sans rien déployer, au lieu de prendre une version plus ancienne. Attendre que la CI de `main` soit verte (la relancer si elle a échoué), puis relancer le script.

Pour déployer un commit précis : `scripts/deploy.sh <commit complet>`. Prendre un commit de merge de `main` : c'est lui que la CI construit et étiquette, pas le dernier commit de la branche. Le clone n'est alors pas mis à jour.

| Étape | Ce qui se passe | Si ça échoue |
|---|---|---|
| 1 | la 0.20 répond ; les images du commit existent dans GHCR ; les manifestes sont pris dans le commit ; les Secrets et le nom du représentant existent | rien n'est fait |
| 2 | sauvegarde d'avant migration (`serelina-backup-pre-migration-…`), **avant de toucher à quoi que ce soit dans k3s** | rien n'a changé |
| 3 | la base et la configuration sont mises à jour ; **l'API garde son image** | pas de migration, l'API n'a pas changé |
| 4 | le Job `serelina-migrate` joue les migrations avec le compte propriétaire | l'API tourne toujours avec l'ancienne image : voir « Si une migration échoue » |
| 5 | l'API passe à la nouvelle image : une nouvelle copie démarre, reçoit du trafic quand `/health/ready` répond, puis une ancienne s'arrête ; et ainsi de suite | les anciennes copies servent toujours ; le script donne la commande de retour arrière |
| 6 | le site des liens tourne ; la version répond ; la 0.20 répond | un site en panne est signalé sans rien arrêter |

**Pourquoi l'ancienne API supporte la nouvelle base** : entre l'étape 4 et la fin de l'étape 5, l'ancienne image tourne sur le nouveau schéma. Chaque migration doit donc rester compatible avec la version d'avant : on ajoute d'abord (colonne, table), on supprime dans une version suivante (`base-de-donnees.md`). C'est la règle qui permet la mise à jour sans coupure, et le retour arrière sans restauration.

**La version de la v1.0** (`serelina/gradle.properties`) monte à chaque PR qui change le code de `serelina/`, comme depuis B-101. Ce qui est déployé se désigne par le commit (étiquette des images), et l'API annonce sa version sur `/v1/version`. Pas de numéro de version à donner au déploiement.

## Retour arrière

```sh
scripts/rollback.sh <commit d'avant>
```

Il remet l'API et la sauvegarde sur les images **et les manifestes** de ce commit, **sans toucher à la base**. L'ancienne API accepte le schéma plus récent (règle ci-dessus). Le commit d'avant : celui que `deploy.sh` a affiché sur la ligne « en ligne », avant l'étape 1.

**Exception connue (B-106, migration `V005`)** : la 0.6.0 et les versions d'avant lisent le prénom d'une personne comme obligatoire. Avant de revenir à une version d'avant la 0.7.0, vérifier qu'aucun enfant à venir n'est enregistré sans prénom (la réponse doit être `0`) :

```sh
kubectl -n serelina exec serelina-db-0 -- psql -U postgres -d serelina -tAc 'SELECT count(*) FROM serelina.persons WHERE display_name IS NULL'
```

Sinon, ce foyer verrait `GET /me` en erreur avec l'ancienne version : donner d'abord un prénom à l'enfant dans l'app (ou rester en 0.7.0). Le même cas existe pendant la mise à jour vers la 0.7.0, tant que les anciennes copies tournent : il ne peut pas se produire, puisque seule la 0.7.0 crée un enfant sans prénom.

**Exception connue (B-114, migration `V008`)** : l'image de sauvegarde d'avant la 0.15.0 ne sait pas restaurer une copie d'avant `V008` par-dessus une base qui l'a jouée (« cannot drop schema serelina »). Seulement dans ce cas (retour à la 0.14.0 ou avant, **et** restauration), lancer d'abord, une fois le retour arrière fait :

```sh
kubectl -n serelina exec serelina-db-0 -- psql -U postgres -d serelina -c 'DROP FUNCTION serelina.admin_household_counts()'
```

**Exception connue (B-119, sans migration)** : la 0.16.0 et les versions d'avant ont un interrupteur du congélateur, que la 0.17.0 n'écrit plus. Un foyer créé ou repris de la 0.20 en 0.17.0 y verrait son congélateur coupé (poches gardées, mais ni congeler ni décongeler). Après un retour à la 0.16.0 ou avant, l'activer partout :

```sh
kubectl -n serelina exec serelina-db-0 -- psql -U postgres -d serelina -c 'UPDATE serelina.households SET freezer_enabled = true'
```

Si une migration a cassé des données (cas rare, que la règle ci-dessus et les tests doivent éviter) : **d'abord** `scripts/rollback.sh <commit d'avant>` (l'ancienne image accepte encore le nouveau schéma), **puis** restaurer la sauvegarde d'avant migration (`scripts/snapshots.sh`, étiquette `pre_migration`). Dans l'autre ordre, l'API récente redémarrerait sur un schéma trop ancien et ne serait jamais prête.

## Si une migration échoue

Flyway joue chaque migration dans une transaction : une migration qui échoue est annulée, la base reste comme avant. L'API n'a pas changé d'image. Donc :

1. lire le log : `kubectl -n serelina logs job/serelina-migrate` (événement `db.migration.failed`) ;
2. corriger par une **nouvelle** migration dans une PR (une migration mergée n'est jamais modifiée) ;
3. redéployer avec le nouveau commit.

## Restaurer une sauvegarde

```sh
scripts/snapshots.sh            # la liste : date, type (nightly, pre_migration), identifiant
scripts/restore.sh <identifiant>
```

Il demande de taper « restaurer », arrête l'API et la sauvegarde de la nuit, attend que la base réponde (environ une minute au plus), rejoue la sauvegarde (le superutilisateur `postgres` supprime tout le schéma `serelina`, puis recrée celui de la sauvegarde, **en une seule transaction** : si une étape échoue, la base reste comme avant), puis redémarre l'API et la sauvegarde ; il les redémarre aussi s'il s'arrête en route (erreur, Ctrl-C). Tout ce qui a été écrit après la sauvegarde est perdu. L'image de l'API doit accepter le schéma de la sauvegarde : pour revenir avant une migration, faire d'abord le retour arrière (section précédente).

**Si le VPS est perdu** : réinstaller k3s (étapes 1 et 2), recréer les Secrets avec `create-secrets.sh` en donnant **le même compte Cloudflare et le même bucket** (et une nouvelle clé R2 si l'ancienne est perdue), puis remplacer le mot de passe restic tiré au hasard par celui du gestionnaire de mots de passe (« Changer un secret »), déployer, et restaurer la dernière sauvegarde.

## Les sauvegardes

- **Quand** : chaque nuit à 4 h 15 (heure de Paris, `backup.yaml` : hors de l'heure qui saute ou se répète au changement d'heure), et avant chaque migration.
- **Comment** : restic lance `pg_dump` avec le compte `serelina_backup` (lecture seule, mais il voit tous les foyers : `BYPASSRLS`) et lit sa sortie, sans fichier en clair ; si `pg_dump` échoue, aucune sauvegarde tronquée n'est enregistrée. restic chiffre la copie, puis l'envoie lui-même à Cloudflare R2 (S3), dans un bucket de juridiction européenne (P-10). Même version de restic que la 0.20, dépôt et mot de passe séparés.
- **Ce qu'on garde** : 7 sauvegardes de nuit quotidiennes, 4 hebdomadaires, 12 mensuelles (comme la 0.20) ; les 10 dernières sauvegardes d'avant migration ; les 10 dernières lancées à la main. Rien de plus de 360 jours, quelle que soit la sorte (P-30) : aucune sauvegarde ne dépasse donc les treize mois de la politique de confidentialité. Si elles échouent toutes, les anciennes restent : réparer vite.
- **Ce qui est écrit** : une ligne dans `backup_runs` (type, début, fin, résultat `ok` ou `failed`, taille, espace libre du disque), que l'écran « Serveur » de l'administration (B-114) affiche en « Dernière sauvegarde », « Taille des sauvegardes » et « Espace disque libre ». La taille est celle de **toutes les sauvegardes gardées** chez Cloudflare R2 (`restic stats --mode raw-data`), pas celle de la dernière copie ; vide si la sauvegarde a échoué. Logs `backup.started`, `backup.succeeded` (avec la taille de la copie et celle du dépôt), `backup.failed` (avec l'étape), sans aucune donnée.
- **Si elle échoue** (de nuit ou d'avant migration) : un e-mail « Serelina : la sauvegarde a échoué » part vers l'adresse d'alerte. Il dit laquelle (de la nuit, d'avant migration), ce qui a raté en clair (dépôt introuvable, copie de la base, effacement des anciennes sauvegardes), l'heure de début (heure de Paris) et la commande pour lire le log ; aucune donnée. Pas de nouvel essai automatique.
- **Lancer une sauvegarde maintenant** : `scripts/backup-now.sh`.

## Lire les logs

```sh
kubectl -n serelina logs -l app=serelina-api -f --prefix      # les deux copies de l'API
kubectl -n serelina logs job/serelina-migrate                  # la dernière migration
kubectl -n serelina get jobs                                   # les sauvegardes récentes, puis :
kubectl -n serelina logs job/<nom>
kubectl -n serelina logs serelina-db-0                         # PostgreSQL (connexions, erreurs sans valeur)
kubectl -n serelina logs -l app=serelina-api --previous        # avant le dernier redémarrage
kubectl -n serelina logs -l app=serelina-api | jq 'select(.correlationId=="…")'
```

PostgreSQL n'écrit aucune valeur dans ses logs (`log_statement=none`, `log_error_verbosity=terse`, etc., dans `postgres.yaml`, d'après `logs.md`).

## Changer un secret

Les Secrets se remplacent avec la même commande que leur création, suivie de `--dry-run=client -o yaml | kubectl apply -f -`, puis on redémarre ce qui les lit. Par exemple, le jeton du tunnel :

```sh
read -rs TOKEN && kubectl -n serelina create secret generic serelina-tunnel \
  --from-file=token=<(printf '%s' "$TOKEN") --dry-run=client -o yaml | kubectl apply -f - && unset TOKEN
kubectl -n serelina rollout restart deployment/serelina-tunnel
```

- **Options de l'API** (SMTP, `webOrigin`) : relire `options.json` (`kubectl -n serelina get secret serelina-options -o jsonpath='{.data.options\.json}' | base64 -d`), le modifier, le remettre de la même façon, puis `kubectl -n serelina rollout restart deployment/serelina-api` (redémarrage copie par copie, sans coupure).
- **Mot de passe d'un compte PostgreSQL** : le Secret `serelina-db` ne sert qu'à la création de la base. Changer d'abord dans la base (`kubectl -n serelina exec -it serelina-db-0 -- psql -U postgres -d serelina -c '\password serelina_app'`), puis dans `serelina-db` et dans les options.

## Migrer une famille depuis la 0.20

L'outil et les scripts de B-117 (migration réelle 0.20 → v1.0). Ce que devient chaque donnée, le calendrier et les messages aux familles : `migration-0.20.md`. **La 0.20 n'est ni arrêtée ni modifiée** : les scripts lisent ses fichiers en lecture seule.

Tout se lance sur le VPS, dans `~/serelina/serelina/deploy/k3s`. Les données restent sur le VPS. `rehearse` et `check` n'affichent que des nombres et des raisons ; `list` et `migrate` affichent aussi des noms de dossiers et des identifiants : **ne pas coller leur sortie** dans une conversation, une issue ou une PR.

### Une seule fois

1. La v1.0 est déployée en 0.16.0 ou plus (« Mettre à jour »).
2. `sudo apt install sqlite3`
3. `scripts/migrate-020.sh list` : le numéro de chaque foyer. Si la 0.20 n'est pas dans `~/baby-tracker` : `HOUSEHOLDS_020=<dossier>/data/households scripts/migrate-020.sh list`.

### La répétition à blanc

```sh
scripts/migrate-020.sh rehearse
```

Elle passe tous les foyers dans l'import, avec des adresses fictives, et n'en garde rien. Elle peut se lancer n'importe quand, autant de fois qu'on veut. À la fin : « tous passeraient », ou les numéros des foyers à corriger. À refaire peu avant la première bascule : les familles notent encore.

### Une ligne refusée

L'import montre la table, le numéro de la ligne et la raison, par exemple `events, ligne 412 : minuteur en cours`. Pour retrouver la saisie, sur le VPS (à garder pour soi) :

```sh
sudo sqlite3 -readonly <dossier de la 0.20>/data/households/<foyer>/data.db "SELECT type, started_at, ended_at FROM events WHERE id = 412"
```

| Raison | Quoi faire |
|---|---|
| minuteur en cours | la famille arrête ou supprime cette saisie dans la 0.20 |
| heures refusées, valeur hors bornes, champ refusé | la famille corrige ou supprime la saisie dans la 0.20 |
| illisible, format inattendu | supprimer la saisie dans la 0.20, ou ajouter une tolérance à l'outil (une PR, et une ligne dans `migration-0.20.md`) |
| données « Maman » sans parent désigné | ajouter la ligne `maman=<identifiant>` le jour J |
| l'adresse de ce parent a déjà un compte v1.0 | ce foyer est déjà importé ; sinon, le parent s'est inscrit seul (la répétition ne peut pas le voir). S'il n'a rien noté dans Serelina, il supprime ce compte et on relance ; sinon, il exporte d'abord |

Ne jamais corriger directement le fichier de la 0.20 pendant qu'elle tourne.

### Le jour J d'une famille

Avant : les adresses des parents et leur pays (pour le fuseau) sont relus avec la famille, qui a arrêté ses minuteurs et ne note plus rien. Si le bébé n'est pas encore né, sa date prévue dans la 0.20 doit être à venir : sinon l'import le croit né.

```sh
scripts/migrate-020.sh migrate <n>
```

| Étape | Ce qui se passe | Si ça échoue |
|---|---|---|
| 1 | la 0.20 répond ; le pod de la bascule démarre ; le fichier du foyer est copié | rien n'a changé |
| 2 | les identifiants des parents s'affichent ; on colle une ligne par parent, `identifiant adresse` (ou `identifiant -` pour un parent sans compte), puis une ligne vide | rien n'a changé |
| 3 | l'essai : tout est écrit et recompté pour de vrai, puis annulé | rien n'a changé : corriger, relancer |
| 4 | on relit, puis on tape « importer » | autre réponse : rien n'a changé |
| 5 | l'import, en une seule transaction ; l'identifiant du foyer v1.0 s'affiche, puis la commande du lendemain : **la garder** | rien n'a été écrit ; si la connexion se coupe au mauvais moment, le script demande à la base si la famille est migrée et le dit |
| 6 | la copie et le pod sont effacés | la commande pour effacer la copie s'affiche |

Deux lignes facultatives à l'étape 2 : `maman=<identifiant>` (qui reprend l'onglet « Maman », si la 0.20 ne le dit pas ou si ce parent n'est pas repris) et `fuseau=Europe/Paris` (sinon `Europe/London`, le fuseau de la 0.20 ; les parents peuvent le changer dans l'app).

Ensuite, écrire à la famille. Chaque parent se connecte avec son adresse et son mot de passe de la 0.20.

**Pour le foyer de Thomas, le premier** : une fois connecté, se rendre administrateur avec `scripts/admin.sh add` (« Devenir administrateur »).

### Le lendemain

Lancer la commande affichée pendant la bascule : `scripts/migrate-020.sh check <n> <instant> <empreinte>`. Elle dit si quelque chose a changé dans la 0.20 depuis la copie (ajouté, modifié ou supprimé), et combien. Si oui, la famille le recopie dans Serelina. Garder la commande : elle resservira avant de supprimer le fichier.

### Annuler une bascule

La 0.20 a toujours les données : la famille y retourne avec ses identifiants. Si elle a déjà noté des choses dans Serelina, elle les exporte d'abord. Puis supprimer les comptes importés dans l'administration (`POST /admin/accounts/{id}/delete`, B-114) : avec le dernier parent, tout le foyer part. L'import peut alors être relancé avec `migrate <n>`. Tout cela n'est possible que tant que le fichier 0.20 de la famille n'est pas supprimé.

Tant que l'écran d'administration n'existe pas (C-217, administration web), cette route s'appelle avec le compte administrateur, par exemple depuis Postman. Pour le foyer de Thomas lui-même : chaque parent supprime son propre compte (`POST /me/delete`, ou les réglages de l'app).

### Supprimer le fichier 0.20 d'une famille

Seulement quand la famille a confirmé que tout est dans Serelina. **C'est définitif** : les premières fois et les notes des températures et des sorties, que la v1.0 ne reprend pas, partent aussi.

1. Relancer la commande `check` gardée à la bascule. Si elle ne dit pas « rien n'a changé », s'arrêter et voir avec la famille.
2. Relever le nom du dossier du foyer : `scripts/migrate-020.sh list`.
3. Supprimer, la 0.20 arrêtée (l'autre famille est coupée pendant ce temps) :

```sh
cd ~/baby-tracker/deploy/compose
sudo docker compose stop app
sudo rm -r data/households/<foyer>
sudo nano secrets/options.json     # retirer ce foyer : ses parents et leurs mots de passe
sudo ./apply.sh                    # relance la 0.20
```

**Ne pas oublier `options.json`** : sinon la 0.20 recrée un foyer vide au démarrage, avec les anciens identifiants, et la famille pourrait y noter par erreur. Pour `household-1`, ce sont `parent1_…`, `parent2_…` et `mom_parent` en haut du fichier ; pour un foyer de la liste `households`, son bloc entier. Après la suppression, `list` ne montre plus ce foyer, et les numéros des suivants ont changé : les relire avant un `check`.

S'il ne reste que ce foyer, passer directement à la suite.

### Arrêter la 0.20 et supprimer ses sauvegardes

La toute dernière étape, quand **les deux familles** ont confirmé. Après elle, il ne reste aucune copie de la 0.20.

1. Dernier `check` pour chaque foyer encore présent.
2. D'abord une petite PR, déployée : retirer la vérification de la 0.20 (`check_020`) des scripts de la v1.0. Sans elle, `deploy.sh`, `rollback.sh` et `restore.sh` refusent de tourner dès que la 0.20 est arrêtée.
3. Dans Cloudflare, rediriger `baby.candelaresi.fr` vers `serelina.candelaresi.fr`.
4. Arrêter la 0.20, puis supprimer ses données et ses secrets :

```sh
cd ~/baby-tracker/deploy/compose
sudo docker compose down
sudo rm -r data secrets
```

5. Dans Google Drive, supprimer le dossier **`baby-tracker-backups`**, puis vider la corbeille (sinon il y reste 30 jours). Les sauvegardes de la v1.0 n'y sont plus : elles sont chez Cloudflare R2 (P-10).
6. S'il reste une ancienne sauvegarde Home Assistant du Pi, elle contient aussi ces données : la supprimer.

## Devenir administrateur

L'API ne sait pas nommer un administrateur : ça se fait ici, sur le VPS (B-114). Le compte doit exister et avoir confirmé son adresse.

```sh
cd ~/serelina/serelina/deploy/k3s
scripts/admin.sh add       # demande l'adresse e-mail ; `remove` pour retirer le rôle, `list` pour vérifier
```

Pas besoin de se reconnecter : l'API relit ce droit à chaque requête.

## Interroger la base avec son propre compte

Un compte PostgreSQL à soi, en lecture seule (comme un login SQL Server avec `db_datareader`), pour ne pas utiliser `postgres`.

1. Une fois, sur le VPS : `scripts/create-db-user.sh <nom>`. Il demande un mot de passe ; le relancer le change.
2. Sur le VPS, ouvrir le passage vers la base, et le laisser ouvert : `kubectl -n serelina port-forward pod/serelina-db-0 15432:5432`.
3. Sur le Mac, dans un autre terminal : `ssh -N -L 15432:127.0.0.1:15432 <utilisateur>@<VPS>`.
4. Se connecter à `localhost:15432`, base `serelina`, compte `<nom>` (DBeaver, VS Code, `psql`…).

- **Les tables des foyers paraissent vides** : la règle par ligne s'applique à ce compte aussi. Les comptes, les sauvegardes et le journal se lisent.
- **Garder ce mot de passe comme celui de `postgres`** : ce compte n'écrit rien, mais il lit les adresses e-mail et les empreintes des mots de passe.
- **Un mot de passe est toujours demandé**, même par ce tunnel (`base/postgres/pg_hba.conf`, depuis la 0.15.0). Fermer les deux terminaux quand on a fini.
- **Après une reconstruction du serveur** : une restauration ne ramène pas ce compte ; relancer l'étape 1.

## Vérifier le temps réel en ligne (au jalon « API utilisable par un client »)

Le temps réel arrive avec B-107 (saisies et minuteurs) : chaque copie de l'API garde ses propres connexions WebSocket (`/live`), et PostgreSQL relaie les avis de changement entre les deux copies (`LISTEN` / `NOTIFY`, `architecture.md`). Le risque : un parent connecté à la copie A ne voit pas une saisie faite sur la copie B. Les tests automatiques tournent avec une seule copie ; cette vérification se fait donc à la main, une fois, sur le VPS, avec un compte fictif de deux parents du même foyer :

1. `kubectl -n serelina get pods -l app=serelina-api` : noter les deux copies, A et B.
2. Dans deux terminaux, joindre chaque copie directement, sans passer par le tunnel : `kubectl -n serelina port-forward pod/<A> 18080:8080` et `kubectl -n serelina port-forward pod/<B> 28080:8080`.
3. Chaque parent se connecte avec l'en-tête `X-Client: android` pour recevoir un jeton (comme dans Postman), puis ouvre `/live` sur sa copie avec `websocat` (`sudo apt install websocat`, ou un binaire de GitHub) :
   ```bash
   # parent 1, copie A (le jeton et le foyer viennent de la réponse de /v1/auth/login)
   websocat -H "Authorization: Bearer $JETON_1" ws://localhost:18080/v1/households/$FOYER/live
   # parent 2, copie B
   websocat -H "Authorization: Bearer $JETON_2" ws://localhost:28080/v1/households/$FOYER/live
   ```
4. Parent 2 enregistre une saisie sur la copie B :
   ```bash
   curl -s -X PUT "http://localhost:28080/v1/households/$FOYER/events/$(uuidgen)" \
     -H "Authorization: Bearer $JETON_2" -H "X-Requested-With: serelina" -H "Content-Type: application/json" \
     -d '{"personId":"'$ENFANT'","type":"diaper","startedAt":"'$(date -u +%FT%TZ)'","details":{"wet":true}}'
   ```
   Les **deux** terminaux `websocat` affichent `{"kind":"event","personId":"…","id":"…"}`. Puis l'inverse (saisie sur la copie A).
5. `kubectl -n serelina rollout restart deployment/serelina-api` pendant que les deux sont connectés : `websocat` s'arrête (la copie s'éteint) ; une app se reconnecte toute seule et recharge son écran.

Ce que le serveur envoie, et quand il ferme la connexion : `api.md`, « Temps réel ». Si l'écoute de PostgreSQL tombe sur une copie, les logs ont `live.listener.failed` ; elle recommence seule, et débranche ses apps pour qu'elles rechargent.

## Ce qui n'est pas fait ici

- **Environnement de test en ligne** : non (`architecture.md` : seulement s'il reste simple). Les essais se font en local (`docker compose up`) ; un namespace de test pourra s'ajouter avec les mêmes manifestes.
- **Déploiement automatique depuis GitHub Actions** : non. Thomas lance `deploy.sh` en SSH. Raisons : aucune clé SSH du VPS dans un dépôt public, et chaque étape reste visible pendant qu'on apprend k3s. Un outil qui suit le dépôt (Flux, Argo CD) pourra venir après la v1.0.
- **L'app web** : P-27 (Mettre l'app web en ligne). Elle prendra la place du site des liens (`base/site.yaml`) sur `serelina.candelaresi.fr`, et devra continuer à servir ses fichiers `.well-known`.
- **Surveillance externe et historique des logs** : après la v1.0 (P-05, P-06, `logs.md`).
- **Alerte « la sauvegarde n'a pas tourné du tout »** (CronJob suspendu, pod qui ne démarre pas) : l'e-mail d'échec ne part que si le script tourne. Un signal externe (type Healthchecks.io) vient avec P-06 ; en attendant, `scripts/status.sh` montre la date de la dernière sauvegarde.
- **PostgreSQL 19** : `veille.md` prévoit d'attendre sa première ou deuxième version corrective. Au 22 décembre 2026, seule la 19.0 existe : B-117 ne l'a donc pas fait. La base de prod reste sans vraie famille jusqu'à la première bascule : le changement reste simple jusque-là (une PR qui change l'image partout, puis recréer la base vide). À faire avant de migrer le foyer pilote si la 19.1 est sortie ; sinon, le pilote se fait en 18 (supportée cinq ans) et le passage en 19 devient une vraie mise à jour de la base.
