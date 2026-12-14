# Handover — où on en est (2026-12-14)

## Où on en est

- Lot 0 (cadrage v1.0) : B-001 à B-006 mergées. B-007 (migration), B-008 (tests) et B-009 (plan de dev) sont dans **la PR #26** (branche `b-007-008-009-lot0-fin`).
- Thomas a répondu le 2026-12-14 à toutes les questions de la PR. Ses réponses sont reportées dans `migration-0.20.md`, `tests.md` et `plan.md` (sections « Décisions de Thomas »), et les autres docs de `docs/v1/` sont alignés.
- La 0.20 tourne sur le **VPS** (Docker Compose), pas sur le Pi : le skill `deploy` du dépôt est à mettre à jour.
- Reste : la relecture et l'approbation de Thomas, puis le merge.
- Après le merge, et seulement si Thomas le demande : passer B-007 à B-009 à « fait » sur le board et ajouter les trois docs à son index. Puis **B-010** (audit des écrans) et **B-011** (adapter le design ; dernière carte avant le code, qui ajoute aussi C-214, C-216, C-217 et les textes légaux au backlog).

## Les décisions du 2026-12-14, en bref

- **Migration** : comptes repris créés complets (adresse confirmée, consentement santé enregistré, mot de passe de la 0.20 gardé) ; pas de verrou dans la 0.20, vérification à J + 1 ; tétées « les deux côtés » sans répartition ; notes des températures et sorties non reprises ; pas de date de fin annoncée pour la 0.20, bandeau manuel le moment venu.
- **Tests** : Docker Desktop (WSL 2) sur le PC ; données fictives générées, jamais de copie de la prod.
- **Plan** : ordre et cartes à ajouter acceptés ; comptes stores personnels, statut DSA « non professionnel » ; **Android et iOS en priorité, le web ensuite** ; règles de recalage et ordre des coupes adoptés.

## Critique d'ensemble, à discuter plus tard

- **Coupes possibles pour le MVP** : un seul pod backend ; temps réel par étapes (même contrat) ; admin minimale ; trancher le rôle du web (vrai client ou coupé).
- **Trous sans carte** : fournisseur d'e-mail et anti-spam (SPF/DKIM/DMARC) ; alerte « la sauvegarde n'a jamais tourné » ; comportement hors réseau ; version minimale des apps ; mécanisme de déploiement depuis un dépôt public.
- **Plus gros risque** : que le projet ne sorte jamais (3 technos nouvelles, seul, avec un bébé).
