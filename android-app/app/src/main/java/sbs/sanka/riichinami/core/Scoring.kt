package sbs.sanka.riichinami.core

import kotlin.math.max
import kotlin.math.pow

object Limits {
    const val MANGAN = 2000
    const val HANEMAN = 3000
    const val BAIMAN = 4000
    const val SANBAIMAN = 6000
    const val YAKUMAN = 8000
}

data class BasicPointsResult(
    val basicPoints: Int,
    val limit: String,
)

data class TsumoPayment(
    val dealerPay: Int,
    val nonDealerPay: Int,
    val total: Int,
)

data class PaymentsResult(
    val ron: Int,
    val tsumo: TsumoPayment,
)

data class DoraBreakdown(
    val dora: Int = 0,
    val ura: Int = 0,
    val aka: Int = 0,
    val north: Int = 0,
    val total: Int = dora + ura + aka + north,
)

data class SettlementResult(
    val ronTotal: Int,
    val tsumoDealerPay: Int,
    val tsumoNonDealerPay: Int,
    val tsumoTotal: Int,
    val honba: Int,
    val riichiSticks: Int,
    val winnerTotal: Int,
)

data class CandidateScore(
    val form: HandForm,
    val wait: WaitInfo,
    val yakuman: List<YakumanItem>,
    val yakumanUnits: Int,
    val yakumanTotalUnits: Int,
    val yaku: List<YakuItem>,
    val yakuHan: Int,
    val dora: DoraBreakdown,
    val han: Int,
    val fu: Int,
    val fuRaw: Int,
    val fuMessages: List<String>,
    val fuItems: List<FuItem>,
    val limit: String,
    val basicPoints: Int,
    val points: PaymentsResult,
    val isPinfu: Boolean,
    val noYaku: Boolean = false,
)

data class ScoreResult(
    val valid: Boolean,
    val noYaku: Boolean = false,
    val error: String? = null,
    val isTsumo: Boolean = false,
    val isDealer: Boolean = false,
    val han: Int = 0,
    val yakuHan: Int = 0,
    val doraHan: Int = 0,
    val dora: DoraBreakdown = DoraBreakdown(),
    val fu: Int = 0,
    val fuRaw: Int = 0,
    val fuMessages: List<String> = emptyList(),
    val fuItems: List<FuItem> = emptyList(),
    val yakuList: List<YakuItem> = emptyList(),
    val yakuman: List<YakumanItem> = emptyList(),
    val yakumanUnits: Int = 0,
    val limit: String = "none",
    val basicPoints: Int = 0,
    val points: PaymentsResult = PaymentsResult(0, TsumoPayment(0, 0, 0)),
    val settlement: SettlementResult = SettlementResult(0, 0, 0, 0, 0, 0, 0),
    val waitType: WaitType = WaitType.UNKNOWN,
    val isPinfu: Boolean = false,
    val form: HandForm? = null,
)

object Scoring {
    private fun ceil100(x: Double): Int = (kotlin.math.ceil(x / 100.0) * 100).toInt()
    private fun ceil100(x: Int): Int = ((x + 99) / 100) * 100

    fun basicPointsFor(han: Int, fu: Int, rules: RulesConfig = RulesConfig()): BasicPointsResult {
        if (han <= 0) return BasicPointsResult(0, "none")
        if (han >= 13 && rules.kazoeYakuman) return BasicPointsResult(Limits.YAKUMAN, "kazoe-yakuman")
        if (han >= 11) return BasicPointsResult(Limits.SANBAIMAN, "sanbaiman")
        if (han >= 8) return BasicPointsResult(Limits.BAIMAN, "baiman")
        if (han >= 6) return BasicPointsResult(Limits.HANEMAN, "haneman")
        if (han >= 5) return BasicPointsResult(Limits.MANGAN, "mangan")

        val basic = (fu * 2.0.pow(han + 2)).toInt()
        if (rules.kiriageMangan) {
            if ((han == 4 && fu == 30) || (han == 3 && fu == 60)) {
                return BasicPointsResult(Limits.MANGAN, "mangan")
            }
        }
        if (basic > Limits.MANGAN) {
            return BasicPointsResult(Limits.MANGAN, "mangan")
        }
        return BasicPointsResult(basic, "none")
    }

