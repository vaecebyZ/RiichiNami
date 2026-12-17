package sbs.sanka.riichinami.core

enum class WaitType {
    RYANMEN,
    KANCHAN,
    PENCHAN,
    TANKI,
    SHANPON,
    SPECIAL,
    UNKNOWN,
}

data class WaitInfo(
    val waitType: WaitType,
    val waitFu: Int = 0,
    val ronMeldIndex: Int? = null,
)

data class YakuItem(
    val name: String,
    val han: Int,
)

data class YakumanItem(
    val name: String,
    val units: Int,
    val han: Int = units * 13,
)

data class FuItem(
    val name: String,
    val fu: Int,
)

data class FuResult(
    val fu: Int,
    val fuRaw: Int,
    val fuMessages: List<String>,
    val fuItems: List<FuItem>,
)

data class NormalYakuResult(
    val yaku: List<YakuItem>,
    val yakuHan: Int,
    val isPinfu: Boolean,
)

private data class TileFlags(
    val total: Int,
    val hasHonor: Boolean,
    val suitCount: Int,
    val suitsMask: Int,
    val allSimple: Boolean,
    val allTerminalOrHonor: Boolean,
    val allTerminals: Boolean,
    val allGreen: Boolean,
)

private data class ChuurenInfo(
    val suit: Int,
    val extraTile: Int,
)

object YakuDetector {
    private val WIND_NAMES = arrayOf("东", "南", "西", "北")
    private val DRAGON_NAMES = arrayOf("白", "发", "中")

    fun isTriplet(m: Meld): Boolean = m.type == MeldType.PON || m.type == MeldType.KAN
    fun isSequence(m: Meld): Boolean = m.type == MeldType.CHI

    private fun tileFlags(fullCounts: IntArray): TileFlags {
        var hasHonor = false
        var suitsMask = 0
        var allSimple = true
        var allTerminalOrHonor = true
        var allTerminals = true
        var allGreen = true
        var total = 0

        for (t in 0 until TILE_COUNT) {
            val cnt = fullCounts[t]
            if (cnt == 0) continue
            total += cnt
            if (Tiles.isHonor(t)) {
                hasHonor = true
                allSimple = false
                allTerminals = false
                if (!Tiles.isGreen(t)) allGreen = false
            } else {
                suitsMask = suitsMask or (1 shl (t / 9))
                if (!Tiles.isSimple(t)) allSimple = false
                if (!Tiles.isTerminal(t)) {
                    allTerminals = false
                    allTerminalOrHonor = false
                }
                if (!Tiles.isGreen(t)) allGreen = false
            }
        }
        val suitCount = Integer.bitCount(suitsMask)
        return TileFlags(
            total = total,
            hasHonor = hasHonor,
            suitCount = suitCount,
            suitsMask = suitsMask,
            allSimple = allSimple,
            allTerminalOrHonor = allTerminalOrHonor,
            allTerminals = allTerminals,
            allGreen = allGreen,
        )
    }

    private fun isValuePair(t: Int, ctx: ScoreContext): Boolean {
        return Tiles.isDragon(t) || t == ctx.seatWind || t == ctx.roundWind
    }

    private fun valuePairFu(pair: Int, ctx: ScoreContext, rules: RulesConfig): Int {
        if (Tiles.isDragon(pair)) return 2
        if (!Tiles.isWind(pair)) return 0
        val seat = pair == ctx.seatWind
        val round = pair == ctx.roundWind
        if (seat && round) return rules.doubleWindPairFu
        return if (seat || round) 2 else 0
    }

    fun standardWaits(
        allMelds: List<Meld>,
        concealedStartIndex: Int,
        pair: Int?,
        winTile: Int?,
        ctx: ScoreContext,
    ): List<WaitInfo> {
        if (winTile == null) {
            return listOf(WaitInfo(WaitType.UNKNOWN, 0, null))
        }
        val out = mutableListOf<WaitInfo>()
        if (pair == winTile) {
            out.add(WaitInfo(WaitType.TANKI, 2, null))
        }
        for (i in concealedStartIndex until allMelds.size) {
            val m = allMelds[i]
            if (m.type == MeldType.PON && m.tiles[0] == winTile) {
                out.add(
                    WaitInfo(
                        waitType = WaitType.SHANPON,
                        waitFu = 0,
                        ronMeldIndex = if (!ctx.isTsumo) i else null,
                    )
                )
            } else if (m.type == MeldType.CHI && winTile in m.tiles) {
                val a = m.tiles[0]
                val b = m.tiles[1]
                val c = m.tiles[2]
                var waitType = WaitType.RYANMEN
                var waitFu = 0
                if (winTile == b) {
                    waitType = WaitType.KANCHAN
                    waitFu = 2
                } else if ((a % 9 == 0 && winTile == c) || (a % 9 == 6 && winTile == a)) {
                    waitType = WaitType.PENCHAN
                    waitFu = 2
                }
                out.add(WaitInfo(waitType, waitFu, null))
            }
        }
        return out
    }

