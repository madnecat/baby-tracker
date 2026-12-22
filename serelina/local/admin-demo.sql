-- Un compte administrateur fictif, pour la base locale seulement (B-114). À lancer une fois, depuis serelina/ :
--   docker compose exec -T db psql -U postgres -d serelina < local/admin-demo.sql
-- Adresse admin.demo@example.test, mot de passe « serelina-demo-2026 » (celui du foyer de démo).
-- L'API ne sait pas écrire dans `admins` : en prod, c'est deploy/k3s/scripts/admin.sh qui le fait.
\set ON_ERROR_STOP on
SET search_path = serelina;

-- Garde-fou : ce mot de passe est public. Une base qui a déjà été sauvegardée n'est pas une base locale.
DO $$ BEGIN
    IF EXISTS (SELECT 1 FROM backup_runs) THEN
        RAISE EXCEPTION 'cette base a des sauvegardes : ce n''est pas une base locale, rien n''est créé';
    END IF;
END $$;

INSERT INTO accounts (email, email_verified_at, password_hash, display_name, language, health_consent_at)
SELECT 'admin.demo@example.test', now(),
       '$argon2id$v=19$m=19456,t=2,p=1$WCXLt8+Uli72RkRaqi5lOA$XX0+O/IVIKSjeuzhLzLxstaG+aqLkdyqF2acehee7Y0',
       'Admin', 'fr', now()
WHERE NOT EXISTS (SELECT 1 FROM accounts WHERE email = 'admin.demo@example.test');

INSERT INTO admins (account_id)
SELECT id FROM accounts WHERE email = 'admin.demo@example.test'
ON CONFLICT DO NOTHING;
