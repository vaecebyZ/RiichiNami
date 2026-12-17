package sbs.sanka.riichinami.game

import sbs.sanka.riichinami.core.ScoreResult

data class MultiRonEntry(
    val winnerIndex: Int,
    val scoreResult: ScoreResult,
    val declaredRiichiNow: Boolean = false,
)

class GameController(initialState: GameState = GameState()) {
    private val undoStack = ArrayDeque<GameState>()
    var state: GameState = initialState
        private set

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    private fun pushSnapshot() {
        undoStack.addLast(state)
        if (undoStack.size > 30) {
            undoStack.removeFirst()
        }
    }

    fun undo(): Boolean {
        val prev = undoStack.removeLastOrNull() ?: return false
        state = prev
        return true
    }

    fun switchMode(mode: PlayerMode) {
        if (state.mode == mode) return
        pushSnapshot()
        val s = state.settings
        state = GameState(
            mode = mode,
            settings = s,
            players = GameState.createInitialPlayers(mode, s, 0),
            lastActionSummary = "切换为${mode.label}",
        )
    }

    fun updateSettings(newSettings: GameSettings, resetMatch: Boolean = false) {
        pushSnapshot()
        if (resetMatch) {
            state = GameState(
                mode = state.mode,
                settings = newSettings,
                players = GameState.createInitialPlayers(state.mode, newSettings, 0),
                lastActionSummary = "已应用设置并重置对局",
            )
        } else {
            state = state.copy(settings = newSettings)
        }
    }

    fun resetMatch() {
        pushSnapshot()
        state = GameState(
            mode = state.mode,
            settings = state.settings,
            players = GameState.createInitialPlayers(state.mode, state.settings, 0),
            lastActionSummary = "重新开始半庄",
        )
    }

    fun setStartingDealer(dealerIndex: Int) {
        val count = state.players.size
        val validDealer = ((dealerIndex % count) + count) % count
        pushSnapshot()
        val voices = (0..3).shuffled()
        val updatedPlayers = state.players.mapIndexed { i, p ->
            val windIdx = (i - validDealer + count) % count
            p.copy(
                wind = WindSeat.fromIndex(windIdx),
                voiceIndex = voices[i],
            )
        }
        val seatLabel = when (validDealer) {
            0 -> "下方"
            1 -> "右方"
            2 -> "上方"
            else -> "左方"
        }
        state = state.copy(
            dealerIndex = validDealer,
            players = updatedPlayers,
            lastActionSummary = "抽风位：${seatLabel}为起家（东）",
        )
    }

    fun recordDiceRoll(d1: Int, d2: Int) {
        val count = state.players.size
        val sum = d1 + d2
        val openIdx = (state.dealerIndex + (sum - 1) % count) % count
        val openWind = state.players[openIdx].wind.label
        state = state.copy(
            lastActionSummary = "掷骰子：$d1 + $d2 = $sum（${openWind}家开门）",
        )
    }

    fun toggleRiichi(playerIndex: Int) {
        val p = state.players.getOrNull(playerIndex) ?: return
        if (state.isGameOver || p.isRiichi) return
        pushSnapshot()
        val updated = state.players.map {
            if (it.index == playerIndex) {
                it.copy(
                    points = it.points - 1000,
                    isRiichi = true,
                    totalLost = it.totalLost + 1000,
                )
            } else {
                it
            }
        }
        state = state.copy(
            players = updated,
            riichiSticks = state.riichiSticks + 1,
            lastActionSummary = "${p.wind.label}家立直（-1000）",
        )
    }

    fun incrementNukiNorth(playerIndex: Int) {
        if (state.mode != PlayerMode.THREE_PLAYER || state.isGameOver) return
        val p = state.players.getOrNull(playerIndex) ?: return
        val totalNuki = state.players.sumOf { it.nukiNorthCount }
        if (p.nukiNorthCount >= 4 || totalNuki >= 4) return
        pushSnapshot()
        val updated = state.players.map {
            if (it.index == playerIndex) it.copy(nukiNorthCount = it.nukiNorthCount + 1) else it
        }
        state = state.copy(
            players = updated,
            lastActionSummary = "${p.wind.label}家拔北（共 ${p.nukiNorthCount + 1} 枚）",
        )
    }

