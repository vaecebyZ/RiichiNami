package sbs.sanka.riichinami.game

import sbs.sanka.riichinami.core.RulesConfig
import sbs.sanka.riichinami.core.ScoreResult

enum class PlayerMode(val playerCount: Int, val label: String) {
    FOUR_PLAYER(4, "四人麻将"),
    THREE_PLAYER(3, "三人麻将"),
}

enum class WindSeat(val label: String, val tileId: Int) {
    EAST("东", 27),
    SOUTH("南", 28),
    WEST("西", 29),
    NORTH("北", 30);

    companion object {
        fun fromIndex(idx: Int): WindSeat = entries[idx % 4]
    }
}

data class GameSettings(
    val startPoints4P: Int = 25000,
    val startPoints3P: Int = 35000,
    val sanmaTsumoLoss: Boolean = true,
    val enableNukiNorth: Boolean = true,
    val tobiEndsGame: Boolean = true,
    val competitiveMode: Boolean = true,
    val strictHeadBump: Boolean = true,
    val uma4P: List<Int> = listOf(20000, 10000, -10000, -20000),
    val uma3P: List<Int> = listOf(20000, 0, -20000),
) {
    val effectiveStrictHeadBump: Boolean
        get() = competitiveMode || strictHeadBump

    fun toRulesConfig(): RulesConfig = RulesConfig(
        doubleYakuman = !competitiveMode,
        compositeYakuman = !competitiveMode,
    )
}

data class PlayerState(
    val index: Int,
    val name: String,
    val wind: WindSeat,
    val points: Int,
    val isRiichi: Boolean = false,
    val nukiNorthCount: Int = 0,
    val lastDelta: Int = 0,
    val totalGained: Int = 0,
    val totalLost: Int = 0,
    val voiceIndex: Int = index,
)

data class GameState(
    val mode: PlayerMode = PlayerMode.FOUR_PLAYER,
    val settings: GameSettings = GameSettings(),
    val roundWind: WindSeat = WindSeat.EAST,
    val roundNumber: Int = 1,
    val honba: Int = 0,
    val riichiSticks: Int = 0,
    val dealerIndex: Int = 0,
    val players: List<PlayerState> = createInitialPlayers(PlayerMode.FOUR_PLAYER, GameSettings(), 0),
    val isGameOver: Boolean = false,
    val gameOverReason: String = "",
    val lastActionSummary: String = "对局开始",
    val transferEventId: Int = 0,
) {
    val roundTitle: String
        get() {
            val numCn = when (roundNumber) {
                1 -> "一"
                2 -> "二"
                3 -> "三"
                4 -> "四"
                else -> roundNumber.toString()
            }
            return "${roundWind.label}${numCn}局"
        }

    companion object {
        fun createInitialPlayers(mode: PlayerMode, settings: GameSettings, dealerIndex: Int): List<PlayerState> {
            val count = mode.playerCount
            val startPts = if (mode == PlayerMode.FOUR_PLAYER) settings.startPoints4P else settings.startPoints3P
            val voices = (0..3).shuffled()
            return (0 until count).map { i ->
                val windIdx = (i - dealerIndex + count) % count
                PlayerState(
                    index = i,
                    name = "玩家${i + 1}",
                    wind = WindSeat.fromIndex(windIdx),
                    points = startPts,
                    voiceIndex = voices[i],
                )
            }
        }
    }
}
