package sbs.sanka.riichinami.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MahjongEngineTest {
    private val nonDealer = ScoreContext.fromStrings(
        seatWind = "south",
        roundWind = "east",
        isDealer = false,
    )

    @Test
    fun pinfuTsumo20Fu3Han() {
        val res = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = nonDealer.copy(isTsumo = true, riichi = true),
        )
        assertTrue(res.valid)
        assertTrue(res.isPinfu)
        assertEquals(3, res.han)
        assertEquals(20, res.fu)
        assertEquals(640, res.basicPoints)
        assertEquals(1300, res.points.tsumo.dealerPay)
        assertEquals(700, res.points.tsumo.nonDealerPay)
        assertEquals(2700, res.points.tsumo.total)
    }

    @Test
    fun closedRonPinfu30Fu() {
        val res = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = nonDealer.copy(isTsumo = false),
        )
        assertTrue(res.valid)
        assertEquals(1, res.han)
        assertEquals(30, res.fu)
        assertEquals(1000, res.points.ron)
    }

    @Test
    fun openTanyao20RawBecomes30Fu() {
        val res = Scoring.score(
            hand = "234p345m456s678s55s",
            melds = listOf(Melds.parseMeld("345m")),
            winTile = "4p",
            ctx = nonDealer.copy(isTsumo = false),
        )
        assertTrue(res.valid)
        assertTrue(res.yakuList.any { it.name == "断幺九" && it.han == 1 })
        assertEquals(30, res.fu)
        assertEquals(1, res.han)
        assertEquals(1000, res.points.ron)
    }

    @Test
    fun chiitoiDealerRon2400() {
        val res = Scoring.score(
            hand = "1122m3344p5566s77z",
            winTile = "7z",
            ctx = ScoreContext.fromStrings(seatWind = "east", roundWind = "east", isDealer = true),
        )
        assertTrue(res.valid)
        assertEquals(HandFormType.CHIITOI, res.form?.type)
        assertEquals(25, res.fu)
        assertEquals(2, res.han)
        assertEquals(2400, res.points.ron)
    }

    @Test
    fun honitsuClosedVsOpen() {
        val dealerCtx = ScoreContext.fromStrings(seatWind = "east", roundWind = "east", isDealer = true)
        val closed = Scoring.score("123m123m456m789m11z", winTile = "1z", ctx = dealerCtx)
        assertTrue(closed.valid)
        assertEquals(3, closed.yakuList.find { it.name == "混一色" }?.han)
        assertEquals(1, closed.yakuList.find { it.name == "一盃口" }?.han)

        val open = Scoring.score(
            hand = "123m123m456m789m11z",
            melds = listOf(Melds.parseMeld("123m")),
            winTile = "1z",
            ctx = dealerCtx,
        )
        assertTrue(open.valid)
        assertEquals(2, open.yakuList.find { it.name == "混一色" }?.han)
        assertFalse(open.yakuList.any { it.name == "一盃口" })
    }

    @Test
    fun doraUraRedFivesHonbaKyoutaku() {
        val res = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = ScoreContext.fromStrings(
                seatWind = "south",
                roundWind = "east",
                isDealer = false,
                isTsumo = false,
                riichi = true,
                doraIndicators = listOf("1s"),
                uraIndicators = listOf("4m"),
                honba = 2,
                kyoutaku = 1,
            ),
        )
        assertTrue(res.valid)
        assertEquals(1, res.dora.dora)
        assertEquals(0, res.dora.ura)
        assertEquals(3, res.han)
        assertEquals(30, res.fu)
        assertEquals(3900, res.points.ron)
        assertEquals(3900 + 600, res.settlement.ronTotal)
        assertEquals(3900 + 600 + 1000, res.settlement.winnerTotal)

        val red = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = nonDealer.copy(redFives = RedFives(pin = 1)),
        )
        assertEquals(1, red.dora.aka)
        assertEquals(2, red.han)
    }

    @Test
    fun yakumanKokushiAndDaisangen() {
        val normal = Scoring.score("119m19p19s1234567z", winTile = "9m", ctx = nonDealer)
        assertTrue(normal.valid)
        assertEquals("yakuman", normal.limit)
        assertEquals(32000, normal.points.ron)

        val thirteen = Scoring.score("119m19p19s1234567z", winTile = "1m", ctx = nonDealer)
        assertTrue(thirteen.valid)
        assertEquals("double-yakuman", thirteen.limit)
        assertEquals(64000, thirteen.points.ron)

        val daisangen = Scoring.score("123m555z666z777z99m", winTile = "1m", ctx = nonDealer)
        assertTrue(daisangen.valid)
        assertEquals("yakuman", daisangen.limit)
        assertEquals("大三元", daisangen.yakuman.first().name)
    }

    @Test
    fun limitThresholds() {
        assertEquals("mangan", Scoring.basicPointsFor(4, 40).limit)
        assertEquals("mangan", Scoring.basicPointsFor(5, 20).limit)
        assertEquals("haneman", Scoring.basicPointsFor(6, 30).limit)
        assertEquals("baiman", Scoring.basicPointsFor(8, 30).limit)
        assertEquals("sanbaiman", Scoring.basicPointsFor(11, 20).limit)
        assertEquals("kazoe-yakuman", Scoring.basicPointsFor(13, 20).limit)
    }

    @Test
    fun sanmaTsumoLossVsNoLoss() {
        val lossCtx = nonDealer.copy(isTsumo = true, riichi = true, isSanma = true, sanmaTsumoLoss = true)
        val resLoss = Scoring.score("234m456p789s123s88p", winTile = "4m", ctx = lossCtx)
        assertTrue(resLoss.valid)
        assertEquals(1300 + 700, resLoss.settlement.tsumoTotal)

        val noLossCtx = lossCtx.copy(sanmaTsumoLoss = false)
        val resNoLoss = Scoring.score("234m456p789s123s88p", winTile = "4m", ctx = noLossCtx)
        assertTrue(resNoLoss.valid)
        assertTrue(resNoLoss.settlement.tsumoTotal > resLoss.settlement.tsumoTotal)
    }

    @Test
    fun sanmaRonHonbaIs200PerStick() {
        val res = Scoring.score(
            hand = "234m456p789s123s88p",
            winTile = "4m",
            ctx = nonDealer.copy(isTsumo = false, isSanma = true, honba = 2),
        )
        assertTrue(res.valid)
        assertEquals(1000 + 2 * 200, res.settlement.ronTotal)
    }

    @Test
    fun extremeCompositeYakumanTsuuiisouDaisuushiiSuuankouTankiSuukantsu() {
        val melds = listOf(
            Melds.parseMeld("1111z", open = false),
            Melds.parseMeld("2222z", open = false),
            Melds.parseMeld("3333z", open = false),
            Melds.parseMeld("4444z", open = false),
        )
        val res = Scoring.score(
            hand = "111122223333444455z",
            melds = melds,
            winTile = "5z",
            ctx = nonDealer.copy(isTsumo = true),
        )
        assertTrue(res.valid)
        assertEquals(6, res.yakumanUnits)
        assertEquals("6x-yakuman", res.limit)
        assertEquals(48_000, res.basicPoints)
    }

    @Test
    fun shantenSanity() {
        assertEquals(-1, Shanten.standardShanten(Tiles.countsFromTiles(Tiles.parseTiles("123m456p789s123s88p")), 0))
        assertEquals(0, Shanten.standardShanten(Tiles.countsFromTiles(Tiles.parseTiles("123m456p789s123s8p")), 0))
    }
}
