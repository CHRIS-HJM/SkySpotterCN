package com.skyspotter.cn.model

object RarityDatabase {

    private data class SpecialLivery(
        val title: String,
        val tier: RarityTier
    )

    // Curated China & China-visiting special liveries / iconic airframes
    private val specialRegistrations: Map<String, SpecialLivery> = mapOf(
        // Legendary iconic registrations
        "B-919A" to SpecialLivery("全球首架 C919", RarityTier.LEGENDARY),
        "B-2006" to SpecialLivery("国航 爱China 彩绘", RarityTier.LEGENDARY),
        "B-2479" to SpecialLivery("国航 B747-8", RarityTier.LEGENDARY),
        "B-2485" to SpecialLivery("国航 B747-8 洲际版", RarityTier.LEGENDARY),
        "B-2486" to SpecialLivery("国航 B747-8 洲际版", RarityTier.LEGENDARY),
        "B-2487" to SpecialLivery("国航 B747-8 洲际版", RarityTier.LEGENDARY),
        "JA381A" to SpecialLivery("全日空 蓝海龟 A380", RarityTier.LEGENDARY),
        "JA382A" to SpecialLivery("全日空 绿海龟 A380", RarityTier.LEGENDARY),
        "JA383A" to SpecialLivery("全日空 橙海龟 A380", RarityTier.LEGENDARY),

        // Epic special liveries (中国航司热门彩绘机)
        "B-2002" to SpecialLivery("东航 进博号 彩绘", RarityTier.EPIC),
        "B-2021" to SpecialLivery("东航 进博号 B77W", RarityTier.EPIC),
        "B-5976" to SpecialLivery("东航 玩具总动员 彩绘", RarityTier.EPIC),
        "B-6100" to SpecialLivery("东航 达菲联萌号", RarityTier.EPIC),
        "B-6507" to SpecialLivery("东航 迪士尼疯狂动物城", RarityTier.EPIC),
        "B-1316" to SpecialLivery("东航 迪士尼米奇米妮", RarityTier.EPIC),
        "B-8971" to SpecialLivery("东航 云南孔雀 彩绘", RarityTier.EPIC),
        "B-2035" to SpecialLivery("国航 微笑中国 彩绘", RarityTier.EPIC),
        "B-2047" to SpecialLivery("国航 锦绣湖北 彩绘", RarityTier.EPIC),
        "B-1083" to SpecialLivery("国航 冬奥冰雪号", RarityTier.EPIC),
        "B-5958" to SpecialLivery("国航 秀美四川 彩绘", RarityTier.EPIC),
        "B-6075" to SpecialLivery("国航 紫金号 彩绘", RarityTier.EPIC),
        "B-6076" to SpecialLivery("国航 紫宸号 彩绘", RarityTier.EPIC),
        "B-6091" to SpecialLivery("国航 星空联盟 彩绘", RarityTier.EPIC),
        "B-2007" to SpecialLivery("南航 进博号 彩绘", RarityTier.EPIC),
        "B-2099" to SpecialLivery("南航 荔枝号 彩绘", RarityTier.EPIC),
        "B-308T" to SpecialLivery("南航 老鼠爱大米/木棉", RarityTier.EPIC),
        "B-301D" to SpecialLivery("川航 大熊猫彩绘 A350", RarityTier.EPIC),
        "B-306N" to SpecialLivery("川航 成都大运号 A350", RarityTier.EPIC),
        "B-8690" to SpecialLivery("川航 大运号 A330", RarityTier.EPIC),
        "B-1356" to SpecialLivery("厦航 联合梦想号", RarityTier.EPIC),
        "B-2768" to SpecialLivery("厦航 联合国可持续发展", RarityTier.EPIC),
        "B-1115" to SpecialLivery("吉祥 炫彩花瓣 B787", RarityTier.EPIC),
        "B-209R" to SpecialLivery("吉祥 梦旅生花 B787", RarityTier.EPIC),
        "B-1540" to SpecialLivery("海航 功夫熊猫 彩绘", RarityTier.EPIC),
        "B-1546" to SpecialLivery("海航 海南自贸港 彩绘", RarityTier.EPIC),
        "B-6965" to SpecialLivery("深航 深圳号 彩绘", RarityTier.EPIC),
        "B-919C" to SpecialLivery("东航 C919 机队", RarityTier.EPIC),
        "B-919D" to SpecialLivery("东航 C919 机队", RarityTier.EPIC),
        "B-919E" to SpecialLivery("东航 C919 机队", RarityTier.EPIC),
        "B-919X" to SpecialLivery("国航 C919 机队", RarityTier.EPIC),
        "B-919J" to SpecialLivery("南航 C919 机队", RarityTier.EPIC),
        "JA873A" to SpecialLivery("全日空 R2-D2 星战彩绘", RarityTier.EPIC),
        "B-16703" to SpecialLivery("长荣 Hello Kitty 彩绘", RarityTier.EPIC),
        "B-KPB" to SpecialLivery("国泰 香港精神号", RarityTier.EPIC)
    )

