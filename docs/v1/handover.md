# Handover — où on en est (2026-12-14, après B-101)

## Où on en est

- Lot 0 (cadrage v1.0) : B-001 à B-010 faits et mergés (PR #26 et #27). B-011 (adapter le design) attend le travail sur le front (décision de Thomas du 2026-12-14).
- **B-101 (squelette du backend)** : en PR depuis la branche `claude/project-thread-kf7faa`. Le dossier `serelina/` existe, avec son build Gradle, sa CI (`serelina-ci.yml`) et `docker compose up`. Ce qui est reporté à d'autres cartes est listé dans la PR.
- La 0.20 tourne sur le **VPS** (Docker Compose), pas sur le Pi : le skill `deploy` du dépôt est à mettre à jour.
- Suite prévue (`plan.md`) : B-102 (schéma de la base), B-115 (e-mails transactionnels), puis B-116 (déploiement de la v1 sur le VPS) ; en parallèle C-201 (projet Kotlin Multiplatform).

## Les décisions du 2026-12-14, en bref

- **Migration** : comptes repris créés complets (adresse confirmée, consentement santé enregistré, mot de passe de la 0.20 gardé) ; pas de verrou dans la 0.20, vérification à J + 1 ; tétées « les deux côtés » sans répartition ; notes des températures et sorties non reprises ; pas de date de fin annoncée pour la 0.20, bandeau manuel le moment venu.
- **Tests** : Docker Desktop (WSL 2) sur le PC ; données fictives générées, jamais de copie de la prod.
- **Plan** : ordre et cartes à ajouter acceptés ; comptes stores personnels, statut DSA « non professionnel » ; **Android et iOS en priorité, le web ensuite** ; règles de recalage et ordre des coupes adoptés.

## Critique d'ensemble, à discuter plus tard

- **Coupes possibles pour le MVP** : un seul pod backend ; temps réel par étapes (même contrat) ; admin minimale ; trancher le rôle du web (vrai client ou coupé).
- **Trous sans carte** : fournisseur d'e-mail et anti-spam (SPF/DKIM/DMARC) ; alerte « la sauvegarde n'a jamais tourné » ; comportement hors réseau ; version minimale des apps ; mécanisme de déploiement depuis un dépôt public.
- **Plus gros risque** : que le projet ne sorte jamais (3 technos nouvelles, seul, avec un bébé).