    fun paymentsFor(basicPoints: Int, ctx: ScoreContext): PaymentsResult {
        if (basicPoints <= 0) {
            return PaymentsResult(0, TsumoPayment(0, 0, 0))
        }
        val dealerRon = ceil100(basicPoints * 6)
        val nonDealerRon = ceil100(basicPoints * 4)
        val dealerTsumoEach = ceil100(basicPoints * 2)
        val nonDealerTsumoDealer = ceil100(basicPoints * 2)
        val nonDealerTsumoOther = ceil100(basicPoints)
        val ron = if (ctx.isDealer) dealerRon else nonDealerRon

        val tsumo = if (ctx.isSanma) {
            if (ctx.sanmaTsumoLoss) {
                // 自摸损：少一家，只收另外2家
                if (ctx.isDealer) {
                    TsumoPayment(0, dealerTsumoEach, dealerTsumoEach * 2)
                } else {
                    TsumoPayment(nonDealerTsumoDealer, nonDealerTsumoOther, nonDealerTsumoDealer + nonDealerTsumoOther)
                }
            } else {
                // 自摸不损：将4人标准总额按2家分摊（各多出半份，向上取整至100）
                if (ctx.isDealer) {
                    val each = ceil100(basicPoints * 3)
                    TsumoPayment(0, each, each * 2)
                } else {
                    val dPay = ceil100(basicPoints * 2.5)
                    val oPay = ceil100(basicPoints * 1.5)
                    TsumoPayment(dPay, oPay, dPay + oPay)
                }
            }
        } else {
            if (ctx.isDealer) {
                TsumoPayment(0, dealerTsumoEach, dealerTsumoEach * 3)
            } else {
                TsumoPayment(nonDealerTsumoDealer, nonDealerTsumoOther, nonDealerTsumoDealer + nonDealerTsumoOther * 2)
            }
        }
        return PaymentsResult(ron, tsumo)
    }

    fun doraHanFor(fullCounts: IntArray, ctx: ScoreContext): DoraBreakdown {
        var dora = 0
        var ura = 0
        for (d in ctx.doraTiles) {
            if (d in 0 until TILE_COUNT) dora += fullCounts[d]
        }
        for (d in ctx.uraTiles) {
            if (d in 0 until TILE_COUNT) ura += fullCounts[d]
        }
        val aka = ctx.redFives?.let { max(it.total, it.man + it.pin + it.sou) } ?: 0
        val north = if (ctx.northDora > 0) ctx.northDora else 0
        val uraCounted = if (ctx.riichi || ctx.doubleRiichi) ura else 0
        return DoraBreakdown(
            dora = dora,
            ura = uraCounted,
            aka = aka,
            north = north,
            total = dora + uraCounted + aka + north,
        )
    }

