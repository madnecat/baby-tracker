-- B-114 · Les chiffres de l'administration, tous foyers confondus (docs/v1/base-de-donnees.md, « Fait en B-114 »).
--
-- La règle par ligne (V003) cache à l'app tout foyer qu'elle n'a pas déclaré. L'écran d'administration a
-- pourtant besoin de compter sur tous les foyers. Au lieu d'ouvrir les tables à l'app, une seule fonction
-- compte pour elle : elle s'exécute avec les droits du propriétaire (SECURITY DEFINER) et ne rend que des
-- nombres et des dates, jamais un prénom ni le contenu d'une saisie.
--
-- Le propriétaire est lui aussi soumis à la règle par ligne (FORCE). Les règles ci-dessous lui ouvrent la lecture
-- seulement quand il agit pour un autre compte (`session_user <> current_user`), donc à l'intérieur d'une fonction
-- SECURITY DEFINER : connecté lui-même (migrations), il ne voit toujours rien. L'app, elle, n'est jamais
-- serelina_owner (TO) : ses propres requêtes gardent la règle de V003.
--
-- Compatible avec la version précédente de l'app (règle 3) : rien d'existant ne change.

CREATE POLICY comptages_admin ON households  FOR SELECT TO serelina_owner USING (session_user <> current_user);
CREATE POLICY comptages_admin ON memberships FOR SELECT TO serelina_owner USING (session_user <> current_user);
CREATE POLICY comptages_admin ON persons     FOR SELECT TO serelina_owner USING (session_user <> current_user);
CREATE POLICY comptages_admin ON events      FOR SELECT TO serelina_owner USING (session_user <> current_user);

-- Une ligne par foyer. « Dernière activité » : la plus récente entre la création du foyer, la dernière saisie
-- écrite ou corrigée, et le dernier usage de l'app par un de ses membres (session encore ouverte).
CREATE FUNCTION admin_household_counts() RETURNS TABLE (
    household_id     uuid,
    created_at       timestamptz,
    members          integer,
    caregivers       integer,
    children         integer,
    entries          bigint,
    last_activity_at timestamptz
)
    LANGUAGE sql STABLE SECURITY DEFINER
    SET search_path = serelina, pg_temp
AS $$
    SELECT h.id,
           h.created_at,
           COALESCE(m.members, 0)::integer,
           COALESCE(m.caregivers, 0)::integer,
           COALESCE(p.children, 0)::integer,
           COALESCE(e.entries, 0),
           GREATEST(h.created_at, e.last_written_at, m.last_used_at)
      FROM households h
      LEFT JOIN (
            SELECT ms.household_id,
                   count(*) AS members,
                   count(*) FILTER (WHERE ms.role = 'caregiver') AS caregivers,
                   max(s.last_used_at) AS last_used_at
              FROM memberships ms
              LEFT JOIN (SELECT account_id, max(last_used_at) AS last_used_at FROM sessions GROUP BY account_id) s
                     ON s.account_id = ms.account_id
             GROUP BY ms.household_id
           ) m ON m.household_id = h.id
      LEFT JOIN (
            SELECT ps.household_id, count(*) AS children FROM persons ps WHERE ps.kind = 'child' GROUP BY ps.household_id
           ) p ON p.household_id = h.id
      LEFT JOIN (
            SELECT ev.household_id, count(*) AS entries, max(ev.updated_at) AS last_written_at FROM events ev GROUP BY ev.household_id
           ) e ON e.household_id = h.id
$$;

-- Une fonction est exécutable par tous par défaut : seulement par l'app ici.
REVOKE ALL ON FUNCTION admin_household_counts() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION admin_household_counts() TO serelina_app;
