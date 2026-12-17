package sbs.sanka.riichinami.game

import sbs.sanka.riichinami.core.ScoreContext
import sbs.sanka.riichinami.core.Scoring
import sbs.sanka.riichinami.data.YakuEncyclopedia
import sbs.sanka.riichinami.vision.Yolo26Detector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameAndVisionTest {

    private fun totalTablePoints(state: GameState): Int {
        return state.players.sumOf { it.points } + state.riichiSticks * 1000
    }

    @Test
    fun riichiWinRenchanRotationAndUndoConservePoints() {
        val gc = GameController()
        assertEquals(100_000, totalTablePoints(gc.state))

        // East (player 0) declares riichi
        gc.toggleRiichi(0)
        assertEquals(24_000, gc.state.players[0].points)
        assertEquals(1, gc.state.riichiSticks)
        assertEquals(100_000, totalTablePoints(gc.state))

        // East wins by Ron on South (player 1): dealer chiitoi + riichi = 3 han 25 fu = 4800
        val dealerWin = Scoring.score(
            hand = "1122m3344p5566s77z",
            winTile = "7z",
            ctx = ScoreContext.fromStrings(
                seatWind = "east",
                roundWind = "east",
                isDealer = true,
                isTsumo = false,
                riichi = true,
                kyoutaku = gc.state.riichiSticks,
                honba = gc.state.honba,
            ),
        )
        assertTrue(dealerWin.valid)
        gc.applyWin(winnerIndex = 0, loserIndex = 1, scoreResult = dealerWin)

        // Dealer renchan: still East 1, honba = 1, riichiSticks = 0
        assertEquals(1, gc.state.roundNumber)
        assertEquals(WindSeat.EAST, gc.state.roundWind)
        assertEquals(1, gc.state.honba)
        assertEquals(0, gc.state.riichiSticks)
        assertEquals(100_000, totalTablePoints(gc.state))

        // Non-dealer (South, player 1) wins by Tsumo -> rotates dealer to player 1 (East 2, 0 honba)
        val southWin = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = ScoreContext.fromStrings(
                seatWind = "south",
                roundWind = "east",
                isDealer = false,
                isTsumo = true,
                kyoutaku = gc.state.riichiSticks,
                honba = gc.state.honba,
            ),
        )
        assertTrue(southWin.valid)
        gc.applyWin(winnerIndex = 1, loserIndex = null, scoreResult = southWin)
        assertEquals(2, gc.state.roundNumber)
        assertEquals(1, gc.state.dealerIndex)
        assertEquals(0, gc.state.honba)
        assertEquals(WindSeat.EAST, gc.state.players[1].wind)
        assertEquals(100_000, totalTablePoints(gc.state))

        // Undo restores renchan state
        assertTrue(gc.undo())
        assertEquals(1, gc.state.roundNumber)
        assertEquals(1, gc.state.honba)
        assertEquals(100_000, totalTablePoints(gc.state))
    }

    @Test
    fun ryuukyokuAndNagashiManganConservePoints() {
        val gc = GameController()
        // 1 player tenpai (non-dealer player 2) -> +3000 / -1000 each, dealer rotates, honba + 1
        gc.applyRyuukyoku(tenpaiIndices = setOf(2), nagashiManganIndices = emptySet())
        assertEquals(28_000, gc.state.players[2].points)
        assertEquals(24_000, gc.state.players[0].points)
        assertEquals(1, gc.state.honba)
        assertEquals(2, gc.state.roundNumber)
        assertEquals(100_000, totalTablePoints(gc.state))

        // Nagashi mangan by non-dealer (player 0, since dealer is now player 1)
        gc.applyRyuukyoku(tenpaiIndices = setOf(1), nagashiManganIndices = setOf(0))
        // Non-dealer nagashi mangan: +8000 (+4000 from dealer player 1, +2000 each from 2 & 3)
        assertEquals(32_000, gc.state.players[0].points)
        assertEquals(100_000, totalTablePoints(gc.state))
        // Dealer (player 1) was tenpai -> renchan!
        assertEquals(2, gc.state.roundNumber)
        assertEquals(2, gc.state.honba)
    }

    @Test
    fun yolo42ClassMappingMatchesDataYaml() {
        assertEquals(42, Yolo26Detector.CLASS_NAMES.size)
        assertEquals(0, Yolo26Detector.labelToTileId("1C"))
        assertEquals(8, Yolo26Detector.labelToTileId("9C"))
        assertEquals(9, Yolo26Detector.labelToTileId("1D"))
        assertEquals(17, Yolo26Detector.labelToTileId("9D"))
        assertEquals(18, Yolo26Detector.labelToTileId("1B"))
        assertEquals(26, Yolo26Detector.labelToTileId("9B"))
        assertEquals(27, Yolo26Detector.labelToTileId("EW"))
        assertEquals(28, Yolo26Detector.labelToTileId("SW"))
        assertEquals(29, Yolo26Detector.labelToTileId("WW"))
        assertEquals(30, Yolo26Detector.labelToTileId("NW"))
        assertEquals(31, Yolo26Detector.labelToTileId("WD"))
        assertEquals(32, Yolo26Detector.labelToTileId("GD"))
        assertEquals(33, Yolo26Detector.labelToTileId("RD"))
        assertNull(Yolo26Detector.labelToTileId("1F"))
        assertNull(Yolo26Detector.labelToTileId("4S"))
        assertFalse(YakuEncyclopedia.entries.isEmpty())
    }

    @Test
    fun setStartingDealerRotatesWindsAndRecordDiceRollUpdatesSummary() {
        val gc = GameController()
        gc.setStartingDealer(2)
        assertEquals(2, gc.state.dealerIndex)
        assertEquals(WindSeat.WEST, gc.state.players[0].wind)
        assertEquals(WindSeat.NORTH, gc.state.players[1].wind)
        assertEquals(WindSeat.EAST, gc.state.players[2].wind)
        assertEquals(WindSeat.SOUTH, gc.state.players[3].wind)

        gc.recordDiceRoll(3, 5)
        assertTrue(gc.state.lastActionSummary.contains("3 + 5 = 8"))
        assertTrue(gc.state.lastActionSummary.contains("北家开门"))
    }

    @Test
    fun sanmaNukiNorthCappedAtFourTotal() {
        val gc = GameController()
        gc.switchMode(PlayerMode.THREE_PLAYER)
        repeat(6) { gc.incrementNukiNorth(0) }
        assertEquals(4, gc.state.players[0].nukiNorthCount)
        gc.incrementNukiNorth(1)
        assertEquals(0, gc.state.players[1].nukiNorthCount)
    }

    @Test
    fun playerVoicesAreUniqueAndPreservedAcrossWindRotation() {
        val gc = GameController()
        gc.switchMode(PlayerMode.THREE_PLAYER)
        gc.setStartingDealer(1)
        val assigned = gc.state.players.map { it.voiceIndex }
        assertEquals(3, assigned.toSet().size)
        assertTrue(assigned.all { it in 0..3 })

        // 流局轮庄后，玩家音色保持不变
        gc.applyRyuukyoku(tenpaiIndices = emptySet(), nagashiManganIndices = emptySet())
        assertEquals(assigned, gc.state.players.map { it.voiceIndex })
    }

    @Test
    fun competitiveModeDefaultsAndCapsYakumanAtSingle() {
        val defaultSettings = GameSettings()
        assertTrue(defaultSettings.competitiveMode)
        assertTrue(defaultSettings.effectiveStrictHeadBump)

        // 四暗刻单骑（双倍役满牌型），竞技模式下最多役满（1倍役满：闲家荣和 32000）
        val compScore = Scoring.score(
            hand = "111m222p333s555z66z",
            winTile = "6z",
            ctx = ScoreContext.fromStrings(seatWind = "south", roundWind = "east", isDealer = false, isTsumo = false),
            rules = defaultSettings.toRulesConfig(),
        )
        assertTrue(compScore.valid)
        assertEquals(1, compScore.yakumanUnits)
        assertEquals(32000, compScore.points.ron)

        // 关闭竞技模式后恢复双倍役满（64000）
        val casualSettings = defaultSettings.copy(competitiveMode = false, strictHeadBump = false)
        assertFalse(casualSettings.effectiveStrictHeadBump)
        val casualScore = Scoring.score(
            hand = "111m222p333s555z66z",
            winTile = "6z",
            ctx = ScoreContext.fromStrings(seatWind = "south", roundWind = "east", isDealer = false, isTsumo = false),
            rules = casualSettings.toRulesConfig(),
        )
        assertTrue(casualScore.valid)
        assertEquals(2, casualScore.yakumanUnits)
        assertEquals(64000, casualScore.points.ron)
    }

    @Test
    fun doubleRonAndTripleRonConservePointsAndGiveHeadBumpBonuses() {
        val gc = GameController()
        gc.updateSettings(gc.state.settings.copy(competitiveMode = false, strictHeadBump = false))
        // 玩家1立直（场上1根立直棒 = 1000点）
        gc.toggleRiichi(1)
        assertEquals(1, gc.state.riichiSticks)
        assertEquals(100_000, totalTablePoints(gc.state))

        // 玩家0（东家/庄家）与玩家2（西家）双响玩家3（北家）
        // 从玩家3逆时针数，玩家0距离为1（头跳），玩家2距离为3
        val eastWin = Scoring.score(
            hand = "234m234p234s567s88p",
            winTile = "2m",
            ctx = ScoreContext.fromStrings(seatWind = "east", roundWind = "east", isDealer = true, isTsumo = false),
        )
        val westWin = Scoring.score(
            hand = "234m234p234s567s88p",
            winTile = "2m",
            ctx = ScoreContext.fromStrings(seatWind = "west", roundWind = "east", isDealer = false, isTsumo = false),
        )
        assertTrue(eastWin.valid && westWin.valid)

        gc.applyMultiRon(
            loserIndex = 3,
            entries = listOf(
                MultiRonEntry(winnerIndex = 2, scoreResult = westWin),
                MultiRonEntry(winnerIndex = 0, scoreResult = eastWin),
            ),
        )

        // 玩家0（头跳）获得基本荣和 + 1000立直棒，玩家2获得基本荣和，总点数守恒，且庄家连庄
        assertEquals(25_000 + eastWin.points.ron + 1000, gc.state.players[0].points)
        assertEquals(25_000 + westWin.points.ron, gc.state.players[2].points)
        assertEquals(25_000 - eastWin.points.ron - westWin.points.ron, gc.state.players[3].points)
        assertEquals(0, gc.state.riichiSticks)
        assertEquals(1, gc.state.honba)
        assertEquals(1, gc.state.roundNumber)
        assertEquals(100_000, totalTablePoints(gc.state))

        // 接着测试三响：玩家1、2、3 荣和庄家（玩家0），此时有 1 本场（300点）
        val p1Win = Scoring.score(
            hand = "234m234p234s567s88p",
            winTile = "2m",
            ctx = ScoreContext.fromStrings(seatWind = "south", roundWind = "east", isDealer = false, isTsumo = false),
        )
        val p1Before = gc.state.players[1].points
        val p2Before = gc.state.players[2].points
        val p3Before = gc.state.players[3].points
        val p0Before = gc.state.players[0].points

        gc.applyMultiRon(
            loserIndex = 0,
            entries = listOf(
                MultiRonEntry(winnerIndex = 3, scoreResult = p1Win),
                MultiRonEntry(winnerIndex = 1, scoreResult = p1Win),
                MultiRonEntry(winnerIndex = 2, scoreResult = p1Win),
            ),
        )

        // 从玩家0逆时针数，玩家1为头跳，独得本场费 300 点
        assertEquals(p1Before + p1Win.points.ron + 300, gc.state.players[1].points)
        assertEquals(p2Before + p1Win.points.ron, gc.state.players[2].points)
        assertEquals(p3Before + p1Win.points.ron, gc.state.players[3].points)
        assertEquals(p0Before - p1Win.points.ron * 3 - 300, gc.state.players[0].points)
        assertEquals(2, gc.state.roundNumber)
        assertEquals(0, gc.state.honba)
        assertEquals(100_000, totalTablePoints(gc.state))
    }
}