    private fun evaluateCandidate(
        form: HandForm,
        handInfo: HandInfo,
        winTile: Int?,
        ctx: ScoreContext,
        rules: RulesConfig,
    ): List<CandidateScore> {
        val handClosed = handInfo.melds.all { !it.open }
        val fullCounts = handInfo.fullCounts
        val allMelds = form.melds
        val pair = form.pair
        val concealedMeldCount = if (form.type == HandFormType.STANDARD) allMelds.size - handInfo.melds.size else 0
        val concealedStartIndex = allMelds.size - concealedMeldCount

        val waits = if (form.type == HandFormType.STANDARD) {
            YakuDetector.standardWaits(allMelds, concealedStartIndex, pair, winTile, ctx)
        } else {
            listOf(WaitInfo(WaitType.SPECIAL, 0, null))
        }

        val results = mutableListOf<CandidateScore>()
        for (wait in waits) {
            val yakuman = YakuDetector.detectYakuman(
                form = form,
                allMelds = allMelds,
                pair = pair,
                fullCounts = fullCounts,
                handClosed = handClosed,
                melds = handInfo.melds,
                rules = rules,
                ctx = ctx,
                winTile = winTile,
                wait = wait,
            )
            if (yakuman.isNotEmpty()) {
                val totalUnits = yakuman.sumOf { it.units }
                val units = if (!rules.compositeYakuman) yakuman.maxOf { it.units } else totalUnits
                val basicPoints = Limits.YAKUMAN * units
                val payments = paymentsFor(basicPoints, ctx)
                results.add(
                    CandidateScore(
                        form = form,
                        wait = wait,
                        yakuman = yakuman,
                        yakumanUnits = units,
                        yakumanTotalUnits = totalUnits,
                        yaku = emptyList(),
                        yakuHan = units * 13,
                        dora = DoraBreakdown(),
                        han = units * 13,
                        fu = 25,
                        fuRaw = 25,
                        fuMessages = listOf("役满：不计算符数"),
                        fuItems = emptyList(),
                        limit = when {
                            units >= 6 -> "${units}x-yakuman"
                            units == 5 -> "quintuple-yakuman"
                            units == 4 -> "quadruple-yakuman"
                            units == 3 -> "triple-yakuman"
                            units == 2 -> "double-yakuman"
                            else -> "yakuman"
                        },
                        basicPoints = basicPoints,
                        points = payments,
                        isPinfu = false,
                    )
                )
                continue
            }

            val normal = YakuDetector.detectNormalYaku(
                form = form,
                allMelds = allMelds,
                pair = pair,
                fullCounts = fullCounts,
                handClosed = handClosed,
                rules = rules,
                ctx = ctx,
                wait = wait,
            )
            if (normal.yakuHan == 0) {
                results.add(
                    CandidateScore(
                        form = form,
                        wait = wait,
                        yakuman = emptyList(),
                        yakumanUnits = 0,
                        yakumanTotalUnits = 0,
                        yaku = emptyList(),
                        yakuHan = 0,
                        dora = DoraBreakdown(),
                        han = 0,
                        fu = 0,
                        fuRaw = 0,
                        fuMessages = emptyList(),
                        fuItems = emptyList(),
                        limit = "none",
                        basicPoints = 0,
                        points = paymentsFor(0, ctx),
                        isPinfu = normal.isPinfu,
                        noYaku = true,
                    )
                )
                continue
            }

            val fuRes = YakuDetector.computeFu(
                form = form,
                allMelds = allMelds,
                pair = pair,
                wait = wait,
                handClosed = handClosed,
                isPinfu = normal.isPinfu,
                ctx = ctx,
                rules = rules,
            )
            val effectiveCtx = if (ctx.redFives == null) ctx.copy(redFives = handInfo.redFives) else ctx
            val dora = doraHanFor(fullCounts, effectiveCtx)
            val han = normal.yakuHan + dora.total
            val bp = basicPointsFor(han, fuRes.fu, rules)
            val payments = paymentsFor(bp.basicPoints, ctx)
            results.add(
                CandidateScore(
                    form = form,
                    wait = wait,
                    yakuman = emptyList(),
                    yakumanUnits = 0,
                    yakumanTotalUnits = 0,
                    yaku = normal.yaku,
                    yakuHan = normal.yakuHan,
                    dora = dora,
                    han = han,
                    fu = fuRes.fu,
                    fuRaw = fuRes.fuRaw,
                    fuMessages = fuRes.fuMessages,
                    fuItems = fuRes.fuItems,
                    limit = bp.limit,
                    basicPoints = bp.basicPoints,
                    points = payments,
                    isPinfu = normal.isPinfu,
                )
            )
        }
        return results
    }

    private fun candidateValue(c: CandidateScore, ctx: ScoreContext): Long {
        if (c.noYaku) return -1L
        val payout = if (ctx.isTsumo) c.points.tsumo.total else c.points.ron
        return payout.toLong() * 10000L + c.han.toLong() * 100L + minOf(c.fu, 99).toLong()
    }

    fun score(
        hand: String,
        melds: List<Meld> = emptyList(),
        winTile: String? = null,
        ctx: ScoreContext = ScoreContext(),
        rules: RulesConfig = RulesConfig(),
    ): ScoreResult {
        val handInfo = Melds.normalizeHand(hand, melds)
        val winTileId = winTile?.let { Tiles.parseTile(it).tile }
        return scoreHandInfo(handInfo, winTileId, ctx, rules)
    }

