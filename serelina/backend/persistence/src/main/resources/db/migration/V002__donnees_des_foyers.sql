-- B-102 · Les données d'un foyer : foyer, personnes, membres, invitations, fonctions, saisies,
-- médicaments, croissance, congélateur, préférences d'affichage.
-- Décidé dans docs/v1/base-de-donnees.md (« Données d'un foyer ») et audit-design.md (congélateur).
--
-- Règle de toutes ces tables : elles portent `household_id`, leur clé est la paire
-- (household_id, id), et toute référence vers une autre table du foyer passe par cette paire.
-- Une ligne ne peut donc jamais pointer vers la personne d'un autre foyer : la base le refuse.
-- La clé par paire permet aussi au client de choisir l'identifiant d'une saisie (PUT idempotent,
-- api.md) : un identifiant déjà pris dans un autre foyer ne gêne pas, et ne révèle rien.
-- La règle par ligne (chaque transaction ne voit que son foyer) est posée par V003.

-- Créer un foyer : l'app tire l'identifiant, déclare ce foyer, puis insère avec cet `id`.
-- Le DEFAULT ne sert jamais : la règle par ligne (V003) refuse un foyer qui n'est pas celui déclaré.
CREATE TABLE households (
    id              uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    -- Fuseau IANA (ex. Europe/London), vérifié par l'app : il coupe les journées.
    timezone        text        NOT NULL CHECK (length(timezone) BETWEEN 1 AND 64),
    night_start     time        NOT NULL DEFAULT '19:00',
    night_end       time        NOT NULL DEFAULT '07:00',
    -- Le congélateur, un seul interrupteur pour le foyer (décision de Thomas, 2026-12-14).
    freezer_enabled boolean     NOT NULL DEFAULT false,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);

-- Les enfants, et la fiche de chaque parent (ses contractions, médicaments, températures).
CREATE TABLE persons (
    household_id     uuid        NOT NULL REFERENCES households ON DELETE CASCADE,
    id               uuid        NOT NULL DEFAULT gen_random_uuid(),
    kind             text        NOT NULL CHECK (kind IN ('child', 'adult')),
    display_name     text        NOT NULL CHECK (length(display_name) BETWEEN 1 AND 100),
    sex              text        CHECK (sex IN ('female', 'male', 'unspecified')),
    -- Vide si l'enfant est « À venir ».
    birth_date       date,
    due_date         date,
    color            text        CHECK (length(color) <= 32),
    -- Courbes OMS choisies quand le sexe est « non précisé ».
    growth_reference text        CHECK (growth_reference IN ('female', 'male')),
    created_at       timestamptz NOT NULL DEFAULT now(),
    updated_at       timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id),
    CHECK (kind = 'child' OR (sex IS NULL AND growth_reference IS NULL))
);

CREATE TABLE memberships (
    household_id uuid        NOT NULL REFERENCES households ON DELETE CASCADE,
    account_id   uuid        NOT NULL REFERENCES accounts ON DELETE CASCADE,
    role         text        NOT NULL CHECK (role IN ('parent', 'caregiver')),
    -- La fiche de l'adulte dans ce foyer ; vide pour un aidant.
    person_id    uuid,
    joined_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, account_id),
    FOREIGN KEY (household_id, person_id) REFERENCES persons ON DELETE SET NULL (person_id),
    CHECK (role = 'parent' OR person_id IS NULL)
);
-- Un compte n'appartient qu'à un foyer en v1.0 (base-de-donnees.md, ajouts B-006).
CREATE UNIQUE INDEX memberships_one_household_per_account ON memberships (account_id);
-- Une fiche d'adulte n'appartient qu'à un membre.
CREATE UNIQUE INDEX memberships_person_key ON memberships (household_id, person_id) WHERE person_id IS NOT NULL;

