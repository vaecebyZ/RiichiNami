package sbs.sanka.riichinami.core

enum class MeldType { PON, CHI, KAN }

data class Meld(
    val type: MeldType,
    val tiles: List<Int>,
    val open: Boolean = true,
)

enum class HandFormType { STANDARD, CHIITOI, KOKUSHI }

data class HandForm(
    val type: HandFormType,
    val pair: Int?,
    val melds: List<Meld>,
)

data class HandInfo(
    val fullCounts: IntArray,
    val concealed: IntArray,
    val concealedTotal: Int,
    val melds: List<Meld>,
    val kanCount: Int,
    val totalPhysical: Int,
    val effectiveTiles: Int,
    val redFives: RedFives,
)

object Melds {
    val TERMINALS = intArrayOf(0, 8, 9, 17, 18, 26)

    fun parseMeld(str: String, open: Boolean = true): Meld {
        val tiles = Tiles.parseTilesDetailed(str).tiles.sorted()
        return buildMeld(tiles, open, declaredType = null)
    }

    fun parseMeld(meld: Meld): Meld {
        val sorted = meld.tiles.sorted()
        return buildMeld(sorted, meld.open, declaredType = meld.type)
    }

    private fun buildMeld(tiles: List<Int>, open: Boolean, declaredType: MeldType?): Meld {
        require(tiles.all { it in 0 until TILE_COUNT }) { "meld contains invalid tile ids" }
        val type = when (tiles.size) {
            4 -> {
                require(tiles.all { it == tiles[0] }) { "a kan must consist of four identical tiles" }
                MeldType.KAN
            }
            3 -> {
                when {
                    tiles.all { it == tiles[0] } -> MeldType.PON
                    tiles.all { Tiles.isNumber(it) } &&
                        tiles[0] / 9 == tiles[2] / 9 &&
                        tiles[1] == tiles[0] + 1 &&
                        tiles[2] == tiles[0] + 2 &&
                        tiles[0] % 9 <= 6 -> MeldType.CHI
                    else -> throw IllegalArgumentException("3-tile meld must be a triplet or a same-suit sequence")
                }
            }
            else -> throw IllegalArgumentException("meld must contain 3 or 4 tiles")
        }
        if (declaredType != null) {
            require(declaredType == type) { "declared meld type $declaredType does not match tiles ($type)" }
        }
        if (type != MeldType.KAN && !open) {
            throw IllegalArgumentException("only concealed kans may be listed as closed melds")
        }
        return Meld(type = type, tiles = tiles, open = if (type == MeldType.KAN) open else true)
    }

    fun normalizeHand(handStr: String, meldsInput: List<Meld> = emptyList()): HandInfo {
        val p = Tiles.parseTilesDetailed(handStr)
        return normalizeHandCounts(p.counts, meldsInput, p.redFives)
    }

    fun normalizeHandTiles(tiles: List<Int>, meldsInput: List<Meld> = emptyList(), redFives: RedFives = RedFives()): HandInfo {
        val counts = if (tiles.size == TILE_COUNT && tiles.all { it >= 0 }) {
            // Ambiguous if caller passed 34-count array vs 34-tile list; prefer explicit normalizeHandCounts for counts.
            Tiles.countsFromTiles(tiles)
        } else {
            Tiles.countsFromTiles(tiles)
        }
        return normalizeHandCounts(counts, meldsInput, redFives)
    }

