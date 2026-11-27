-- FGC validity: FOX games no longer count. They were added with `doc/migration scan parties fox.sql`, which put FOX in
-- both `fgc_validity_games` and `house_games`; only the first is undone here. FOX games keep earning house points.
--
-- The FGC rule the site states is "played on OGS or KGS", and FOX could not satisfy the rest of it either: fox-go-api
-- says nothing about ranked games, so that branch counted every FOX game as ranked (`1 AS ranked`).
--
-- One view, recreated as it was minus its FOX branch. Nothing else reads the view's shape, so the order against the
-- jar does not matter: apply it whenever. Re-runnable.
--
--   ssh -i app/src/main/resources/id_ed25519 root@<ssh.host> 'mysql --database=fg_dev'  < "doc/migration retrait fox validation fgc.sql"
--   ssh -i app/src/main/resources/id_ed25519 root@<ssh.host> 'mysql --database=fg_prod' < "doc/migration retrait fox validation fgc.sql"
--
-- ⚠ The counters do not move at once. `fgc_validity` holds what FgcService last counted, and it walks the players one
-- at a time, stalest first, every 15 seconds: a full pass takes 15 s x the number of players. The per-game `fgc` flag
-- on a profile reads the view directly and changes at once, so for that long a profile can show a counter that still
-- includes FOX games next to games that no longer carry the FGC tag.
--
-- Before applying to fg_prod, check its view still has the three branches this expects (the FOX one last):
--   SELECT VIEW_DEFINITION FROM information_schema.VIEWS WHERE TABLE_SCHEMA = 'fg_prod' AND TABLE_NAME = 'fgc_validity_games';
--
-- Verification, after:
--   SELECT COUNT(*) FROM fgc_validity_games WHERE gold_id LIKE 'FOX\_%';   -- 0
--
-- Rollback: re-run the `fgc_validity_games` statement of `doc/migration scan parties fox.sql`.

CREATE OR REPLACE ALGORITHM = UNDEFINED SQL SECURITY DEFINER VIEW `fgc_validity_games` AS
  SELECT `game`.`gold_id`,
  `black`.`discord_id` AS `black_discord_id`, `white`.`discord_id` AS `white_discord_id`,
  `game`.`ranked`
  FROM `ogs_games` AS `game`
  LEFT JOIN `ogs_user_info` AS `black` ON `game`.`black_id` = `black`.`ogs_id`
  LEFT JOIN `ogs_user_info` AS `white` ON `game`.`white_id` = `white`.`ogs_id`
  WHERE DATEDIFF(NOW(), `game`.`date`) <= 30
    AND `game`.`size` = 19
    AND `game`.`handicap` = 0
    AND `game`.`result` != 'unfinished'
    AND `game`.`komi` > 6 AND `game`.`komi` < 9
  UNION
  SELECT `game`.`gold_id`,
  `black`.`discord_id` AS `black_discord_id`, `white`.`discord_id` AS `white_discord_id`,
  `game`.`ranked`
  FROM `kgs_games` AS `game`
  LEFT JOIN `kgs_user_info` AS `black` ON `game`.`black_id` = `black`.`kgs_id`
  LEFT JOIN `kgs_user_info` AS `white` ON `game`.`white_id` = `white`.`kgs_id`
  WHERE DATEDIFF(NOW(), `game`.`date`) <= 30
    AND `game`.`size` = 19
    AND `game`.`handicap` = 0
    AND `game`.`result` != 'unfinished'
    AND `game`.`komi` > 6 AND `game`.`komi` < 9;