-- Invitations par lien ou QR code : 7 jours, usage unique, annulables.
CREATE TABLE invitations (
    household_id uuid        NOT NULL REFERENCES households ON DELETE CASCADE,
    id           uuid        NOT NULL DEFAULT gen_random_uuid(),
    token_hash   text        NOT NULL UNIQUE CHECK (length(token_hash) <= 128),
    role         text        NOT NULL CHECK (role IN ('parent', 'caregiver')),
    entered_by   uuid        REFERENCES accounts ON DELETE SET NULL,
    expires_at   timestamptz NOT NULL,
    used_at      timestamptz,
    used_by      uuid        REFERENCES accounts ON DELETE SET NULL,
    revoked_at   timestamptz,
    created_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id)
);

-- Fonctions à la carte, par personne. Une fonction désactivée cache ses saisies sans les effacer.
-- Le congélateur n'en fait plus partie : c'est households.freezer_enabled.
CREATE TABLE person_features (
    household_id uuid        NOT NULL,
    person_id    uuid        NOT NULL,
    feature      text        NOT NULL CHECK (feature IN (
                                 'breastfeeding', 'bottle', 'diapers', 'sleep', 'night_and_naps', 'outings',
                                 'tummy_time', 'medication_temperature', 'growth', 'contractions')),
    enabled      boolean     NOT NULL,
    changed_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, person_id, feature),
    FOREIGN KEY (household_id, person_id) REFERENCES persons ON DELETE CASCADE
);

-- La fiche d'un médicament (planche 25 bis). Le retrait archive la fiche et garde l'historique.
-- « À la demande » : interval_minutes vide et daily faux. max_doses_per_24h vide : sans maximum.
CREATE TABLE medications (
    household_id      uuid          NOT NULL,
    id                uuid          NOT NULL DEFAULT gen_random_uuid(),
    person_id         uuid          NOT NULL,
    name              text          NOT NULL CHECK (length(name) BETWEEN 1 AND 100),
    -- Vide pour « Autre… ».
    preset_key        text          CHECK (length(preset_key) <= 64),
    dose_amount       numeric(10,3) CHECK (dose_amount > 0),
    dose_unit         text          CHECK (length(dose_unit) <= 20),
    interval_minutes  integer       CHECK (interval_minutes > 0),
    max_doses_per_24h integer       CHECK (max_doses_per_24h > 0),
    daily             boolean       NOT NULL DEFAULT false,
    archived_at       timestamptz,
    created_at        timestamptz   NOT NULL DEFAULT now(),
    updated_at        timestamptz   NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id),
    -- Pour qu'une prise ne vise qu'un médicament de la même personne (events, plus bas).
    UNIQUE (household_id, person_id, id),
    FOREIGN KEY (household_id, person_id) REFERENCES persons ON DELETE CASCADE
);

-- Toutes les saisies, une seule table (base-de-donnees.md explique pourquoi). Le contenu de
-- `details` est vérifié par type dans backend/domain ; la base garde ce qui ne doit jamais casser.
CREATE TABLE events (
    household_id  uuid        NOT NULL,
    -- Choisi par le client (PUT idempotent) : unique dans le foyer, pas dans toute la base.
    id            uuid        NOT NULL,
    person_id     uuid        NOT NULL,
    type          text        NOT NULL CHECK (type IN (
                                  'breastfeeding', 'bottle', 'diaper', 'sleep', 'outing', 'tummy_time',
                                  'medication', 'temperature', 'contraction')),
    started_at    timestamptz NOT NULL,
    -- Vide pendant un minuteur.
    ended_at      timestamptz,
    medication_id uuid,
    details       jsonb       NOT NULL DEFAULT '{}'::jsonb
                              CHECK (jsonb_typeof(details) = 'object' AND octet_length(details::text) <= 4096),
    -- Le compte qui a fait la saisie ; vide si le compte a été supprimé (« ancien membre »).
    entered_by    uuid        REFERENCES accounts ON DELETE SET NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id),
    FOREIGN KEY (household_id, person_id) REFERENCES persons ON DELETE CASCADE,
    -- Une prise vise un médicament de la même personne. Une fiche n'est jamais supprimée
    -- (elle est archivée), sauf avec sa personne, qui emporte aussi ses saisies.
    FOREIGN KEY (household_id, person_id, medication_id) REFERENCES medications (household_id, person_id, id),
    CHECK (ended_at IS NULL OR ended_at >= started_at),
    CHECK ((type = 'medication') = (medication_id IS NOT NULL))
);
-- Aujourd'hui, Journal, Tendances.
CREATE INDEX events_person_time_idx ON events (household_id, person_id, started_at DESC);
-- « Dernières fois », prochaine dose, côté suggéré.
CREATE INDEX events_person_type_time_idx ON events (household_id, person_id, type, started_at DESC);
-- Minuteurs en cours (deux au plus, règle vérifiée par le domaine).
CREATE INDEX events_running_idx ON events (household_id, person_id) WHERE ended_at IS NULL;
-- Pour vider entered_by vite quand un compte est supprimé.
CREATE INDEX events_entered_by_idx ON events (entered_by) WHERE entered_by IS NOT NULL;

