-- P-30 · La version des textes acceptés à l'inscription : accord santé, conditions, politique de confidentialité.
--
-- La date de l'accord (`health_consent_at`) ne disait pas quel texte avait été lu. La version est la date d'entrée en
-- vigueur des textes, envoyée par l'app. Vide : un compte créé avant la 0.38.0 (textes du 28 décembre 2026), ou
-- repris de la 0.20 (accord donné par écrit).
--
-- Compatible avec la version précédente de l'app (règle 3) : une colonne de plus, facultative.

ALTER TABLE accounts ADD COLUMN consent_version text CHECK (length(consent_version) BETWEEN 1 AND 20);
