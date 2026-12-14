-- B-102 · La seconde barrière entre les foyers : une règle par ligne (row-level security).
-- Décidé dans docs/v1/base-de-donnees.md (« Isolation des foyers », « Sécurité du modèle », points 1 et 2).
--
-- Chaque transaction de l'app déclare son foyer avec
--     SELECT set_config('serelina.household_id', '<uuid>', true)   -- true = SET LOCAL
-- et ne voit alors que les lignes de ce foyer. Le réglage disparaît à la fin de la transaction :
-- une connexion rendue au pool ne garde jamais le foyer d'un autre parent.
-- Sans foyer déclaré, une table d'un foyer paraît vide (et non pas pleine).
--
-- Deux exceptions, pour trouver son foyer avant de le connaître :
--   - `serelina.account_id` : un compte voit sa propre adhésion (memberships), donc son foyer ;
--   - `serelina.invitation_token_hash` : qui a le lien d'une invitation voit cette invitation.
-- FORCE : même le propriétaire des tables y est soumis. Seul le compte de sauvegarde (BYPASSRLS)
-- lit tous les foyers, en lecture seule.

-- Le foyer déclaré par la transaction, ou NULL. `true` : pas d'erreur s'il n'a jamais été déclaré ;
-- NULLIF : après une transaction, le réglage revient à '' sur la même connexion.
CREATE FUNCTION current_household_id() RETURNS uuid
    LANGUAGE sql STABLE PARALLEL SAFE
    RETURN NULLIF(current_setting('serelina.household_id', true), '')::uuid;

CREATE FUNCTION current_account_id() RETURNS uuid
    LANGUAGE sql STABLE PARALLEL SAFE
    RETURN NULLIF(current_setting('serelina.account_id', true), '')::uuid;

CREATE FUNCTION current_invitation_token_hash() RETURNS text
    LANGUAGE sql STABLE PARALLEL SAFE
    RETURN NULLIF(current_setting('serelina.invitation_token_hash', true), '');

-- Le foyer lui-même.
ALTER TABLE households ENABLE ROW LEVEL SECURITY;
ALTER TABLE households FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON households
    USING (id = current_household_id())
    WITH CHECK (id = current_household_id());

-- Les tables dont toutes les lignes appartiennent à un foyer : même règle partout.
ALTER TABLE persons ENABLE ROW LEVEL SECURITY;
ALTER TABLE persons FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON persons
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE person_features ENABLE ROW LEVEL SECURITY;
ALTER TABLE person_features FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON person_features
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE medications ENABLE ROW LEVEL SECURITY;
ALTER TABLE medications FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON medications
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE events ENABLE ROW LEVEL SECURITY;
ALTER TABLE events FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON events
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE growth_measurements ENABLE ROW LEVEL SECURITY;
ALTER TABLE growth_measurements FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON growth_measurements
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE freezer_bags ENABLE ROW LEVEL SECURITY;
ALTER TABLE freezer_bags FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON freezer_bags
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

ALTER TABLE display_preferences ENABLE ROW LEVEL SECURITY;
ALTER TABLE display_preferences FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON display_preferences
    USING (household_id = current_household_id())
    WITH CHECK (household_id = current_household_id());

-- Les adhésions : celles du foyer déclaré, plus la sienne (pour trouver son foyer à la connexion).
-- On n'écrit que dans le foyer déclaré.
ALTER TABLE memberships ENABLE ROW LEVEL SECURITY;
ALTER TABLE memberships FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON memberships
    USING (household_id = current_household_id() OR account_id = current_account_id())
    WITH CHECK (household_id = current_household_id());

-- Les invitations : celles du foyer déclaré, plus celle dont on tient le lien (pour l'accepter).
ALTER TABLE invitations ENABLE ROW LEVEL SECURITY;
ALTER TABLE invitations FORCE ROW LEVEL SECURITY;
CREATE POLICY household_isolation ON invitations
    USING (household_id = current_household_id() OR token_hash = current_invitation_token_hash())
    WITH CHECK (household_id = current_household_id());