    private val legendaryTypes: Map<String, String> = mapOf(
        "A124" to "安-124 巨型运输机",
        "A225" to "安-225",
        "A3ST" to "空客 大白鲸 Beluga",
        "A337" to "空客 超级大白鲸 BelugaXL",
        "BLCF" to "波音 梦想运输者 Dreamlifter",
        "MD11" to "麦道 MD-11 三发经典",
        "DC10" to "麦道 DC-10 三发经典",
        "IL96" to "伊尔-96 四发宽体",
        "T204" to "图-204 稀有机型",
        "B74S" to "波音 747SP 绝版经典"
    )

    private val epicTypes: Map<String, String> = mapOf(
        "A388" to "空客 A380 双层巨无霸",
        "B748" to "波音 747-8 空中皇后",
        "B744" to "波音 747-400 四发经典",
        "B742" to "波音 747-200 经典货机",
        "A346" to "空客 A340-600 四发铅笔",
        "A343" to "空客 A340-300 四发宽体",
        "A345" to "空客 A340-500",
        "C919" to "中国商飞 C919",
        "IL76" to "伊尔-76 民用大型货机",
        "A35K" to "空客 A350-1000 加长旗舰",
        "A339" to "空客 A330-900neo",
        "B778" to "波音 777-8",
        "B779" to "波音 777-9 旗舰"
    )

    private val rareTypes: Map<String, String> = mapOf(
        "B77W" to "波音 777-300ER 宽体",
        "B77L" to "波音 777-200LR / 货机",
        "B77F" to "波音 777F 大型货机",
        "B772" to "波音 777-200",
        "B78X" to "波音 787-10 梦想客机",
        "B789" to "波音 787-9 梦想客机",
        "B788" to "波音 787-8 梦想客机",
        "A359" to "空客 A350-900 墨镜侠",
        "A333" to "空客 A330-300 宽体",
        "A332" to "空客 A330-200 宽体",
        "B763" to "波音 767-300",
        "B764" to "波音 767-400",
        "B752" to "波音 757-200 铅笔货机",
        "B753" to "波音 757-300",
        "A306" to "空客 A300-600 经典货机",
        "GL7T" to "庞巴迪 环球 7500 公务机",
        "GLEX" to "庞巴迪 环球快车 公务机",
        "GLF6" to "湾流 G650 顶级公务机",
        "GA7C" to "湾流 G700 旗舰公务机",
        "GA6C" to "湾流 G600 公务机",
        "GA5C" to "湾流 G500 公务机",
        "FA8X" to "达索 猎鹰 8X 三发公务机",
        "FA7X" to "达索 猎鹰 7X 三发公务机",
        "B39M" to "波音 737 MAX 9",
        "A21N" to "空客 A321neo"
    )

    private val cargoTypes = setOf("A124", "A3ST", "A337", "BLCF", "MD11", "IL76", "B77F", "B744", "B748", "B763", "B752", "A306")
    private val bizjetTypes = setOf("GL7T", "GLEX", "GLF6", "GLF5", "GA7C", "GA6C", "GA5C", "FA8X", "FA7X", "CL60", "CL35", "C68A", "E55P", "LJ75")
    private val wideTypes = setOf("A388", "B748", "B744", "A346", "A343", "A35K", "A359", "A339", "A333", "A332", "B77W", "B77L", "B772", "B78X", "B789", "B788", "B763", "B764", "IL96")

