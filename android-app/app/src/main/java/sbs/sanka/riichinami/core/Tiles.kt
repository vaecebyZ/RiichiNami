package sbs.sanka.riichinami.core

const val TILE_COUNT = 34

data class RedFives(
    val man: Int = 0,
    val pin: Int = 0,
    val sou: Int = 0,
    val total: Int = man + pin + sou,
)

data class ParsedTiles(
    val tiles: List<Int>,
    val counts: IntArray,
    val redFives: RedFives,
)

data class ParsedTile(
    val tile: Int,
    val red: Boolean = false,
)

object Tiles {
    private val SUIT_CHARS = charArrayOf('m', 'p', 's')
    private val SUIT_NAMES = arrayOf("万", "筒", "索")
    private val WIND_NAMES = arrayOf("东", "南", "西", "北")
    private val DRAGON_NAMES = arrayOf("白", "发", "中")

    fun tileSuit(t: Int): Int = if (t < 27) t / 9 else -1

    fun tileRank(t: Int): Int = when {
        t < 27 -> (t % 9) + 1
        t <= 30 -> t - 27 + 1
        else -> t - 31 + 1
    }

    fun isNumber(t: Int): Boolean = t in 0 until 27
    fun isHonor(t: Int): Boolean = t in 27 until 34
    fun isWind(t: Int): Boolean = t in 27..30
    fun isDragon(t: Int): Boolean = t in 31..33
    fun isTerminal(t: Int): Boolean = t in 0 until 27 && (t % 9 == 0 || t % 9 == 8)
    fun isTerminalOrHonor(t: Int): Boolean = isTerminal(t) || isHonor(t)
    fun isSimple(t: Int): Boolean = t in 0 until 27 && t % 9 in 1..7
    fun isGreen(t: Int): Boolean = t == 19 || t == 20 || t == 21 || t == 23 || t == 25 || t == 32
    fun isRedFiveTile(t: Int): Boolean = t == 4 || t == 13 || t == 22

    fun tileToString(t: Int): String = when {
        t !in 0 until TILE_COUNT -> "?$t"
        t < 27 -> "${(t % 9) + 1}${SUIT_CHARS[t / 9]}"
        t <= 30 -> "${t - 27 + 1}z"
        else -> "${t - 31 + 5}z"
    }

    fun tileName(t: Int): String = when {
        t !in 0 until TILE_COUNT -> "?$t"
        t < 27 -> "${(t % 9) + 1}${SUIT_NAMES[t / 9]}"
        t <= 30 -> WIND_NAMES[t - 27]
        else -> DRAGON_NAMES[t - 31]
    }

    fun parseTilesDetailed(str: String): ParsedTiles {
        val tiles = mutableListOf<Int>()
        var manRed = 0
        var pinRed = 0
        var souRed = 0
        val cleaned = str.replace(Regex("\\s+"), "").lowercase()
        val digits = StringBuilder()

        for (ch in cleaned) {
            if (ch in '0'..'9') {
                digits.append(ch)
                continue
            }
            val suitIdx = "mps".indexOf(ch)
            when {
                ch == 'z' -> {
                    if (digits.isEmpty()) continue
                    for (d in digits.toString()) {
                        val n = d - '0'
                        require(n in 1..7) { "invalid honor tile ${d}z" }
                        tiles.add(27 + n - 1)
                    }
                    digits.clear()
                }
                suitIdx >= 0 -> {
                    if (digits.isEmpty()) continue
                    for (d in digits.toString()) {
                        val n = d - '0'
                        when (n) {
                            0 -> {
                                tiles.add(suitIdx * 9 + 4)
                                when (suitIdx) {
                                    0 -> manRed++
                                    1 -> pinRed++
                                    2 -> souRed++
                                }
                            }
                            in 1..9 -> tiles.add(suitIdx * 9 + n - 1)
                            else -> throw IllegalArgumentException("invalid tile $d$ch")
                        }
                    }
                    digits.clear()
                }
                else -> throw IllegalArgumentException("unexpected character \"$ch\" in tile string")
            }
        }
        require(digits.isEmpty()) { "tile string has trailing digits \"$digits\" without a suit" }
        val redFives = RedFives(man = manRed, pin = pinRed, sou = souRed, total = manRed + pinRed + souRed)
        return ParsedTiles(tiles = tiles, counts = countsFromTiles(tiles), redFives = redFives)
    }

    fun parseTiles(str: String): List<Int> = parseTilesDetailed(str).tiles

    fun countsFromTiles(tiles: List<Int>): IntArray {
        val c = IntArray(TILE_COUNT)
        for (t in tiles) {
            require(t in 0 until TILE_COUNT) { "invalid tile id $t" }
            c[t]++
        }
        return c
    }

    fun tilesFromCounts(counts: IntArray): List<Int> {
        val out = mutableListOf<Int>()
        for (i in 0 until TILE_COUNT) {
            repeat(counts[i]) { out.add(i) }
        }
        return out
    }

    fun doraFromIndicator(t: Int): Int = when {
        t < 27 -> {
            val suit = t / 9
            val rank0 = t % 9
            suit * 9 + ((rank0 + 1) % 9)
        }
        t <= 30 -> 27 + ((t - 27 + 1) % 4)
        else -> 31 + ((t - 31 + 1) % 3)
    }

    fun parseTile(t: String): ParsedTile {
        val trimmed = t.trim()
        val match = Regex("^([0-9])([mpsz])$", RegexOption.IGNORE_CASE).matchEntire(trimmed)
            ?: throw IllegalArgumentException("invalid tile \"$t\"")
        val n = match.groupValues[1].toInt()
        val s = match.groupValues[2].lowercase()
        if (s == "z") {
            require(n in 1..7) { "invalid honor tile \"$t\"" }
            return ParsedTile(tile = 27 + n - 1, red = false)
        }
        val suit = "mps".indexOf(s) * 9
        if (n == 0) return ParsedTile(tile = suit + 4, red = true)
        require(n in 1..9) { "invalid tile \"$t\"" }
        return ParsedTile(tile = suit + n - 1, red = false)
    }

    fun parseTile(t: Int): ParsedTile {
        require(t in 0 until TILE_COUNT) { "invalid tile id $t" }
        return ParsedTile(tile = t, red = false)
    }

    fun toWindTile(value: Any?, fallback: Int = 27): Int {
        if (value == null) return fallback
        if (value is Int) {
            return when (value) {
                in 0..3 -> 27 + value
                in 27..30 -> value
                else -> throw IllegalArgumentException("invalid wind $value")
            }
        }
        val key = value.toString().trim().lowercase()
        return when (key) {
            "e", "east", "东", "東" -> 27
            "s", "south", "南" -> 28
            "w", "west", "西" -> 29
            "n", "north", "北" -> 30
            else -> throw IllegalArgumentException("invalid wind \"$value\"")
        }
    }
}
