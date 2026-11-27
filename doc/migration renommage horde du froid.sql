-- Houses: "Fils du Froid" becomes "Horde du Froid". Slug, name and RP paragraph, on house 1 only.
--
-- The slug is the house's only stable machine name, so it moves too, and three things key on it:
--
--   * The website builds crest paths from it (`/crests/HORDE_DU_FROID.svg`) and its quiz and display order name it.
--     The site no longer ships `FILS_DU_FROID.svg`, and a join POST with the new slug is a 400 until this has run.
--   * `house.role.<slug lowercased>` and `house.emoji.<slug lowercased>` in config.properties. The keys are now
--     `house.role.horde_du_froid` and `house.emoji.horde_du_froid`; a jar built with the old keys finds no role and
--     no emoji for the house once this has run, and falls back to no role and the generic :homes:.
--   * Nothing else: members, points, adjustments and league rows all reference `houses.id`, which does not change.
--
-- So this, the jar with the renamed config keys, and the website release go out TOGETHER. Run the SQL right before
-- restarting the jar and merging the site; the gap is a few minutes of broken crests and refused joins on that house.
--
-- Discord itself is outside this file: rename the role and the emoji (to `Horde_du_Froid_emoji`) in both guilds. The
-- role is referenced by id, so a role left unrenamed still works, it just shows the old name on Discord.
--
-- Apply on `fg_dev` first, then on `fg_prod`. Idempotent: the WHERE matches by id, and re-running writes the same
-- values.
--
--   ssh -i app/src/main/resources/id_ed25519 root@<ssh.host> 'mysql --database=fg_dev' < "doc/migration renommage horde du froid.sql"
--
-- Rollback: the same UPDATE back to 'FILS_DU_FROID' and 'Fils du Froid', with the two REPLACE pairs swapped.

UPDATE `houses`
SET `slug`        = 'HORDE_DU_FROID',
    `name`        = 'Horde du Froid',
    -- REPLACE rather than the whole paragraph: the live text may have been touched by hand since `migration
    -- maisons.sql`, and only the name should change here. The plural "des Fils" becomes "de la Horde".
    `description` = REPLACE(REPLACE(`description`,
                        'les membres des Fils du Froid', 'les membres de la Horde du Froid'),
                        'Fils du Froid', 'Horde du Froid')
WHERE `id` = 1;

SELECT `id`, `slug`, `name`, LEFT(`description`, 70) AS `description` FROM `houses` ORDER BY `id`;
