package sbs.sanka.riichinami.data

data class YakuEntry(
    val name: String,
    val jpName: String,
    val hanLabel: String,
    val category: String,
    val menzenOnly: Boolean,
    val kuiSagari: Boolean = false,
    val description: String,
    val example: String,
)

object YakuEncyclopedia {
    val entries: List<YakuEntry> = listOf(
        // 1番
        YakuEntry("立直", "リーチ", "1番", "1番", true, description = "门前清听牌后支付1000点立直棒宣告立直。", example = "234m 456p 789s 123s 88p"),
        YakuEntry("一发", "一発", "1番", "1番", true, description = "立直后在无人鸣牌的一巡内自摸或荣和。", example = "需配合立直"),
        YakuEntry("门前清自摸和", "門前清自摸和", "1番", "1番", true, description = "门前清状态下自摸和牌。", example = "123m 456p 789s 234s 55p"),
        YakuEntry("断幺九", "断幺九", "1番", "1番", false, description = "手牌全部由2~8的数牌组成，不含1、9和字牌（支持食断）。", example = "234m 456p 678s 333p 55s"),
        YakuEntry("平和", "平和", "1番", "1番", true, description = "门清、4组顺子、非役牌雀头、两面听牌。", example = "234m 456p 678s 23s 88p"),
        YakuEntry("一盃口", "一盃口", "1番", "1番", true, description = "门清状态下有两组完全相同的顺子。", example = "223344m 567p 789s 11z"),
        YakuEntry("役牌（白/发/中/自风/场风）", "役牌", "1番", "1番", false, description = "三元牌、场风或自风的刻子/杠子（连风牌计2番）。", example = "123m 456p 789s 555z 22p"),
        YakuEntry("岭上开花", "嶺上開花", "1番", "1番", false, description = "开杠后摸岭上牌自摸和牌。", example = "暗杠/明杠后补牌自摸"),
        YakuEntry("抢杠", "槍槓", "1番", "1番", false, description = "别家加杠时正好是自己的和牌张而荣和。", example = "荣和他人加杠牌"),
        YakuEntry("海底摸月", "海底摸月", "1番", "1番", false, description = "牌山最后一张牌自摸和牌。", example = "最后一张自摸"),
        YakuEntry("河底捞鱼", "河底撈魚", "1番", "1番", false, description = "牌局最后一张打出的牌荣和。", example = "最后一张荣和"),

        // 2番
        YakuEntry("两立直", "ダブルリーチ", "2番", "2番", true, description = "第一巡无人鸣牌的情况下即宣告立直。", example = "配牌即听牌"),
        YakuEntry("七对子", "七対子", "2番", "2番", true, description = "7组不同的对子组成（固定25符）。", example = "1133m 2244p 6688s 77z"),
        YakuEntry("对对和", "対々和", "2番", "2番", false, description = "4组面子全部为刻子或杠子。", example = "222m 555p 888s 111z 99s"),
        YakuEntry("三暗刻", "三暗刻", "2番", "2番", false, description = "包含3组暗刻（或暗杠），双碰荣和的刻子不算暗刻。", example = "111m 444p 777s 234s 55p"),
        YakuEntry("三色同顺", "三色同順", "2番（副露1番）", "2番", false, true, "万、筒、索三种花色各有数字相同的顺子。", example = "234m 234p 234s 789m 55z"),
        YakuEntry("一气通贯", "一気通貫", "2番（副露1番）", "2番", false, true, "同一种花色凑齐123、456、789三组顺子。", example = "123456789m 234p 55s"),
        YakuEntry("混全带幺九", "混全帯幺九", "2番（副露1番）", "2番", false, true, "所有面子（含顺子）和雀头都带有1、9或字牌。", example = "123m 789p 111s 999s 11z"),
        YakuEntry("三色同刻", "三色同刻", "2番", "2番", false, description = "万、筒、索各有相同数字的刻子。", example = "333m 333p 333s 456m 88p"),
        YakuEntry("三杠子", "三槓子", "2番", "2番", false, description = "一家开出3组杠子（明杠/暗杠均可）。", example = "1111m 4444p 7777s 234m 55z"),
        YakuEntry("小三元", "小三元", "2番", "2番", false, description = "白、发、中其中两组为刻子，另一组为雀头（另加2个役牌共4番）。", example = "555z 666z 77z 234m 567p"),
        YakuEntry("混老头", "混老頭", "2番", "2番", false, description = "全手牌仅由1、9和字牌组成（必复合对对和或七对子）。", example = "111m 999p 111s 111z 77z"),

        // 3~6番
        YakuEntry("混一色", "混一色", "3番（副露2番）", "3~6番", false, true, "只由一种数牌和字牌组成。", example = "123m 456m 999m 111z 55z"),
        YakuEntry("纯全带幺九", "純全帯幺九", "3番（副露2番）", "3~6番", false, true, "所有面子和雀头都带有1或9，且不含字牌。", example = "123m 789p 111s 789s 99m"),
        YakuEntry("二盃口", "二盃口", "3番", "3~6番", true, description = "门清状态下包含两组一盃口（不与七对子复合）。", example = "223344m 556677p 99s"),
        YakuEntry("流局满贯", "流し満貫", "满贯", "3~6番", false, description = "荒牌流局时，自己打出的所有舍牌均为幺九牌且未被他人吃碰杠过。", example = "流局特殊满贯"),
        YakuEntry("清一色", "清一色", "6番（副露5番）", "3~6番", false, true, "全部手牌只由同一种花色的数牌组成。", example = "1112345678999m 5m"),

        // 役满
        YakuEntry("天和", "天和", "役满", "役满", true, description = "庄家配牌14张直接和牌。", example = "庄家第一巡和牌"),
        YakuEntry("地和", "地和", "役满", "役满", true, description = "闲家在无人鸣牌的第一巡自摸和牌。", example = "闲家第一巡自摸"),
        YakuEntry("国士无双", "国士無双", "役满（十三面双倍）", "役满", true, description = "13种幺九牌各1张，再加其中任意1张成对。", example = "19m 19p 19s 1234567z + 1m"),
        YakuEntry("四暗刻", "四暗刻", "役满（单骑双倍）", "役满", true, description = "门清4组暗刻（单骑听牌时无论自摸荣和均为双倍役满）。", example = "111m 444p 777s 111z 55p"),
        YakuEntry("大三元", "大三元", "役满", "役满", false, description = "白、发、中三组全部为刻子或杠子。", example = "555z 666z 777z 234m 88p"),
        YakuEntry("小四喜", "小四喜", "役满", "役满", false, description = "东、南、西、北中三组为刻子/杠子，一组为雀头。", example = "111z 222z 333z 44z 567m"),
        YakuEntry("大四喜", "大四喜", "双倍役满", "役满", false, description = "东、南、西、北四组全部为刻子或杠子。", example = "111z 222z 333z 444z 55p"),
        YakuEntry("字一色", "字一色", "役满", "役满", false, description = "全手牌只由字牌（风牌与三元牌）组成。", example = "111z 222z 555z 666z 77z"),
        YakuEntry("绿一色", "緑一色", "役满", "役满", false, description = "全手牌只由2s、3s、4s、6s、8s和发组成。", example = "234s 234s 666s 88s 666z"),
        YakuEntry("清老头", "清老頭", "役满", "役满", false, description = "全手牌只由1和9的数牌刻子/雀头组成。", example = "111m 999m 111p 999s 11s"),
        YakuEntry("九莲宝灯", "九蓮宝灯", "役满（纯正双倍）", "役满", true, description = "门清同花色 1112345678999 加任意同花色1张。", example = "1112345678999m + 5m"),
        YakuEntry("四杠子", "四槓子", "役满", "役满", false, description = "一家开出4组杠子。", example = "1111m 4444p 7777s 1111z 55p"),
    )
}
