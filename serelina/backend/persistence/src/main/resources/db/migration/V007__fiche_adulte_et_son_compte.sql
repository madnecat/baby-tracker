-- B-113 · À quel compte est une fiche adulte (docs/v1/api.md, `POST /me/delete`).
--
-- Décision de Thomas du 2026-12-21 : supprimer son compte efface TOUTES ses fiches adultes (contractions,
-- médicaments, températures), aussi celles restées dans un foyer quitté ou d'avant un passage par le rôle
-- d'aidant. `memberships.person_id` ne donne que la fiche actuelle : `persons.account_id` garde le lien pour
-- toujours, et la clé étrangère efface les fiches avec le compte, dans tous les foyers.
--
-- Compatible avec la version précédente de l'app (règle 3) : une colonne facultative de plus, qu'elle n'écrit
-- ni ne lit (une fiche créée par elle après cette migration n'a pas de compte).
ALTER TABLE persons ADD COLUMN account_id uuid REFERENCES accounts ON DELETE CASCADE;

ALTER TABLE persons
    ADD CONSTRAINT persons_account_only_for_adults CHECK (account_id IS NULL OR kind = 'adult');

-- Les fiches existantes : seul le lien actuel est connu. La règle par ligne vaut aussi pour le propriétaire
-- (FORCE) : elle est levée pour lui le temps de cette transaction, puis remise.
ALTER TABLE persons NO FORCE ROW LEVEL SECURITY;
ALTER TABLE memberships NO FORCE ROW LEVEL SECURITY;
UPDATE persons p SET account_id = m.account_id
  FROM memberships m
 WHERE m.household_id = p.household_id AND m.person_id = p.id;
ALTER TABLE persons FORCE ROW LEVEL SECURITY;
ALTER TABLE memberships FORCE ROW LEVEL SECURITY;

-- Supprimer un compte cherche ses lignes dans ces tables, tous foyers confondus : un index pour chacune.
CREATE INDEX persons_account_idx ON persons (account_id) WHERE account_id IS NOT NULL;
CREATE INDEX growth_measurements_entered_by_idx ON growth_measurements (entered_by);
CREATE INDEX freezer_bags_entered_by_idx ON freezer_bags (entered_by);
CREATE INDEX freezer_bags_status_by_idx ON freezer_bags (status_by) WHERE status_by IS NOT NULL;
CREATE INDEX invitations_entered_by_idx ON invitations (entered_by);
CREATE INDEX invitations_used_by_idx ON invitations (used_by) WHERE used_by IS NOT NULL;
