-- B-110 · Qui a décongelé ou jeté une poche (docs/v1/api.md, « Congélateur »).
--
-- Décision de Thomas du 2026-12-21 : l'aidant décongèle une poche pour un biberon, et ne peut annuler que
-- SA décongélation (une erreur de clic) ; le reste du stock est aux parents. Il faut donc savoir qui a
-- décongelé : `status_by`, rempli avec `status_at`, vidé quand la poche revient au congélateur.
--
-- Compatible avec la version précédente de l'app (règle 3) : une colonne facultative de plus, qu'elle
-- n'écrit ni ne lit. Les poches reprises de la 0.20 n'en ont pas (seul un parent annule alors).
ALTER TABLE freezer_bags ADD COLUMN status_by uuid REFERENCES accounts ON DELETE SET NULL;