-- Courbes OMS. Mesures en unités entières : grammes, millimètres.
CREATE TABLE growth_measurements (
    household_id          uuid        NOT NULL,
    id                    uuid        NOT NULL DEFAULT gen_random_uuid(),
    person_id             uuid        NOT NULL,
    measured_on           date        NOT NULL,
    weight_g              integer     CHECK (weight_g BETWEEN 1 AND 200000),
    length_mm             integer     CHECK (length_mm BETWEEN 1 AND 2500),
    head_circumference_mm integer     CHECK (head_circumference_mm BETWEEN 1 AND 1000),
    notes                 text        CHECK (length(notes) <= 500),
    entered_by            uuid        REFERENCES accounts ON DELETE SET NULL,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id),
    FOREIGN KEY (household_id, person_id) REFERENCES persons ON DELETE CASCADE,
    CHECK (weight_g IS NOT NULL OR length_mm IS NOT NULL OR head_circumference_mm IS NOT NULL)
);
CREATE INDEX growth_person_idx ON growth_measurements (household_id, person_id, measured_on);

-- Le congélateur, au niveau du foyer. « Périmée » est calculé à la lecture ; le statut `expired`
-- ne vient que des poches reprises de la 0.20. `discarded` = jetée, distincte de périmée.
CREATE TABLE freezer_bags (
    household_id uuid        NOT NULL REFERENCES households ON DELETE CASCADE,
    id           uuid        NOT NULL DEFAULT gen_random_uuid(),
    reference    integer     NOT NULL CHECK (reference > 0),
    quantity_ml  integer     NOT NULL CHECK (quantity_ml BETWEEN 1 AND 500),
    frozen_on    date        NOT NULL,
    expires_on   date        NOT NULL,
    status       text        NOT NULL DEFAULT 'frozen' CHECK (status IN ('frozen', 'used', 'expired', 'discarded')),
    status_at    timestamptz,
    notes        text        CHECK (length(notes) <= 500),
    entered_by   uuid        REFERENCES accounts ON DELETE SET NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, id),
    CHECK (expires_on >= frozen_on)
);
-- Un numéro est unique parmi les poches encore congelées du foyer.
CREATE UNIQUE INDEX freezer_bags_frozen_reference_key ON freezer_bags (household_id, reference) WHERE status = 'frozen';
-- « Poches qui périment ».
CREATE INDEX freezer_bags_status_expires_idx ON freezer_bags (household_id, status, expires_on);

-- Ce que chaque membre a choisi d'afficher. Seulement pour un foyer dont il est membre.
CREATE TABLE display_preferences (
    household_id          uuid        NOT NULL,
    account_id            uuid        NOT NULL,
    displayed_person_id   uuid,
    today_cards           jsonb       NOT NULL DEFAULT '{}'::jsonb CHECK (octet_length(today_cards::text) <= 8192),
    trends_cards          jsonb       NOT NULL DEFAULT '{}'::jsonb CHECK (octet_length(trends_cards::text) <= 8192),
    dismissed_suggestions jsonb       NOT NULL DEFAULT '[]'::jsonb CHECK (octet_length(dismissed_suggestions::text) <= 4096),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (household_id, account_id),
    FOREIGN KEY (household_id, account_id) REFERENCES memberships ON DELETE CASCADE,
    FOREIGN KEY (household_id, displayed_person_id) REFERENCES persons ON DELETE SET NULL (displayed_person_id)
);