    // Compliance filter: exclude military / sensitive airframes
    fun isCivilCompliant(dbFlags: Int, callsign: String, typeCode: String): Boolean {
        if ((dbFlags and 1) != 0) return false // military flag in ADS-B databases
        val cs = callsign.trim().uppercase()
        val tc = typeCode.trim().uppercase()
        val blockedTypePrefixes = listOf("F15", "F16", "F18", "F22", "F35", "J10", "J11", "J16", "J20", "Y20", "KJ", "H6", "C17", "C130", "KC135", "KC46", "P8", "E3", "E8", "B52", "B1", "B2", "RQ4", "MQ9")
        if (blockedTypePrefixes.any { tc == it || tc.startsWith(it) }) return false
        if (cs.startsWith("RCH") || cs.startsWith("CNV") || cs.startsWith("PLAF")) return false
        return true
    }

    fun classifySilhouette(typeCode: String, callsign: String): AircraftSilhouette {
        val tc = typeCode.trim().uppercase()
        if (tc in bizjetTypes) return AircraftSilhouette.BIZJET
        if (tc in cargoTypes && (callsign.startsWith("CKK") || callsign.startsWith("CAO") || callsign.startsWith("CSS") || callsign.startsWith("FDX") || callsign.startsWith("UPS") || callsign.startsWith("GTI") || callsign.startsWith("CLX") || tc in setOf("A124", "A3ST", "A337", "BLCF", "MD11", "IL76", "B77F", "A306"))) {
            return AircraftSilhouette.CARGO
        }
        if (tc in wideTypes || tc in cargoTypes) return AircraftSilhouette.QUAD_OR_WIDE
        return AircraftSilhouette.NARROW
    }

    fun assess(
        registration: String,
        typeCode: String,
        callsign: String,
        watchedIdentifiers: Set<String>
    ): RarityAssessment {
        val reg = registration.trim().uppercase()
        val tc = typeCode.trim().uppercase()
        val cs = callsign.trim().uppercase()

        // 1. User's personal watched list always promotes to Legendary
        val matchedWatch = watchedIdentifiers.firstOrNull { w ->
            val key = w.trim().uppercase()
            key.isNotEmpty() && (reg == key || tc == key || cs == key || (key.length >= 4 && reg.contains(key)))
        }

        val special = specialRegistrations[reg]
        if (matchedWatch != null) {
            val title = special?.title ?: legendaryTypes[tc] ?: epicTypes[tc] ?: rareTypes[tc] ?: "特别关注 · ${reg.ifBlank { cs }}"
            return RarityAssessment(
                tier = RarityTier.LEGENDARY,
                tagTitle = "★ $title",
                reason = "自选特别关注",
                isWatchedMatch = true
            )
        }

        // 2. Special registration / livery match
        if (special != null) {
            return RarityAssessment(
                tier = special.tier,
                tagTitle = special.title,
                reason = if (special.tier == RarityTier.LEGENDARY) "传奇特涂/标志性机架" else "热门特殊涂装"
            )
        }

        // 3. C919 registration heuristic (B-919x)
        if (reg.startsWith("B-919") || tc == "C919") {
            return RarityAssessment(
                tier = RarityTier.EPIC,
                tagTitle = "国产大飞机 C919",
                reason = "热门稀有机型"
            )
        }

        // 4. Legendary aircraft type
        legendaryTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.LEGENDARY,
                tagTitle = desc,
                reason = "全球极稀有机型"
            )
        }

        // 5. Epic aircraft type
        epicTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.EPIC,
                tagTitle = desc,
                reason = "四发/稀有机型"
            )
        }

        // 6. Rare aircraft type
        rareTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.RARE,
                tagTitle = desc,
                reason = "宽体/货机/公务机"
            )
        }

        // 7. Common narrow-body
        return RarityAssessment(
            tier = RarityTier.COMMON,
            tagTitle = null,
            reason = "常规民航客机"
        )
    }
}
