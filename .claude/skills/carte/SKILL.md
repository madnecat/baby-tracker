---
name: carte
description: Prendre une carte du board Serelina v1.0 (B-xxx, C-xxx) et la mener jusqu'au merge, dans l'ordre voulu par Thomas. À lire dès qu'on commence une carte, et au moment de la PR et du merge.
---

# Prendre une carte Serelina v1.0

Le processus de Thomas (2026-12-14), dans cet ordre. Aucune étape n'est facultative.

Le board : artifact « Board Serelina v1.0 » (slug `71aac999-6038-4294-9e2f-385753093caa`), collection `tasks`,
un document par carte (`tasks/b-115`…), champs `code`, `title`, `status` (`todo`, `doing`, `done`), `deps`,
`desc`, `branch`, `links`. L'artifact est public : chaque écriture passe `shared_live: "public"`.

Toujours écrire un code de carte avec son titre en clair (« B-115 (e-mails transactionnels) »), et poser les
questions à Thomas une par une.

## 1. Mettre la carte « en cours »

- Vérifier que ses dépendances (`deps`) sont `done` sur le board. Sinon, le dire et proposer la bonne carte.
- `db_write` : `status: "doing"` et `branch: <la branche de travail>`.

## 2. Relire le contexte et chercher les incohérences

Lire avant d'écrire du code : `docs/v1/handover.md`, la carte dans `docs/v1/backlog.md`, les docs de `docs/v1/`
qui la concernent (au moins `plan.md`, `tests.md`, `logs.md`, `adr-001-backend.md`, `architecture.md`), les
décisions du design (`design/decisions.md`), et le skill `serelina-backend` pour du code dans `serelina/`.

Noter chaque incohérence trouvée (entre la carte, le board, les docs, l'ADR, le design, le code existant) :
- celles qu'on peut corriger sans changer une décision de Thomas : les corriger dans la PR ;
- les autres : les lister dans la PR et en parler à Thomas, une question à la fois.

## 3. Faire la carte

Suivre `serelina-backend` (code) et `workflow` (version de l'app qui ne monte que si le code de `serelina/`
change). Tests verts en local (`./gradlew check`) avant la PR. Documenter dans `docs/v1/`.

## 4. Ouvrir la PR

- Prête pour relecture, **pas en brouillon** : Thomas ne peut pas merger un brouillon.
- Le corps dit : ce qui est fait, les choix et pourquoi, les incohérences trouvées, ce qui est reporté et vers
  quelle carte, comment essayer en local, et les commandes git pour Thomas
  (`cd ~/Documents/workspace/baby-tracker && git fetch origin && git switch <branche> && git pull`).
- Ajouter le lien de la PR dans `links` de la carte sur le board.

## 5. En parallèle, deux relectures par des sous-agents

Une fois la PR ouverte, lancer **en même temps** deux sous-agents indépendants (outil Agent, en arrière-plan),
chacun avec le numéro de la PR, la branche et la liste des docs à lire :

1. **Challenge technique** : remettre en cause les choix techniques de la PR (bibliothèques, architecture,
   sécurité, simplicité pour un débutant en Kotlin) et vérifier la cohérence avec les ADR (`docs/v1/adr-*.md`)
   et `architecture.md`. Il rend une liste de constats classés (bloquant, à discuter, mineur). On publie ces
   constats en commentaire de revue sur la PR, puis on corrige ce qui est bloquant ou évident.
2. **Cohérence avec le design** : comparer ce que fait la PR aux décisions du design (`design/decisions.md`,
   `design/todo.md`, planches de `design/canvas/`, page « ★ Décisions » de l'artifact des designs
   https://claude.ai/artifact/1Kt9HRcHdgKHhAJR73o3dU) : textes, parcours, règles, noms. Il **corrige** ce qu'il
   trouve dans la branche de la PR (ou, si la correction touche le design, le note dans `design/todo.md`).

Résumer à Thomas les deux retours en quelques lignes, avec ce qui a été corrigé et ce qui reste à trancher.

## 6. Après le merge

- `db_write` : `status: "done"`, `links` à jour.
- Mettre à jour `docs/v1/handover.md` (où on en est, prochaine carte) dans une petite PR de doc.
- Noter l'avancement dans la mémoire du projet (`/v1-avancement.md`).