    fun applyWin(
        winnerIndex: Int,
        loserIndex: Int?,
        scoreResult: ScoreResult,
        declaredRiichiNow: Boolean = false,
    ) {
        if (!scoreResult.valid || state.isGameOver) return
        pushSnapshot()

        val deltas = IntArray(state.players.size)
        if (declaredRiichiNow) {
            deltas[winnerIndex] -= 1000
        }
        val s = scoreResult.settlement
        if (scoreResult.isTsumo) {
            deltas[winnerIndex] += s.winnerTotal
            for (i in state.players.indices) {
                if (i == winnerIndex) continue
                val pay = if (i == state.dealerIndex) s.tsumoDealerPay else s.tsumoNonDealerPay
                deltas[i] -= pay
            }
        } else if (loserIndex != null && loserIndex != winnerIndex) {
            deltas[winnerIndex] += s.winnerTotal
            deltas[loserIndex] -= s.ronTotal
        }

        val updatedPlayers = state.players.mapIndexed { idx, p ->
            val d = deltas[idx]
            p.copy(
                points = p.points + d,
                isRiichi = false,
                nukiNorthCount = 0,
                lastDelta = d,
                totalGained = p.totalGained + (if (d > 0) d else 0),
                totalLost = p.totalLost + (if (d < 0) -d else 0),
            )
        }

        val isDealerWin = winnerIndex == state.dealerIndex
        val summary = "${state.players[winnerIndex].wind.label}家${if (scoreResult.isTsumo) "自摸" else "荣和"} +${s.winnerTotal}点"

        advanceRound(
            players = updatedPlayers,
            riichiSticks = 0,
            renchan = isDealerWin,
            incrementHonbaOnRotate = false,
            summary = summary,
            transferEventId = state.transferEventId + 1,
        )
    }

    fun applyMultiRon(
        loserIndex: Int,
        entries: List<MultiRonEntry>,
    ) {
        if (state.isGameOver) return
        val validEntries = entries
            .filter { it.scoreResult.valid && !it.scoreResult.isTsumo && it.winnerIndex != loserIndex }
            .distinctBy { it.winnerIndex }
        if (validEntries.isEmpty()) return
        if (validEntries.size == 1) {
            val single = validEntries.first()
            applyWin(
                winnerIndex = single.winnerIndex,
                loserIndex = loserIndex,
                scoreResult = single.scoreResult,
                declaredRiichiNow = single.declaredRiichiNow,
            )
            return
        }

        pushSnapshot()
        val count = state.players.size
        val deltas = IntArray(count)
        var extraSticks = 0
        for (entry in validEntries) {
            if (entry.declaredRiichiNow) {
                deltas[entry.winnerIndex] -= 1000
                extraSticks += 1
            }
        }
        val totalSticksPoints = (state.riichiSticks + extraSticks) * 1000
        val payerCount = if (state.mode == PlayerMode.THREE_PLAYER) 2 else 3
        val honbaBonus = state.honba * payerCount * 100

        // 离放铳者逆时针最近的和牌者为头跳，独得立直棒与本场费
        val orderedEntries = validEntries.sortedBy { (it.winnerIndex - loserIndex + count) % count }
        val headBumpWinner = orderedEntries.first().winnerIndex

        for (entry in orderedEntries) {
            val baseRon = entry.scoreResult.points.ron
            val isHeadBump = entry.winnerIndex == headBumpWinner
            val winnerGain = baseRon + if (isHeadBump) totalSticksPoints + honbaBonus else 0
            val loserPay = baseRon + if (isHeadBump) honbaBonus else 0
            deltas[entry.winnerIndex] += winnerGain
            deltas[loserIndex] -= loserPay
        }

        val updatedPlayers = state.players.mapIndexed { idx, p ->
            val d = deltas[idx]
            p.copy(
                points = p.points + d,
                isRiichi = false,
                nukiNorthCount = 0,
                lastDelta = d,
                totalGained = p.totalGained + (if (d > 0) d else 0),
                totalLost = p.totalLost + (if (d < 0) -d else 0),
            )
        }

        val renchan = orderedEntries.any { it.winnerIndex == state.dealerIndex }
        val ronLabel = if (orderedEntries.size >= 3) "三响" else "双响"
        val winnersNames = orderedEntries.joinToString("・") { "${state.players[it.winnerIndex].wind.label}家" }
        val summary = "$winnersNames $ronLabel（${state.players[loserIndex].wind.label}家放铳）"

        advanceRound(
            players = updatedPlayers,
            riichiSticks = 0,
            renchan = renchan,
            incrementHonbaOnRotate = false,
            summary = summary,
            transferEventId = state.transferEventId + 1,
        )
    }

