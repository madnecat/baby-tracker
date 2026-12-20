-- B-106 · Un enfant « à venir » peut ne pas avoir encore de prénom (docs/v1/api.md, `POST …/persons` ;
-- écran H7.4 bis : « Prénom (facultatif si à venir) »).
--
-- `persons.display_name` devient facultatif, mais seulement pour un enfant sans date de naissance :
-- une fiche adulte et un enfant né ont toujours un prénom. Et un enfant a toujours une date, de
-- naissance ou prévue.
--
-- Compatible avec la version précédente de l'app (règle 3) : elle n'écrit jamais de prénom vide, et
-- aucune ligne existante ne change. Seul un retour arrière vers la 0.6.0 APRÈS qu'un enfant à venir
-- sans prénom a été créé gênerait cette version (elle lit le prénom comme obligatoire) : à savoir
-- avant un `rollback.sh` (operations.md).
ALTER TABLE persons ALTER COLUMN display_name DROP NOT NULL;

ALTER TABLE persons
    ADD CONSTRAINT persons_display_name_required
        CHECK (display_name IS NOT NULL OR (kind = 'child' AND birth_date IS NULL));

ALTER TABLE persons
    ADD CONSTRAINT persons_child_has_a_date
        CHECK (kind = 'adult' OR birth_date IS NOT NULL OR due_date IS NOT NULL);
