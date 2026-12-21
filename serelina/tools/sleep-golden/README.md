# Réponses figées du sommeil (0.20)

`generate.mjs` fait tourner la logique de sommeil de la 0.20 (`web/src/lib/sleep.js`, `sleepGuidance.js`) sur
45 cas (16 scénarios nommés à deux instants, 6 profils générés en juin et le lendemain du passage à l'heure
d'hiver, un enfant sans date de naissance) et écrit leurs réponses dans
`backend/domain/src/test/resources/sleep/golden-0.20.json`. `NextSleepGoldenTest` vérifie que le portage Kotlin
(`domain/sleep`, B-112) donne les mêmes réponses.

À relancer seulement si la logique de la 0.20 change (elle ne devrait plus) :

```sh
cd serelina/tools/sleep-golden
TZ=Europe/Paris node generate.mjs
```

Le fuseau compte : la 0.20 calcule en heure locale du navigateur, le portage dans le fuseau du foyer.