    private fun countConcealedTriplets(allMelds: List<Meld>, wait: WaitInfo): Int {
        var n = 0
        for (i in allMelds.indices) {
            val m = allMelds[i]
            if (isTriplet(m) && !m.open && i != wait.ronMeldIndex) n++
        }
        return n
    }

    private fun isAllHonors(fullCounts: IntArray): Boolean {
        var any = false
        for (t in 0 until TILE_COUNT) {
            if (fullCounts[t] == 0) continue
            if (t < 27) return false
            any = true
        }
        return any
    }

    private fun chuurenInfo(fullCounts: IntArray): ChuurenInfo? {
        var suit = -1
        for (t in 0 until TILE_COUNT) {
            if (fullCounts[t] == 0) continue
            if (t >= 27) return null
            val s = t / 9
            if (suit == -1) suit = s else if (suit != s) return null
        }
        if (suit < 0) return null
        val base = intArrayOf(3, 1, 1, 1, 1, 1, 1, 1, 3)
        var extraTile = -1
        for (r in 0 until 9) {
            val diff = fullCounts[suit * 9 + r] - base[r]
            if (diff < 0 || diff > 1) return null
            if (diff == 1) {
                if (extraTile != -1) return null
                extraTile = suit * 9 + r
            }
        }
        if (extraTile == -1) return null
        return ChuurenInfo(suit, extraTile)
    }

    fun detectYakuman(
        form: HandForm,
        allMelds: List<Meld>,
        pair: Int?,
        fullCounts: IntArray,
        handClosed: Boolean,
        melds: List<Meld>,
        rules: RulesConfig,
        ctx: ScoreContext,
        winTile: Int?,
        wait: WaitInfo,
    ): List<YakumanItem> {
        val out = mutableListOf<YakumanItem>()
        if (handClosed) {
            if (ctx.tenhou && ctx.isDealer) out.add(YakumanItem("天和", 1))
            if (ctx.chiihou && !ctx.isDealer) out.add(YakumanItem("地和", 1))
            if (ctx.renhou && rules.renhou && rules.renhouYakuman) out.add(YakumanItem("人和", 1))
        }

        val flags = tileFlags(fullCounts)
        if (flags.allGreen) out.add(YakumanItem("绿一色", 1))
        if (flags.allTerminals) out.add(YakumanItem("清老头", 1))
        if (isAllHonors(fullCounts)) out.add(YakumanItem("字一色", 1))

        if (form.type == HandFormType.KOKUSHI) {
            val pairTile = fullCounts.indexOfFirst { it == 2 }
            val thirteenSide = winTile != null && winTile == pairTile
            out.add(
                YakumanItem(
                    name = if (thirteenSide) "国士无双十三面" else "国士无双",
                    units = if (thirteenSide && rules.doubleYakuman) 2 else 1,
                )
            )
            return out
        }
        if (form.type == HandFormType.CHIITOI) {
            return out
        }

        val triplets = allMelds.filter { isTriplet(it) }
        val tripletTileSet = triplets.map { it.tiles[0] }.toSet()
        val concealedTriplets = countConcealedTriplets(allMelds, wait)

        if (listOf(31, 32, 33).all { it in tripletTileSet }) {
            out.add(YakumanItem("大三元", 1))
        }

        val windTripletCount = listOf(27, 28, 29, 30).count { it in tripletTileSet }
        val windPair = pair != null && Tiles.isWind(pair)
        if (windTripletCount == 4) {
            out.add(YakumanItem("大四喜", if (rules.doubleYakuman) 2 else 1))
        } else if (windTripletCount == 3 && windPair) {
            out.add(YakumanItem("小四喜", 1))
        }

        if (concealedTriplets == 4 && allMelds.size == 4 && allMelds.all { isTriplet(it) } && handClosed) {
            val tanki = wait.waitType == WaitType.TANKI
            out.add(
                YakumanItem(
                    name = if (tanki) "四暗刻单骑" else "四暗刻",
                    units = if (tanki && rules.doubleYakuman) 2 else 1,
                )
            )
        }

        if (allMelds.count { it.type == MeldType.KAN } == 4) {
            out.add(YakumanItem("四杠子", 1))
        }

        if (handClosed && melds.isEmpty() && form.type == HandFormType.STANDARD) {
            val info = chuurenInfo(fullCounts)
            if (info != null) {
                val pure = winTile != null && winTile == info.extraTile
                out.add(
                    YakumanItem(
                        name = if (pure) "纯正九莲宝灯" else "九莲宝灯",
                        units = if (pure && rules.doubleYakuman) 2 else 1,
                    )
                )
            }
        }
        return out
    }

