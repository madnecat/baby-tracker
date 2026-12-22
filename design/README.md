# Serelina v1.0 — design

Ce dossier contient tout le travail de design de la refonte de Baby Tracker 0.20 en **Serelina v1.0** : les décisions, le design system, les écrans (basse et haute fidélité) et les assets.

La source de travail reste le canvas Claude Design « Baby Tracker → v1.0 — Cadrage » (lien public : https://claude.ai/artifact/1Kt9HRcHdgKHhAJR73o3dU). Ce dossier en est la copie versionnée, pour que rien ne reste uniquement dans Claude.

## Contenu

| Chemin | Ce que c'est |
|---|---|
| `decisions.md` | Toutes les décisions produit, navigation, saisie, compte, plateformes, avec leur date |
| `design-system.md` | Le design system en texte : couleurs, typographie, espacements, icônes, composants, règles |
| `todo.md` | Ce qui reste ouvert, ce qui est remis à plus tard, les actions hors design |
| `assets/svg/` | Symbole, logotype, logos, icône d'app (iOS, Android), favicon, icônes (Serelina + Lucide) |
| `canvas/` | Les planches du canvas (`*.dc.html`) et leur disposition (`canvas.json`) |

## Lire les planches

Chaque fichier `canvas/*.dc.html` s'ouvre directement dans un navigateur. Les planches les plus utiles :

- **Référence du design system** (ce qui est décidé, à plat) : `Charte-Couleurs`, `Ref-Typo`, `Ref-Espaces`, `Ref-Icones`, `Ref-Navigation`, `Ref-Composants`, `Ref-Minuteur`, `Ref-Graphiques`, `Ref-Feuilles`, `Ref-Assets`.
- **Haute fidélité, téléphone** : `HF-Onboarding*`, `HF-Aujourdhui*`, `HF-Saisie*`, `HF-Journal`, `HF-Tendances`, `HF-Foyer*`, `HF-Reglages*`, `HF-Contractions`.
- **Haute fidélité, tablettes et web** : `HF-Tailles1*`, `HF-Tailles2*`.
- **Basse fidélité** : `Nav-*`, `Today`, `Journal`, `Tendances`, `Foyer`, `Onboarding`, `Reglages`, `Contractions`, `Tailles-*`, `Compte-MotDePasse`.
- **Planches à part de B-011** (Adapter le design aux décisions prises) : `B011-*`, écrans G1.1 et suivants. Des propositions tant qu'elles ne sont pas intégrées dans les planches HF ; chacune dit quel écran elle complète ou remplace.
- **Récapitulatifs des décisions** : `Recap-*`.

Les planches de plus de 7 900 px sont découpées en parties (`-2`, `-3`…), parce que le canvas n'affiche pas une planche au-delà de 8 000 px.

## Principes à garder en tête

- La 0.20 reste en production et n'est pas modifiée tant que la v1.0 n'a pas fait ses preuves.
- Six couleurs, pas une de plus (voir `design-system.md`).
- Zéro clavier pour noter, sauf le nom d'un médicament « Autre… ».
- Une API sans tâche planifiée en v1.0 : pas de notifications ni de rappels.
- Parents non genrés : un parent a un prénom, un rôle et ses fonctions activées.