    fun scoreTiles(
        tiles: List<Int>,
        melds: List<Meld> = emptyList(),
        winTile: Int? = null,
        redFives: RedFives = RedFives(),
        ctx: ScoreContext = ScoreContext(),
        rules: RulesConfig = RulesConfig(),
    ): ScoreResult {
        val handInfo = Melds.normalizeHandTiles(tiles, melds, redFives)
        return scoreHandInfo(handInfo, winTile, ctx, rules)
    }

    private fun scoreHandInfo(
        handInfo: HandInfo,
        winTileId: Int?,
        ctx: ScoreContext,
        rules: RulesConfig,
    ): ScoreResult {
        if (handInfo.effectiveTiles != 14) {
            return ScoreResult(
                valid = false,
                error = "和牌有效张数必须为14张（当前 ${handInfo.effectiveTiles} 张）",
            )
        }

        val forms = Melds.decomposeWinningHand(handInfo.concealed, handInfo.melds)
        if (forms.isEmpty()) {
            return ScoreResult(valid = false, error = "手牌不构成和牌牌型")
        }

        val candidates = mutableListOf<CandidateScore>()
        if (winTileId != null) {
            for (form in forms) {
                candidates.addAll(evaluateCandidate(form, handInfo, winTileId, ctx, rules))
            }
        } else {
            for (t in 0 until TILE_COUNT) {
                if (handInfo.fullCounts[t] > 0) {
                    for (form in forms) {
                        candidates.addAll(evaluateCandidate(form, handInfo, t, ctx, rules))
                    }
                }
            }
        }

        val validCandidates = candidates.filter { !it.noYaku }
        if (validCandidates.isEmpty()) {
            return ScoreResult(
                valid = false,
                noYaku = true,
                error = "牌型满足但无役（无役不能和牌）",
            )
        }

        val best = validCandidates.maxBy { candidateValue(it, ctx) }
        return buildResult(best, ctx)
    }

    private fun buildResult(best: CandidateScore, ctx: ScoreContext): ScoreResult {
        val isTsumo = ctx.isTsumo
        val basePts = best.points
        val honba = ctx.honba
        val kyoutaku = ctx.kyoutaku
        val sticks = kyoutaku * 1000

        var ronTotal = basePts.ron
        var tsumoDealerPay = basePts.tsumo.dealerPay
        var tsumoNonDealerPay = basePts.tsumo.nonDealerPay
        var tsumoTotal = basePts.tsumo.total

        val payerCount = if (ctx.isSanma) 2 else 3
        if (isTsumo) {
            if (ctx.isDealer) {
                tsumoNonDealerPay += honba * 100
                tsumoTotal = tsumoNonDealerPay * payerCount
            } else {
                tsumoDealerPay += honba * 100
                tsumoNonDealerPay += honba * 100
                tsumoTotal = tsumoDealerPay + tsumoNonDealerPay * (payerCount - 1)
            }
        } else {
            ronTotal += honba * payerCount * 100
        }

        val winnerTotal = if (isTsumo) tsumoTotal + sticks else ronTotal + sticks
        val yakuList = if (best.yakuman.isNotEmpty()) {
            best.yakuman.map { YakuItem(it.name, it.han) }
        } else {
            best.yaku
        }

        return ScoreResult(
            valid = true,
            isTsumo = isTsumo,
            isDealer = ctx.isDealer,
            han = best.han,
            yakuHan = best.yakuHan,
            doraHan = best.dora.total,
            dora = best.dora,
            fu = best.fu,
            fuRaw = best.fuRaw,
            fuMessages = best.fuMessages,
            fuItems = best.fuItems,
            yakuList = yakuList,
            yakuman = best.yakuman,
            yakumanUnits = best.yakumanUnits,
            limit = best.limit,
            basicPoints = best.basicPoints,
            points = basePts,
            settlement = SettlementResult(
                ronTotal = if (isTsumo) 0 else ronTotal,
                tsumoDealerPay = if (isTsumo) tsumoDealerPay else 0,
                tsumoNonDealerPay = if (isTsumo) tsumoNonDealerPay else 0,
                tsumoTotal = if (isTsumo) tsumoTotal else 0,
                honba = honba,
                riichiSticks = kyoutaku,
                winnerTotal = winnerTotal,
            ),
            waitType = best.wait.waitType,
            isPinfu = best.isPinfu,
            form = best.form,
        )
    }
}
