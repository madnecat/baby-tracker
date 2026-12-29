# Security policy

*Version française plus bas.*

## Reporting a vulnerability

Please **do not open a public issue**. Use [Report a vulnerability](https://github.com/madnecat/baby-tracker/security/advisories/new): only the maintainer sees the report.

Say what you found, how to reproduce it, and what someone could do with it. This is a small project run by one parent in their spare time: you will get an answer, but not always the same day. Please give us time to fix the problem before talking about it in public.

## What to test

Run Serelina on your own machine (`docker compose up` in [`serelina/`](serelina/README.md)) with made-up data. **Do not test the online service**: real families keep their babies' health data there.

Only the latest version of Serelina (`serelina/`) is maintained. The 0.20 at the root of the repository is being retired.

---

# Politique de sécurité

## Signaler une faille

**N'ouvrez pas d'issue publique.** Passez par [Report a vulnerability](https://github.com/madnecat/baby-tracker/security/advisories/new) : seul le mainteneur lit le message.

Dites ce que vous avez trouvé, comment le reproduire, et ce qu'une personne pourrait en faire. Serelina est un petit projet, tenu par un parent sur son temps libre : vous aurez une réponse, mais pas toujours le jour même. Merci de laisser le temps de corriger avant d'en parler en public.

## Quoi essayer

Lancez Serelina sur votre machine (`docker compose up` dans [`serelina/`](serelina/README.md)), avec des données inventées. **N'essayez rien sur le service en ligne** : de vraies familles y gardent les données de santé de leur bébé.

Seule la dernière version de Serelina (`serelina/`) est suivie. La 0.20, à la racine du dépôt, va être arrêtée.
