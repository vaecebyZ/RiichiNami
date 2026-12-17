package sbs.sanka.riichinami.core

import kotlin.math.max
import kotlin.math.min

data class ShantenResult(
    val standard: Int,
    val chiitoi: Int?,
    val kokushi: Int?,
    val best: Int,
    val bestType: String,
)

object Shanten {
    fun standardShanten(counts: IntArray, openMelds: Int = 0): Int {
        val maxMelds = 4 - openMelds
        val c = counts.copyOf()
        var best = 8 - 2 * openMelds

        fun dfs(idxStart: Int, melds: Int, taatsu: Int, pair: Int) {
            val cappedTaatsu = min(taatsu, maxMelds - melds)
            val shanten = 8 - 2 * (openMelds + melds) - cappedTaatsu - pair
            if (shanten < best) best = shanten

            var idx = idxStart
            while (idx < TILE_COUNT && c[idx] == 0) idx++
            if (idx >= TILE_COUNT) return
            if (melds + openMelds >= 4) return

            if (c[idx] >= 3) {
                c[idx] -= 3
                dfs(idx, melds + 1, taatsu, pair)
                c[idx] += 3
            }
            if (idx < 27 && idx % 9 <= 6 && c[idx + 1] > 0 && c[idx + 2] > 0) {
                c[idx]--
                c[idx + 1]--
                c[idx + 2]--
                dfs(idx, melds + 1, taatsu, pair)
                c[idx]++
                c[idx + 1]++
                c[idx + 2]++
            }
            if (pair == 0 && c[idx] >= 2) {
                c[idx] -= 2
                dfs(idx, melds, taatsu, 1)
                c[idx] += 2
            }
            if (c[idx] >= 2) {
                c[idx] -= 2
                dfs(idx, melds, taatsu + 1, pair)
                c[idx] += 2
            }
            if (idx < 27 && idx % 9 <= 7 && c[idx + 1] > 0) {
                c[idx]--
                c[idx + 1]--
                dfs(idx, melds, taatsu + 1, pair)
                c[idx]++
                c[idx + 1]++
            }
            if (idx < 27 && idx % 9 <= 6 && c[idx + 2] > 0) {
                c[idx]--
                c[idx + 2]--
                dfs(idx, melds, taatsu + 1, pair)
                c[idx]++
                c[idx + 2]++
            }

            val saved = c[idx]
            c[idx] = 0
            dfs(idx + 1, melds, taatsu, pair)
            c[idx] = saved
        }

        dfs(0, 0, 0, 0)
        return best
    }

    fun chiitoiShanten(counts: IntArray): Int {
        var pairs = 0
        var kinds = 0
        for (i in 0 until TILE_COUNT) {
            if (counts[i] > 0) kinds++
            if (counts[i] >= 2) pairs++
        }
        return 6 - pairs + max(0, 7 - kinds)
    }

    fun kokushiShanten(counts: IntArray): Int {
        var kinds = 0
        var hasPair = 0
        for (i in 0 until TILE_COUNT) {
            if (!Tiles.isTerminalOrHonor(i)) continue
            if (counts[i] > 0) kinds++
            if (counts[i] >= 2) hasPair = 1
        }
        return 13 - kinds - hasPair
    }

    fun shantenOf(counts: IntArray, openMelds: Int = 0): ShantenResult {
        val standard = standardShanten(counts, openMelds)
        if (openMelds > 0) {
            return ShantenResult(standard, null, null, standard, "standard")
        }
        val chiitoi = chiitoiShanten(counts)
        val kokushi = kokushiShanten(counts)
        var bestType = "standard"
        var best = standard
        if (chiitoi < best) {
            best = chiitoi
            bestType = "chiitoi"
        }
        if (kokushi < best) {
            best = kokushi
            bestType = "kokushi"
        }
        return ShantenResult(standard, chiitoi, kokushi, best, bestType)
    }

    fun calcShanten(hand: String, melds: List<Meld> = emptyList()): ShantenResult {
        val info = Melds.normalizeHand(hand, melds)
        return shantenOf(info.concealed, info.melds.size)
    }

    fun getWaits(hand: String, melds: List<Meld> = emptyList()): List<Int> {
        val info = Melds.normalizeHand(hand, melds)
        if (info.effectiveTiles != 13) return emptyList()
        val waits = mutableListOf<Int>()
        for (t in 0 until TILE_COUNT) {
            if (info.fullCounts[t] >= 4) continue
            val trial = info.concealed.copyOf()
            trial[t]++
            if (Melds.decomposeWinningHand(trial, info.melds).isNotEmpty()) {
                waits.add(t)
            }
        }
        return waits
    }
}
