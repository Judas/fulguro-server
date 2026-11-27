package com.fulgurogo.api.db.model

/**
 * One game of a player's profile, told from that player's side: [color] is theirs and [opponent] is the other one.
 *
 * Unlike [ApiGame], this covers **every** finished game the server stores for the player, GOLD or not. An opponent
 * outside the community has no Discord identity and no tier, only what the platform recorded on the game row: [name]
 * and [rank] on [ApiPlayerGameOpponent].
 *
 * - [gold]: both sides are linked members. The same test as `FgcService`, both Discord ids present.
 * - [fgc]: the game counts towards the player's `totalRankedGames`, i.e. it is in `fgc_validity_games` and ranked.
 *   That view holds the rules (19x19, no handicap, komi, 30 days), so the flag reads it rather than copying them.
 * - [replayable]: the game is one `api_games` serves, so `/game/{goldId}` can show it. Not the same as [gold]: that view
 *   covers OGS and KGS only, and needs both players rated.
 * - [housePoints]: `house_points.total` for this player and this game, null when it was never scored. Already scaled
 *   by the board size; adjustments are not per game and are not in it.
 * - [link]: the game's page on OGS, null on KGS and FOX, which have none. Set on every OGS game, GOLD or not: the site
 *   decides whether its own replay page comes first.
 */
data class ApiPlayerGame(
    val goldId: String,
    val date: String,
    val platform: String,
    val color: String,
    val result: String,
    val opponent: ApiPlayerGameOpponent,
    val gold: Boolean,
    val fgc: Boolean,
    val replayable: Boolean,
    val housePoints: Int?,
    val link: String?
)

/**
 * The other side of an [ApiPlayerGame]. The Discord fields and the tier are null for someone outside the community.
 *
 * [crest] is the house the opponent is in **today**, not the one they played for: the badge the players list shows,
 * composed by the profile handler. Null outside the community and for a member in no house.
 */
data class ApiPlayerGameOpponent(
    val name: String,
    val rank: String,
    val discordId: String?,
    val discordName: String?,
    val discordAvatar: String?,
    val tierRank: Int?,
    val tierName: String?,
    val crest: ApiHouseCrest? = null
)