    fun detectNormalYaku(
        form: HandForm,
        allMelds: List<Meld>,
        pair: Int?,
        fullCounts: IntArray,
        handClosed: Boolean,
        rules: RulesConfig,
        ctx: ScoreContext,
        wait: WaitInfo,
    ): NormalYakuResult {
        val yaku = mutableListOf<YakuItem>()
        fun push(name: String, han: Int) {
            if (han > 0) yaku.add(YakuItem(name, han))
        }

        val flags = tileFlags(fullCounts)

        if (handClosed) {
            if (ctx.doubleRiichi) push("两立直", 2)
            else if (ctx.riichi) push("立直", 1)
            if ((ctx.riichi || ctx.doubleRiichi) && ctx.ippatsu) push("一发", 1)
            if (ctx.isTsumo) push("门前清自摸和", 1)
        }
        if (ctx.haitei && ctx.isTsumo) push("海底摸月", 1)
        if (ctx.houtei && !ctx.isTsumo) push("河底捞鱼", 1)
        if (ctx.rinshan && ctx.isTsumo) push("岭上开花", 1)
        if (ctx.chankan && !ctx.isTsumo) push("抢杠", 1)
        if (ctx.renhou && rules.renhou && !rules.renhouYakuman && handClosed && !ctx.isTsumo && yaku.isEmpty()) {
            push("人和", 5)
        }

        if (flags.allSimple && (handClosed || rules.kuitan)) push("断幺九", 1)
        if (flags.allTerminalOrHonor) push("混老头", 2)
        if (flags.suitCount == 1 && flags.hasHonor) push("混一色", if (handClosed) 3 else 2)
        if (flags.suitCount == 1 && !flags.hasHonor) push("清一色", if (handClosed) 6 else 5)

        if (form.type == HandFormType.CHIITOI) {
            push("七对子", 2)
            return NormalYakuResult(yaku, yaku.sumOf { it.han }, isPinfu = false)
        }
        if (form.type != HandFormType.STANDARD) {
            return NormalYakuResult(yaku, yaku.sumOf { it.han }, isPinfu = false)
        }

        val sequences = allMelds.filter { isSequence(it) }
        val seqStarts = sequences.map { it.tiles[0] }.toSet()
        val hasSequence = sequences.isNotEmpty()
        val tripletSet = allMelds.filter { isTriplet(it) }.map { it.tiles[0] }.toSet()
        val concealedTriplets = countConcealedTriplets(allMelds, wait)

        val pinfu = handClosed &&
            allMelds.size == 4 &&
            allMelds.all { isSequence(it) } &&
            pair != null &&
            !isValuePair(pair, ctx) &&
            wait.waitType == WaitType.RYANMEN
        if (pinfu) push("平和", 1)

        if (handClosed) {
            val seqCounts = mutableMapOf<Int, Int>()
            for (m in sequences) {
                val k = m.tiles[0]
                seqCounts[k] = (seqCounts[k] ?: 0) + 1
            }
            var peikouPairs = 0
            for (c in seqCounts.values) peikouPairs += c / 2
            if (peikouPairs >= 2) push("二盃口", 3)
            else if (peikouPairs == 1) push("一盃口", 1)
        }

        for (t in tripletSet) {
            if (Tiles.isDragon(t)) {
                push("役牌 ${DRAGON_NAMES[t - 31]}", 1)
            } else if (Tiles.isWind(t)) {
                val seat = t == ctx.seatWind
                val round = t == ctx.roundWind
                when {
                    seat && round -> push("连风牌 ${WIND_NAMES[t - 27]}", rules.doubleWindTripletHan)
                    seat -> push("自风 ${WIND_NAMES[t - 27]}", 1)
                    round -> push("场风 ${WIND_NAMES[t - 27]}", 1)
                }
            }
        }

        val meldsOutside = allMelds.all { m ->
            if (isSequence(m)) {
                m.tiles[0] % 9 == 0 || m.tiles[2] % 9 == 8
            } else {
                Tiles.isTerminalOrHonor(m.tiles[0])
            }
        }
        val pairOutside = pair != null && Tiles.isTerminalOrHonor(pair)
        if (hasSequence && meldsOutside && pairOutside) {
            if (!flags.hasHonor) push("纯全带幺九", if (handClosed) 3 else 2)
            else push("混全带幺九", if (handClosed) 2 else 1)
        }

        for (suit in 0 until 3) {
            if ((suit * 9) in seqStarts && (suit * 9 + 3) in seqStarts && (suit * 9 + 6) in seqStarts) {
                push("一气通贯", if (handClosed) 2 else 1)
                break
            }
        }

        for (r in 0 until 7) {
            if (r in seqStarts && (9 + r) in seqStarts && (18 + r) in seqStarts) {
                push("三色同顺", if (handClosed) 2 else 1)
                break
            }
        }

        for (r in 0 until 9) {
            if (r in tripletSet && (9 + r) in tripletSet && (18 + r) in tripletSet) {
                push("三色同刻", 2)
                break
            }
        }

        if (allMelds.size == 4 && allMelds.all { isTriplet(it) }) push("对对和", 2)
        if (concealedTriplets >= 3) push("三暗刻", 2)
        if (allMelds.count { it.type == MeldType.KAN } >= 3) push("三杠子", 2)

        if (pair != null && Tiles.isDragon(pair) && listOf(31, 32, 33).count { it in tripletSet } == 2) {
            push("小三元", 2)
        }

        return NormalYakuResult(yaku, yaku.sumOf { it.han }, isPinfu = pinfu)
    }

