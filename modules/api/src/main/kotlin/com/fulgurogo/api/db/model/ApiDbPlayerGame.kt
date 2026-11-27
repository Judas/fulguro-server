package com.fulgurogo.api.db.model

import com.fulgurogo.common.utilities.GenerateNoArgConstructor
import java.text.SimpleDateFormat
import java.util.*

/**
 * A row of [com.fulgurogo.api.db.ApiDatabaseAccessor.apiPlayerGamesFor]: one game, both sides, as stored. Every side
 * field past the platform name and rank is nullable, because the opponent may be nobody the server knows.
 */
@GenerateNoArgConstructor
data class ApiDbPlayerGame(
    val goldId: String,
    val platform: String,
    /** The game's id on OGS, null on the other platforms. */
    val ogsId: Int? = null,
    val date: Date,
    val result: String,
    val blackName: String,
    val blackRank: String,
    val blackDiscordId: String? = null,
    val blackDiscordName: String? = null,
    val blackDiscordAvatar: String? = null,
    val blackTierRank: Int? = null,
    val blackTierName: String? = null,
    val whiteName: String,
    val whiteRank: String,
    val whiteDiscordId: String? = null,
    val whiteDiscordName: String? = null,
    val whiteDiscordAvatar: String? = null,
    val whiteTierRank: Int? = null,
    val whiteTierName: String? = null,
    val fgc: Boolean = false,
    val housePoints: Int? = null
) {
    /** This game seen from [ownerId]'s side, which must be one of the two Discord ids. */
    fun toApiPlayerGame(ownerId: String, ogsWebsiteUrl: String): ApiPlayerGame {
        val ownerIsBlack = blackDiscordId == ownerId
        val gold = blackDiscordId != null && whiteDiscordId != null

        return ApiPlayerGame(
            goldId = goldId,
            date = SimpleDateFormat("d MMM").format(date),
            platform = platform,
            color = if (ownerIsBlack) "black" else "white",
            result = result,
            opponent = if (ownerIsBlack) white() else black(),
            gold = gold,
            fgc = fgc,
            // Mirrors the INNER JOINs of `api_games`: OGS or KGS, and both players with a Discord row and a tier.
            replayable = gold && platform != "FOX" &&
                    blackDiscordName != null && whiteDiscordName != null &&
                    blackTierName != null && whiteTierName != null,
            housePoints = housePoints,
            // Only OGS has a public page per game: KGS offers the raw SGF file at best, FOX nothing.
            link = ogsId?.let { "$ogsWebsiteUrl/game/$it" }
        )
    }

    private fun black() = ApiPlayerGameOpponent(
        blackName, blackRank, blackDiscordId, blackDiscordName, blackDiscordAvatar, blackTierRank, blackTierName
    )

    private fun white() = ApiPlayerGameOpponent(
        whiteName, whiteRank, whiteDiscordId, whiteDiscordName, whiteDiscordAvatar, whiteTierRank, whiteTierName
    )
}
