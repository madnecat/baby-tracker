# Handover — où on en est (2026-12-09)

À lire au début de la prochaine session : Claude refait ce récap, puis pose les questions ci-dessous **une par une**.

## Où on en est

- Lot 0 (cadrage v1.0) : B-001 à B-006 mergées. B-007 (migration), B-008 (tests) et B-009 (plan de dev) sont écrites dans **la PR #26** (branche `b-007-008-009-lot0-fin`, worktree `.claude/worktrees/lot0-fin`). Elles ont été relues par des agents, corrigées, et les autres docs de `docs/v1/` ont été alignés.
- La PR #26 attend **les réponses de Thomas** aux questions ci-dessous, puis sa relecture et son merge.
- Après le merge : passer B-007 à B-009 à « fait » sur le board, ajouter `migration-0.20.md`, `tests.md` et `plan.md` à l'index des docs du board, supprimer le worktree, puis enchaîner sur **B-010** (audit des écrans) et **B-011** (adapter le design ; dernière carte avant le code).
- Board : https://claude.ai/artifact/F36T6zSyLbqp77oJ9Wyn7j

## À vérifier d'abord

0. **Où tourne la 0.20 aujourd'hui : le Pi (add-on Home Assistant) ou le VPS (Docker Compose) ?** Les docs disent VPS depuis le 2026-11-29, le skill `deploy` vise encore le Pi. Les commandes de bascule de B-007 en dépendent.

## Questions pour Thomas (recommandation entre crochets)

**B-007 — migration (`migration-0.20.md`)**
1. E-mails : chaque famille envoie une adresse par parent avec son accord écrit ; Thomas écrit à chaque adresse (« répondez OK ») ; l'import crée des comptes non confirmés, le parent confirme à la première connexion. [oui, plutôt qu'une connexion par nom d'utilisateur en v1]
2. Consentement santé des comptes repris : demandé à la première connexion (mêmes cases qu'à l'inscription, un petit écran pour B-011), accès bloqué avant. [oui]
3. Verrouiller le foyer dans la 0.20 juste après l'import (exception réversible à « 0.20 intacte ») pour éviter les doubles saisies, donc les doubles doses. [oui ; sinon contrôle à J+1]
4. Tétées « les deux côtés » : partage gauche/droite laissé vide. [oui, ne pas inventer 50/50]
5. Notes des températures et des sorties : non importées (gardées dans l'archive de bascule). [oui]
6. Date de fin de la 0.20 annoncée dès le premier message : 3 mois après l'ouverture de la migration, et au moins 4 semaines après la dernière famille migrée. [oui]

**B-008 — tests (`tests.md`)**
7. Installer Docker Desktop (WSL 2) sur le PC Windows pour lancer PostgreSQL dans les tests en local. [oui ; sinon ces tests ne tournent qu'en CI]
8. Plus jamais de copie de la prod, même anonymisée : données fictives seulement ; la seule passe sur des vraies données est la répétition de B-117, sur le VPS, qui n'affiche que des comptages. [oui, puis aligner ADR, architecture, base de données, B-003]

**B-009 — plan (`plan.md`)**
9. Ordre et cartes : C-201 après B-101, B-116 après B-102 et k3s (déjà dans le backlog) ; B-011 ajoute C-216 (accès client à l'API, M), C-214 « Stores : assets et publication » (M), les textes légaux, et C-217 admin web minimale (S). [oui ; alternative : pas d'écrans d'admin en v1.0]
10. Le compte à rebours de fin de la 0.20 part de « l'ouverture de la migration » (pas de la publication sur les stores). [oui]
11. Comptes stores personnels ou organisation, statut DSA. [personnels, « non professionnel » si l'app ne rapporte rien ; Google vers J2, Apple vers J3]
12. Android comme cible principale de dev, web vérifié à chaque écran, iOS par lots sur le Mac. [oui]
13. Adopter maintenant les règles de recalage (Fondations > 12 sessions, ou 4 semaines sans merge) et l'ordre de coupe (web Wasm, puis C-212, puis écrans d'admin). [oui]

## Critique d'ensemble à discuter (après les questions)

- **Coupes proposées pour le MVP** : un seul pod backend (le déploiement progressif suffit pour zéro coupure) ; temps réel par étapes (même contrat) ; admin minimale ; stores et C-212 hors v1.0 ; trancher le rôle du web (vrai client ou coupé).
- **À garder** : isolation des foyers dans PostgreSQL (RLS, compte applicatif).
- **Trous sans carte** : fournisseur d'e-mail et anti-spam (SPF/DKIM/DMARC) ; alerte « la sauvegarde n'a jamais tourné » (P-06 à remonter ?) ; comportement hors réseau ; version minimale des apps ; mécanisme de déploiement depuis un dépôt public.
- **Méthode** : ~2 500 lignes de docs. Une seule liste de décisions et une seule liste de questions ; le code devient la référence une fois écrit ; une PR qui change une décision corrige toutes ses mentions.
- **Plus gros risque** : que le projet ne sorte jamais (3 technos nouvelles, seul, avec un bébé).