    fun normalizeHandCounts(fullCountsInput: IntArray, meldsInput: List<Meld> = emptyList(), redFives: RedFives = RedFives()): HandInfo {
        require(fullCountsInput.size == TILE_COUNT) { "counts must have length $TILE_COUNT" }
        val fullCounts = fullCountsInput.copyOf()
        for (i in 0 until TILE_COUNT) {
            require(fullCounts[i] >= 0) { "counts must be non-negative" }
            require(fullCounts[i] <= 4) { "tile $i appears more than 4 times" }
        }

        val melds = meldsInput.map { parseMeld(it) }
        val concealed = fullCounts.copyOf()
        for (m in melds) {
            for (t in m.tiles) {
                require(concealed[t] > 0) { "meld uses more copies of tile $t than exist in hand" }
                concealed[t]--
            }
        }
        val totalPhysical = fullCounts.sum()
        val kanCount = melds.count { it.type == MeldType.KAN }
        val effectiveTiles = totalPhysical - kanCount
        val concealedTotal = concealed.sum()
        require(concealedTotal == effectiveTiles - 3 * melds.size) { "hand/meld tile count mismatch" }

        return HandInfo(
            fullCounts = fullCounts,
            concealed = concealed,
            concealedTotal = concealedTotal,
            melds = melds,
            kanCount = kanCount,
            totalPhysical = totalPhysical,
            effectiveTiles = effectiveTiles,
            redFives = redFives,
        )
    }

    fun decomposeStandard(counts: IntArray): List<HandForm> {
        val forms = mutableListOf<HandForm>()
        val total = counts.sum()
        if ((total - 2) % 3 != 0 || total < 2) return forms
        val meldCount = (total - 2) / 3
        if (meldCount !in 0..4) return forms

        fun collect(c: IntArray, melds: MutableList<Meld>, pair: Int) {
            var i = 0
            while (i < TILE_COUNT && c[i] == 0) i++
            if (i == TILE_COUNT) {
                forms.add(HandForm(HandFormType.STANDARD, pair, melds.map { it.copy(tiles = it.tiles.toList()) }))
                return
            }
            if (c[i] >= 3) {
                c[i] -= 3
                melds.add(Meld(MeldType.PON, listOf(i, i, i), open = false))
                collect(c, melds, pair)
                melds.removeAt(melds.lastIndex)
                c[i] += 3
            }
            if (i < 27 && i % 9 <= 6 && c[i + 1] > 0 && c[i + 2] > 0) {
                c[i]--
                c[i + 1]--
                c[i + 2]--
                melds.add(Meld(MeldType.CHI, listOf(i, i + 1, i + 2), open = false))
                collect(c, melds, pair)
                melds.removeAt(melds.lastIndex)
                c[i]++
                c[i + 1]++
                c[i + 2]++
            }
        }

        for (pair in 0 until TILE_COUNT) {
            if (counts[pair] < 2) continue
            val c = counts.copyOf()
            c[pair] -= 2
            collect(c, mutableListOf(), pair)
        }
        return forms
    }

    fun isChiitoi(counts: IntArray): Boolean {
        var total = 0
        var pairs = 0
        for (i in 0 until TILE_COUNT) {
            total += counts[i]
            when (counts[i]) {
                2 -> pairs++
                0 -> Unit
                else -> return false
            }
        }
        return total == 14 && pairs == 7
    }

    fun isKokushi(counts: IntArray): Boolean {
        var total = 0
        var kinds = 0
        var pair = false
        for (i in 0 until TILE_COUNT) {
            total += counts[i]
            if (i in TERMINALS || i >= 27) {
                if (counts[i] > 0) kinds++
                if (counts[i] == 2) pair = true
                else if (counts[i] != 0 && counts[i] != 1) return false
            } else if (counts[i] > 0) {
                return false
            }
        }
        return total == 14 && kinds == 13 && pair
    }

    fun decomposeWinningHand(concealed: IntArray, melds: List<Meld> = emptyList()): List<HandForm> {
        val forms = mutableListOf<HandForm>()
        val concealedTotal = concealed.sum()
        if (concealedTotal != 14 - 3 * melds.size) return forms

        val std = decomposeStandard(concealed)
        for (f in std) {
            forms.add(
                HandForm(
                    type = HandFormType.STANDARD,
                    pair = f.pair,
                    melds = melds.map { it.copy(tiles = it.tiles.toList()) } + f.melds,
                )
            )
        }
        if (melds.isEmpty()) {
            if (isChiitoi(concealed)) forms.add(HandForm(HandFormType.CHIITOI, pair = null, melds = emptyList()))
            if (isKokushi(concealed)) forms.add(HandForm(HandFormType.KOKUSHI, pair = null, melds = emptyList()))
        }
        return forms
    }
}
