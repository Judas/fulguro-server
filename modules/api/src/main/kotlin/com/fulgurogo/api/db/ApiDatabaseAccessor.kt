package com.fulgurogo.api.db

import com.fulgurogo.api.db.model.*
import com.fulgurogo.common.config.Config
import com.fulgurogo.common.db.DatabaseAccessor
import com.fulgurogo.common.db.query
import com.fulgurogo.common.utilities.DATE_ZONE
import com.fulgurogo.common.utilities.toDate
import java.time.ZonedDateTime

object ApiDatabaseAccessor {
    private const val PLAYERS_VIEW = "api_players"
    private const val GAMES_VIEW = "api_games"

    fun apiPlayers(): List<ApiPlayer> = DatabaseAccessor.withDao { connection ->
        val query = "SELECT * FROM $PLAYERS_VIEW WHERE rating > 0 ORDER by rating DESC"
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .executeAndFetch(ApiDbPlayer::class.java)
            ?.map { it.toApiPlayer() }
            ?: listOf()
    }

    fun apiPlayer(discordId: String): ApiPlayer? = DatabaseAccessor.withDao { connection ->
        val query = "SELECT * FROM $PLAYERS_VIEW WHERE discord_id = :discordId"
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .addParameter("discordId", discordId)
            .executeAndFetchFirst(ApiDbPlayer::class.java)
            ?.toApiPlayer()
    }

    fun recentGames(): List<ApiGame> = DatabaseAccessor.withDao { connection ->
        val query = "SELECT * FROM $GAMES_VIEW ORDER BY date DESC LIMIT 20"
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .executeAndFetch(ApiDbGame::class.java)
            ?.map { it.toApiGame() }
            ?: listOf()
    }

    fun apiGamesFor(discordId: String): List<ApiGame> = DatabaseAccessor.withDao { connection ->
        val query = "SELECT * FROM $GAMES_VIEW " +
                " WHERE black_discord_id = :discordId OR white_discord_id = :discordId " +
                " ORDER BY date DESC"
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .addParameter("discordId", discordId)
            .executeAndFetch(ApiDbGame::class.java)
            ?.map { it.toApiGame() }
            ?: listOf()
    }

    /**
     * Every finished game the server stores for [discordId], GOLD or not, the most recent first.
     *
     * Not `api_games`: that view INNER JOINs both sides to a rated member, so a game against an outsider never reaches
     * it, and it leaves FOX out. This is the same three-platform union as `house_games` and `fgc_validity_games`, LEFT
     * JOINed so an unknown opponent comes back with null Discord fields and only the name and rank the game row holds.
     * KGS has no separate name column: its id is the username.
     *
     * The FGC flag joins the view rather than repeating its filters, so the profile cannot disagree with the counters.
     * No LIMIT: `CleanService` keeps 32 days of games, which is the bound.
     *
     * [ogsWebsiteUrl] builds the `link` of an OGS game; a parameter so the mapping stays testable without a config file.
     */
    fun apiPlayerGamesFor(
        discordId: String,
        ogsWebsiteUrl: String = Config.get("ogs.website.url")
    ): List<ApiPlayerGame> = DatabaseAccessor.withDao { connection ->
        val query = """
            SELECT g.*,
              bd.discord_name AS black_discord_name, bd.discord_avatar AS black_discord_avatar,
              br.tier_rank AS black_tier_rank, bt.name AS black_tier_name,
              wd.discord_name AS white_discord_name, wd.discord_avatar AS white_discord_avatar,
              wr.tier_rank AS white_tier_rank, wt.name AS white_tier_name,
              (v.gold_id IS NOT NULL AND v.ranked = 1) AS fgc,
              hp.total AS house_points
            FROM (
              SELECT 'OGS' AS platform, game.gold_id, game.id AS ogs_id, game.date, game.result,
                game.black_name, game.black_rank, game.white_name, game.white_rank,
                b.discord_id AS black_discord_id, w.discord_id AS white_discord_id
              FROM ogs_games AS game
              LEFT JOIN ogs_user_info AS b ON game.black_id = b.ogs_id
              LEFT JOIN ogs_user_info AS w ON game.white_id = w.ogs_id
              WHERE game.result != 'unfinished' AND (b.discord_id = :discordId OR w.discord_id = :discordId)
              UNION ALL
              SELECT 'KGS' AS platform, game.gold_id, NULL AS ogs_id, game.date, game.result,
                game.black_id AS black_name, game.black_rank, game.white_id AS white_name, game.white_rank,
                b.discord_id AS black_discord_id, w.discord_id AS white_discord_id
              FROM kgs_games AS game
              LEFT JOIN kgs_user_info AS b ON game.black_id = b.kgs_id
              LEFT JOIN kgs_user_info AS w ON game.white_id = w.kgs_id
              WHERE game.result != 'unfinished' AND (b.discord_id = :discordId OR w.discord_id = :discordId)
              UNION ALL
              SELECT 'FOX' AS platform, game.gold_id, NULL AS ogs_id, game.date, game.result,
                game.black_name, game.black_rank, game.white_name, game.white_rank,
                b.discord_id AS black_discord_id, w.discord_id AS white_discord_id
              FROM fox_games AS game
              LEFT JOIN fox_user_info AS b ON game.black_id = b.fox_id
              LEFT JOIN fox_user_info AS w ON game.white_id = w.fox_id
              WHERE game.result != 'unfinished' AND (b.discord_id = :discordId OR w.discord_id = :discordId)
            ) AS g
            LEFT JOIN discord_user_info AS bd ON bd.discord_id = g.black_discord_id
            LEFT JOIN gold_ratings AS br ON br.discord_id = g.black_discord_id
            LEFT JOIN gold_tiers AS bt ON bt.`rank` = br.tier_rank
            LEFT JOIN discord_user_info AS wd ON wd.discord_id = g.white_discord_id
            LEFT JOIN gold_ratings AS wr ON wr.discord_id = g.white_discord_id
            LEFT JOIN gold_tiers AS wt ON wt.`rank` = wr.tier_rank
            LEFT JOIN fgc_validity_games AS v ON v.gold_id = g.gold_id
            LEFT JOIN house_points AS hp ON hp.gold_id = g.gold_id AND hp.discord_id = :discordId
            ORDER BY g.date DESC
        """.trimIndent()
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .addParameter("discordId", discordId)
            .executeAndFetch(ApiDbPlayerGame::class.java)
            ?.map { it.toApiPlayerGame(discordId, ogsWebsiteUrl) }
            ?: listOf()
    }

