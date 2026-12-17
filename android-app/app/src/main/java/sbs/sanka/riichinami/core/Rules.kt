package sbs.sanka.riichinami.core

data class RulesConfig(
    val kuitan: Boolean = true,
    val atozuke: Boolean = true,
    val doubleYakuman: Boolean = true,
    val compositeYakuman: Boolean = true,
    val kazoeYakuman: Boolean = true,
    val kiriageMangan: Boolean = false,
    val openPinfu: Boolean = true,
    val menzenRonFu: Boolean = true,
    val openTanyaoFu: Boolean = true,
    val doubleWindPairFu: Int = 4,
    val doubleWindTripletHan: Int = 2,
    val renhou: Boolean = false,
    val renhouYakuman: Boolean = false,
)

data class ScoreContext(
    val roundWind: Int = 27,
    val seatWind: Int = 27,
    val isDealer: Boolean = (seatWind == 27),
    val isTsumo: Boolean = false,
    val riichi: Boolean = false,
    val doubleRiichi: Boolean = false,
    val ippatsu: Boolean = false,
    val haitei: Boolean = false,
    val houtei: Boolean = false,
    val rinshan: Boolean = false,
    val chankan: Boolean = false,
    val tenhou: Boolean = false,
    val chiihou: Boolean = false,
    val renhou: Boolean = false,
    val northDora: Int = 0,
    val doraIndicators: List<Int> = emptyList(),
    val doraTiles: List<Int> = doraIndicators.map { Tiles.doraFromIndicator(it) },
    val uraIndicators: List<Int> = emptyList(),
    val uraTiles: List<Int> = uraIndicators.map { Tiles.doraFromIndicator(it) },
    val redFives: RedFives? = null,
    val kyoutaku: Int = 0,
    val honba: Int = 0,
    val isSanma: Boolean = false,
    val sanmaTsumoLoss: Boolean = false, // false = 自摸不损 (按4人份付或各自加分), true = 自摸损 (只付2家份)
) {
    companion object {
        fun fromStrings(
            roundWind: String = "east",
            seatWind: String = "east",
            isDealer: Boolean? = null,
            isTsumo: Boolean = false,
            riichi: Boolean = false,
            doubleRiichi: Boolean = false,
            ippatsu: Boolean = false,
            haitei: Boolean = false,
            houtei: Boolean = false,
            rinshan: Boolean = false,
            chankan: Boolean = false,
            tenhou: Boolean = false,
            chiihou: Boolean = false,
            renhou: Boolean = false,
            northDora: Int = 0,
            doraIndicators: List<String> = emptyList(),
            uraIndicators: List<String> = emptyList(),
            redFives: RedFives? = null,
            kyoutaku: Int = 0,
            honba: Int = 0,
            isSanma: Boolean = false,
            sanmaTsumoLoss: Boolean = false,
        ): ScoreContext {
            val rw = Tiles.toWindTile(roundWind, 27)
            val sw = Tiles.toWindTile(seatWind, 27)
            val dInd = doraIndicators.map { Tiles.parseTile(it).tile }
            val uInd = uraIndicators.map { Tiles.parseTile(it).tile }
            return ScoreContext(
                roundWind = rw,
                seatWind = sw,
                isDealer = isDealer ?: (sw == 27),
                isTsumo = isTsumo,
                riichi = riichi,
                doubleRiichi = doubleRiichi,
                ippatsu = ippatsu,
                haitei = haitei,
                houtei = houtei,
                rinshan = rinshan,
                chankan = chankan,
                tenhou = tenhou,
                chiihou = chiihou,
                renhou = renhou,
                northDora = northDora,
                doraIndicators = dInd,
                doraTiles = dInd.map { Tiles.doraFromIndicator(it) },
                uraIndicators = uInd,
                uraTiles = uInd.map { Tiles.doraFromIndicator(it) },
                redFives = redFives,
                kyoutaku = kyoutaku,
                honba = honba,
                isSanma = isSanma,
                sanmaTsumoLoss = sanmaTsumoLoss,
            )
        }
    }
}
