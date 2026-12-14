# Schémas figés (test d'upgrade)

À chaque version publiée de la v1.0, on fige ici la structure de la base (docs/v1/tests.md, « 3 · Migrations ») :

- `v1_0_0.schema.sql` : `pg_dump --schema-only --no-owner` d'une base à jour, **sans aucune donnée** ;
- `v1_0_0.data.sql` : un script qui y insère des données **fictives** (prénoms de la liste des tests, adresses en `@example.test`).

`MigrationFilesTest` charge chaque paire dans une base vide, joue les migrations suivantes et vérifie que rien n'est perdu.
Le premier schéma figé sera celui de la v1.0 à sa sortie : d'ici là, ce dossier est vide.