    fun apiGame(goldId: String): ApiGame? = DatabaseAccessor.withDao { connection ->
        val query = "SELECT * FROM $GAMES_VIEW WHERE gold_id = :goldId LIMIT 1"
        connection
            .query(query)
            .throwOnMappingFailure(false)
            .addParameter("goldId", goldId)
            .executeAndFetchFirst(ApiDbGame::class.java)
            ?.toApiGame()
    }

    /**
     * The members behind [ogsIds], keyed by OGS id. An id nobody linked is simply absent.
     *
     * LEFT JOINs on the rating, unlike `api_games`: a member who just linked is in a live game before GoldService has
     * rated them, and dropping them would drop the game.
     */
    fun ogsMembers(ogsIds: Collection<Int>): Map<Int, ApiOgsMember> {
        // `IN ()` is a syntax error in MySQL, and no live game is a normal answer
        if (ogsIds.isEmpty()) return mapOf()

        return DatabaseAccessor.withDao { connection ->
            val query = "SELECT ogs.ogs_id, discord.discord_id, discord.discord_name, discord.discord_avatar, " +
                    " gold.rating, gold.tier_rank, tier.name AS tier_name " +
                    " FROM ogs_user_info AS ogs " +
                    " INNER JOIN discord_user_info AS discord ON ogs.discord_id = discord.discord_id " +
                    " LEFT JOIN gold_ratings AS gold ON discord.discord_id = gold.discord_id " +
                    " LEFT JOIN gold_tiers AS tier ON gold.tier_rank = tier.rank " +
                    " WHERE ogs.ogs_id IN (:ogsIds)"
            connection
                .query(query)
                .throwOnMappingFailure(false)
                .addParameter("ogsIds", ogsIds.toList())
                .executeAndFetch(ApiOgsMember::class.java)
                ?.associateBy { it.ogsId }
                ?: mapOf()
        }
    }

    fun saveAuthCredentials(goldId: String, authCredentials: AuthRequestResponse) {
        DatabaseAccessor.withDao { connection ->
            val query =
                "INSERT INTO auth_credentials(gold_id, access_token, token_type, refresh_token, expiration_date) " +
                        " VALUES (:gold_id, :access_token, :token_type, :refresh_token, :expiration_date) " +
                        " ON DUPLICATE KEY UPDATE " +
                        " access_token=VALUES(access_token), " +
                        " token_type=VALUES(token_type), " +
                        " refresh_token=VALUES(refresh_token), " +
                        " expiration_date=VALUES(expiration_date)"
            connection
                .query(query)
                .addParameter("gold_id", goldId)
                .addParameter("access_token", authCredentials.access_token)
                .addParameter("token_type", authCredentials.token_type)
                .addParameter("refresh_token", authCredentials.refresh_token)
                .addParameter(
                    "expiration_date",
                    ZonedDateTime.now(DATE_ZONE).plusSeconds(authCredentials.expires_in).toDate()
                )
                .executeUpdate()
        }
    }

    fun getAuthCredentials(goldId: String): AuthCredentials? = DatabaseAccessor.withDao { connection ->
        val query = " SELECT * FROM auth_credentials WHERE gold_id = :goldId"
        connection
            .query(query)
            .addParameter("goldId", goldId)
            .throwOnMappingFailure(false)
            .executeAndFetchFirst(AuthCredentials::class.java)
    }
}