    fun computeFu(
        form: HandForm,
        allMelds: List<Meld>,
        pair: Int?,
        wait: WaitInfo,
        handClosed: Boolean,
        isPinfu: Boolean,
        ctx: ScoreContext,
        rules: RulesConfig,
    ): FuResult {
        val fuMessages = mutableListOf<String>()
        val fuItems = mutableListOf<FuItem>()

        if (form.type == HandFormType.CHIITOI) {
            fuMessages.add("七对子：25符")
            fuItems.add(FuItem("七对子", 25))
            return FuResult(25, 25, fuMessages, fuItems)
        }
        if (form.type == HandFormType.KOKUSHI) {
            fuMessages.add("国士无双：25符")
            fuItems.add(FuItem("国士无双", 25))
            return FuResult(25, 25, fuMessages, fuItems)
        }

        if (handClosed && isPinfu && ctx.isTsumo) {
            fuMessages.add("平和自摸：20符")
            fuItems.add(FuItem("平和自摸", 20))
            return FuResult(20, 20, fuMessages, fuItems)
        }

        var raw = 20
        fuMessages.add("底符：20符")
        fuItems.add(FuItem("底符", 20))

        if (pair != null) {
            val pairFu = valuePairFu(pair, ctx, rules)
            if (pairFu > 0) {
                val doubleWind = Tiles.isWind(pair) && pair == ctx.seatWind && pair == ctx.roundWind
                val label = if (doubleWind && pairFu >= 4) "连风雀头" else "役牌雀头"
                fuMessages.add("$label +${pairFu}符")
                fuItems.add(FuItem(label, pairFu))
                raw += pairFu
            }
        }

        allMelds.forEachIndexed { i, m ->
            if (m.type == MeldType.CHI) return@forEachIndexed
            val t = m.tiles[0]
            val outside = Tiles.isTerminalOrHonor(t)
            val opened = m.open || i == wait.ronMeldIndex
            val isKan = m.type == MeldType.KAN
            val value = if (isKan) {
                if (opened) (if (outside) 16 else 8) else (if (outside) 32 else 16)
            } else {
                if (opened) (if (outside) 4 else 2) else (if (outside) 8 else 4)
            }
            val label = "${if (outside) "幺九" else "中张"}${if (opened) "明" else "暗"}${if (isKan) "杠" else "刻"}"
            raw += value
            fuMessages.add("$label +${value}符")
            fuItems.add(FuItem(label, value))
        }

        val waitFu = wait.waitFu
        if (waitFu > 0) {
            val label = when (wait.waitType) {
                WaitType.TANKI -> "单骑听牌"
                WaitType.KANCHAN -> "嵌张听牌"
                WaitType.PENCHAN -> "边张听牌"
                WaitType.SHANPON -> "双碰听牌"
                else -> "听牌"
            }
            raw += waitFu
            fuMessages.add("$label +${waitFu}符")
            fuItems.add(FuItem(label, waitFu))
        }

        if (handClosed && !ctx.isTsumo && rules.menzenRonFu) {
            raw += 10
            fuMessages.add("门前荣和 +10符")
            fuItems.add(FuItem("门前荣和", 10))
        }

        if (ctx.isTsumo) {
            raw += 2
            fuMessages.add("自摸 +2符")
            fuItems.add(FuItem("自摸", 2))
        }

        var fu = ((raw + 9) / 10) * 10
        if (raw == 20) {
            fu = 30
            fuMessages.add("合计20符时：30符")
            fuItems.add(FuItem("20符 → 30符", 10))
        } else if (raw % 10 != 0) {
            fuMessages.add("共${raw}符，切上${fu}符")
            fuItems.add(FuItem("切上", fu - raw))
        } else {
            fuMessages.add("共${raw}符")
        }

        return FuResult(fu, raw, fuMessages, fuItems)
    }
}
