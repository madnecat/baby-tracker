-- Comptes PostgreSQL de Serelina (docs/v1/base-de-donnees.md, « Sécurité du modèle », point 2).
--
-- Joué une seule fois, par le superutilisateur, sur une base « serelina » vide : en prod (B-116, par
-- une copie dans deploy/k3s/base/postgres/ que la CI compare à ce fichier), par docker compose en
-- local, et par Testcontainers dans les tests. Il ne contient aucun mot de passe : ils sont donnés à
-- l'exécution (ALTER ROLE … PASSWORD), fictifs en local et dans les tests.
--
--   serelina_owner  propriétaire des tables, utilisé seulement par les migrations (Flyway, B-102)
--   serelina_app    l'API : lit et écrit les données, ne touche pas à la structure,
--                   soumis aux règles par ligne (ni superutilisateur, ni BYPASSRLS)
--   serelina_backup la sauvegarde : lit tout (BYPASSRLS), écrit seulement dans backup_runs (B-102)

CREATE ROLE serelina_owner LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE ROLE serelina_app LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOBYPASSRLS;
CREATE ROLE serelina_backup LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE BYPASSRLS;

-- Personne d'autre que le propriétaire ne crée d'objets.
REVOKE ALL ON SCHEMA public FROM PUBLIC;
CREATE SCHEMA serelina AUTHORIZATION serelina_owner;
GRANT USAGE ON SCHEMA serelina TO serelina_app, serelina_backup;

-- Les tables que le propriétaire créera : l'app lit et écrit, la sauvegarde lit.
ALTER DEFAULT PRIVILEGES FOR ROLE serelina_owner IN SCHEMA serelina
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO serelina_app;
ALTER DEFAULT PRIVILEGES FOR ROLE serelina_owner IN SCHEMA serelina
    GRANT USAGE, SELECT ON SEQUENCES TO serelina_app;
ALTER DEFAULT PRIVILEGES FOR ROLE serelina_owner IN SCHEMA serelina
    GRANT SELECT ON TABLES TO serelina_backup;
-- pg_dump lit aussi la valeur des séquences : sans ce droit, la sauvegarde échouerait le jour où une
-- migration en ajoute une (B-116).
ALTER DEFAULT PRIVILEGES FOR ROLE serelina_owner IN SCHEMA serelina
    GRANT SELECT ON SEQUENCES TO serelina_backup;

ALTER ROLE serelina_owner SET search_path = serelina;
ALTER ROLE serelina_app SET search_path = serelina;
ALTER ROLE serelina_backup SET search_path = serelina;