    fun applyRyuukyoku(tenpaiIndices: Set<Int>, nagashiManganIndices: Set<Int>) {
        if (state.isGameOver) return
        pushSnapshot()

        val count = state.players.size
        val deltas = IntArray(count)

        if (nagashiManganIndices.isNotEmpty()) {
            for (winner in nagashiManganIndices) {
                val isDealer = winner == state.dealerIndex
                if (isDealer) {
                    val payEach = 4000
                    deltas[winner] += payEach * (count - 1)
                    for (i in 0 until count) if (i != winner) deltas[i] -= payEach
                } else {
                    for (i in 0 until count) {
                        if (i == winner) continue
                        val pay = if (i == state.dealerIndex) 4000 else 2000
                        deltas[i] -= pay
                        deltas[winner] += pay
                    }
                }
            }
        } else {
            val tenpaiCount = tenpaiIndices.size
            if (tenpaiCount in 1 until count) {
                val totalPool = if (state.mode == PlayerMode.FOUR_PLAYER) 3000 else 2000
                val gain = totalPool / tenpaiCount
                val loss = totalPool / (count - tenpaiCount)
                for (i in 0 until count) {
                    deltas[i] += if (i in tenpaiIndices) gain else -loss
                }
            }
        }

        val updatedPlayers = state.players.mapIndexed { idx, p ->
            val d = deltas[idx]
            p.copy(
                points = p.points + d,
                isRiichi = false,
                nukiNorthCount = 0,
                lastDelta = d,
                totalGained = p.totalGained + (if (d > 0) d else 0),
                totalLost = p.totalLost + (if (d < 0) -d else 0),
            )
        }

        val dealerTenpai = state.dealerIndex in tenpaiIndices
        val summary = if (nagashiManganIndices.isNotEmpty()) {
            "流局满贯结算"
        } else {
            "流局（${tenpaiIndices.size}家听牌）"
        }

        advanceRound(
            players = updatedPlayers,
            riichiSticks = state.riichiSticks,
            renchan = dealerTenpai,
            incrementHonbaOnRotate = true,
            summary = summary,
            transferEventId = state.transferEventId + 1,
        )
    }

    private fun advanceRound(
        players: List<PlayerState>,
        riichiSticks: Int,
        renchan: Boolean,
        incrementHonbaOnRotate: Boolean,
        summary: String,
        transferEventId: Int,
    ) {
        val count = players.size
        val tobi = state.settings.tobiEndsGame && players.any { it.points < 0 }
        if (tobi) {
            state = state.copy(
                players = players,
                riichiSticks = riichiSticks,
                isGameOver = true,
                gameOverReason = "有玩家点数低于 0（击飞结束）",
                lastActionSummary = summary,
                transferEventId = transferEventId,
            )
            return
        }

        if (renchan) {
            state = state.copy(
                players = players,
                riichiSticks = riichiSticks,
                honba = state.honba + 1,
                lastActionSummary = "$summary（连庄）",
                transferEventId = transferEventId,
            )
            return
        }

        var nextRoundNum = state.roundNumber + 1
        var nextRoundWind = state.roundWind
        var nextDealer = (state.dealerIndex + 1) % count
        var gameOver = false
        var reason = ""

        if (nextRoundNum > count) {
            nextRoundNum = 1
            if (nextRoundWind == WindSeat.EAST) {
                nextRoundWind = WindSeat.SOUTH
            } else {
                gameOver = true
                reason = "半庄结束（南场完结）"
            }
        }

        val rotatedPlayers = if (!gameOver) {
            players.mapIndexed { i, p ->
                val windIdx = (i - nextDealer + count) % count
                p.copy(wind = WindSeat.fromIndex(windIdx))
            }
        } else {
            players
        }

        state = state.copy(
            roundWind = nextRoundWind,
            roundNumber = if (gameOver) state.roundNumber else nextRoundNum,
            honba = if (incrementHonbaOnRotate) state.honba + 1 else 0,
            riichiSticks = riichiSticks,
            dealerIndex = if (gameOver) state.dealerIndex else nextDealer,
            players = rotatedPlayers,
            isGameOver = gameOver,
            gameOverReason = reason,
            lastActionSummary = summary,
            transferEventId = transferEventId,
        )
    }
}
