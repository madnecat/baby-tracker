-- B-102 · Le niveau central : comptes, sessions, liens envoyés par e-mail, administration.
-- Décidé dans docs/v1/base-de-donnees.md (« Niveau central », « Sécurité du modèle »).
--
-- Règles de toutes les migrations (base-de-donnees.md, « Migrations ») :
--   - un fichier n'est jamais modifié après le merge : on corrige par une nouvelle migration ;
--   - elle reste compatible avec la version précédente de l'app (on ajoute d'abord, on supprime plus tard) ;
--   - jouée par Flyway avec le compte propriétaire serelina_owner, dans une transaction.
--
-- Conventions : identifiants UUID v4 (gen_random_uuid), instants en timestamptz (UTC), textes bornés
-- en longueur (un client ne remplit pas le disque, point 8), valeurs fermées vérifiées par CHECK.

-- L'historique de Flyway : l'app et la sauvegarde le lisent (version du schéma pour /health/ready),
-- seul le propriétaire l'écrit.
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON flyway_schema_history FROM serelina_app;

CREATE TABLE accounts (
    id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    email             text        NOT NULL CHECK (length(email) BETWEEN 3 AND 254),
    -- Vide tant que l'adresse n'est pas confirmée.
    email_verified_at timestamptz,
    -- Argon2id, ou bcrypt repris de la 0.20 (converti à la connexion suivante).
    password_hash     text        NOT NULL CHECK (length(password_hash) <= 255),
    display_name      text        NOT NULL CHECK (length(display_name) BETWEEN 1 AND 100),
    language          text        NOT NULL DEFAULT 'en' CHECK (language IN ('fr', 'en')),
    units             text        NOT NULL DEFAULT 'metric' CHECK (units IN ('metric', 'imperial')),
    -- Vide = suivre le réglage du téléphone.
    theme             text        CHECK (theme IN ('light', 'dark')),
    -- Vide = pas de consentement en cours : l'accès aux données du foyer est bloqué.
    health_consent_at timestamptz,
    blocked_at        timestamptz,
    created_at        timestamptz NOT NULL DEFAULT now(),
    updated_at        timestamptz NOT NULL DEFAULT now()
);
-- Une adresse par compte, sans tenir compte des majuscules.
CREATE UNIQUE INDEX accounts_email_key ON accounts (lower(email));

CREATE TABLE sessions (
    -- Seul le hachage (SHA-256) du jeton est stocké, jamais le jeton.
    token_hash   text        PRIMARY KEY CHECK (length(token_hash) <= 128),
    account_id   uuid        NOT NULL REFERENCES accounts ON DELETE CASCADE,
    created_at   timestamptz NOT NULL DEFAULT now(),
    last_used_at timestamptz NOT NULL DEFAULT now(),
    expires_at   timestamptz NOT NULL
);
CREATE INDEX sessions_account_idx ON sessions (account_id);
CREATE INDEX sessions_expires_idx ON sessions (expires_at);

-- Confirmation d'adresse et mot de passe oublié. Usage unique, garanti par la requête qui le consomme
-- (UPDATE … WHERE used_at IS NULL AND expires_at > now() : point 9 de « Sécurité du modèle »).
CREATE TABLE email_tokens (
    token_hash text        PRIMARY KEY CHECK (length(token_hash) <= 128),
    account_id uuid        NOT NULL REFERENCES accounts ON DELETE CASCADE,
    purpose    text        NOT NULL CHECK (purpose IN ('verify_email', 'reset_password')),
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX email_tokens_account_idx ON email_tokens (account_id);
CREATE INDEX email_tokens_expires_idx ON email_tokens (expires_at);

-- Limitation des tentatives de connexion. `key` est un HMAC (clé secrète du serveur) de l'adresse IP
-- ou de l'e-mail, jamais la valeur elle-même. Purgée après 24 heures.
CREATE TABLE login_attempts (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    key          text        NOT NULL CHECK (length(key) <= 128),
    attempted_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX login_attempts_key_idx ON login_attempts (key, attempted_at);
CREATE INDEX login_attempts_attempted_idx ON login_attempts (attempted_at);

-- Les administrateurs, hors de `accounts` : l'API ne sait pas écrire ici (droits plus bas).
-- La table se remplit à la main, sur le serveur, avec le compte propriétaire.
CREATE TABLE admins (
    account_id uuid        PRIMARY KEY REFERENCES accounts ON DELETE CASCADE,
    granted_at timestamptz NOT NULL DEFAULT now()
);
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON admins FROM serelina_app;

-- L'annonce de l'administration, un texte par langue : {"fr": "…", "en": "…"}.
CREATE TABLE announcements (
    id               uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    text_by_language jsonb       NOT NULL CHECK (jsonb_typeof(text_by_language) = 'object' AND octet_length(text_by_language::text) <= 4096),
    active_from      timestamptz NOT NULL,
    active_until     timestamptz,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CHECK (active_until IS NULL OR active_until > active_from)
);

-- Le « Journal des actions » de l'administration (42.5). Ni e-mail ni texte libre.
-- Pas de clé étrangère vers le compte visé : la ligne reste après sa suppression.
CREATE TABLE admin_actions (
    id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    admin_account_id  uuid        REFERENCES accounts ON DELETE SET NULL,
    action            text        NOT NULL CHECK (action IN ('block', 'unblock', 'delete')),
    target_account_id uuid        NOT NULL,
    reason            text        CHECK (reason IN ('abus', 'demande_rgpd', 'autre')),
    created_at        timestamptz NOT NULL DEFAULT now(),
    CHECK ((action = 'unblock') = (reason IS NULL))
);
-- Un journal ne se réécrit pas : l'app ajoute des lignes, sans les modifier ni les effacer.
REVOKE UPDATE, DELETE, TRUNCATE ON admin_actions FROM serelina_app;

-- L'état des sauvegardes (écran « Serveur », 42.4). Écrite par le compte de sauvegarde seulement.
CREATE TABLE backup_runs (
    id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    kind              text        NOT NULL CHECK (kind IN ('nightly', 'pre_migration')),
    started_at        timestamptz NOT NULL,
    finished_at       timestamptz NOT NULL,
    status            text        NOT NULL CHECK (status IN ('ok', 'failed')),
    size_bytes        bigint      CHECK (size_bytes >= 0),
    disk_free_percent smallint    CHECK (disk_free_percent BETWEEN 0 AND 100),
    CHECK (finished_at >= started_at)
);
REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON backup_runs FROM serelina_app;
GRANT INSERT ON backup_runs TO serelina_backup;
