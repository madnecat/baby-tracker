# Schémas figés (test d'upgrade)

À chaque version publiée de la v1.0, on fige ici la structure de la base (docs/v1/tests.md, « 3 · Migrations ») :

- `v1_0_0.schema.sql` : la structure d'une base à jour, **sans aucune donnée des familles** :
  - `pg_dump --schema-only` **en gardant les propriétaires** (pas de `--no-owner`) : sinon les tables n'appartiennent pas à `serelina_owner`, et les migrations suivantes ne peuvent pas les modifier ;
  - suivi de `pg_dump --data-only -t serelina.flyway_schema_history` : sans ces lignes, Flyway croirait qu'aucune migration n'a été jouée et rejouerait `V001` ;
- `v1_0_0.data.sql` : un script qui y insère des données **fictives** (prénoms de la liste des tests, adresses en `@example.test`).

`MigrationFilesTest` charge chaque paire dans une base vide, joue les migrations suivantes et vérifie que rien n'est perdu.
Le premier schéma figé sera celui de la v1.0 à sa sortie : d'ici là, ce dossier est vide.
