-- B-105 · L'invitation reçue avant d'avoir un compte (docs/v1/api.md, `POST /auth/signup` et `verify-email`).
--
-- Une personne invitée crée son compte depuis l'écran « Invitation reçue » (H7.8) : l'inscription
-- envoie le lien de l'invitation, et c'est la confirmation de l'adresse qui l'utilise (elle rejoint alors
-- le foyer qui l'invite au lieu d'en créer un). Entre les deux, le compte garde le hachage du lien
-- (jamais le lien lui-même, comme `invitations.token_hash`). Effacé dès qu'il a servi.
--
-- Compatible avec la version précédente de l'app (règle 3) : une colonne de plus, vide par défaut.
ALTER TABLE accounts
    ADD COLUMN pending_invitation_hash text CHECK (length(pending_invitation_hash) <= 128);
