package com.fulgurogo.api.db.model

import java.util.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiDbPlayerGameTest {
    private companion object {
        const val URL = "https://ogs.test"
    }

    private fun row(
        platform: String = "OGS",
        black: String? = "owner",
        white: String? = "other",
        rated: Boolean = true,
        fgc: Boolean = false,
        housePoints: Int? = null
    ) = ApiDbPlayerGame(
        goldId = "${platform}_1",
        platform = platform,
        // As the query selects it: the OGS game id on OGS, NULL elsewhere.
        ogsId = if (platform == "OGS") 1234 else null,
        date = Date(),
        result = "black",
        blackName = "blackOnServer",
        blackRank = "3k",
        blackDiscordId = black,
        blackDiscordName = black?.let { "Black" },
        blackDiscordAvatar = black?.let { "avatar" },
        blackTierRank = if (black != null && rated) 4 else null,
        blackTierName = if (black != null && rated) "Tier" else null,
        whiteName = "whiteOnServer",
        whiteRank = "1d",
        whiteDiscordId = white,
        whiteDiscordName = white?.let { "White" },
        whiteDiscordAvatar = white?.let { "avatar" },
        whiteTierRank = if (white != null && rated) 5 else null,
        whiteTierName = if (white != null && rated) "Tier" else null,
        fgc = fgc,
        housePoints = housePoints
    )

    @Test
    fun `the opponent is the other side`() {
        val asBlack = row().toApiPlayerGame("owner", URL)
        assertEquals("black", asBlack.color)
        assertEquals("whiteOnServer", asBlack.opponent.name)

        val asWhite = row(black = "other", white = "owner").toApiPlayerGame("owner", URL)
        assertEquals("white", asWhite.color)
        assertEquals("blackOnServer", asWhite.opponent.name)
        assertEquals("3k", asWhite.opponent.rank)
    }

    @Test
    fun `an outsider has a server identity only`() {
        val game = row(white = null).toApiPlayerGame("owner", URL)
        assertFalse(game.gold)
        assertFalse(game.replayable)
        assertNull(game.opponent.discordId)
        assertNull(game.opponent.tierRank)
        assertEquals("1d", game.opponent.rank)
    }

    @Test
    fun `a gold game is replayable on OGS and KGS only`() {
        assertTrue(row().toApiPlayerGame("owner", URL).replayable)
        assertTrue(row(platform = "KGS").toApiPlayerGame("owner", URL).replayable)
        val fox = row(platform = "FOX").toApiPlayerGame("owner", URL)
        assertTrue(fox.gold)
        assertFalse(fox.replayable)
    }

    @Test
    fun `a gold game with an unrated side is not in api_games`() {
        val game = row(rated = false).toApiPlayerGame("owner", URL)
        assertTrue(game.gold)
        assertFalse(game.replayable)
    }

    @Test
    fun `flags and points pass through untouched`() {
        val game = row(fgc = true, housePoints = -3).toApiPlayerGame("owner", URL)
        assertTrue(game.fgc)
        assertEquals(-3, game.housePoints)
        assertNull(row().toApiPlayerGame("owner", URL).housePoints)
    }

    @Test
    fun `only an OGS game links to its page on OGS`() {
        assertEquals("https://ogs.test/game/1234", row(white = null).toApiPlayerGame("owner", URL).link)
        assertEquals("https://ogs.test/game/1234", row().toApiPlayerGame("owner", URL).link)
        assertNull(row(platform = "KGS", white = null).toApiPlayerGame("owner", URL).link)
        assertNull(row(platform = "FOX").toApiPlayerGame("owner", URL).link)
    }
}
