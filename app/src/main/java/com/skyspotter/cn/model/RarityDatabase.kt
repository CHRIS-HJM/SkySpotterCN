package com.skyspotter.cn.model

object RarityDatabase {

    private data class SpecialLivery(
        val title: String,
        val tier: RarityTier
    )

    // Curated China & China-visiting special liveries (no nicknames, clean official names only)
    private val specialRegistrations: Map<String, SpecialLivery> = mapOf(
        // Legendary iconic registrations
        "B-919A" to SpecialLivery("C919 首架机", RarityTier.LEGENDARY),
        "B-2006" to SpecialLivery("国航 爱China 彩绘 · B777-300ER", RarityTier.LEGENDARY),
        "B-2479" to SpecialLivery("国航 波音 747-8", RarityTier.LEGENDARY),
        "B-2485" to SpecialLivery("国航 波音 747-8", RarityTier.LEGENDARY),
        "B-2486" to SpecialLivery("国航 波音 747-8", RarityTier.LEGENDARY),
        "B-2487" to SpecialLivery("国航 波音 747-8", RarityTier.LEGENDARY),
        "JA381A" to SpecialLivery("全日空 A380-800 彩绘", RarityTier.LEGENDARY),
        "JA382A" to SpecialLivery("全日空 A380-800 彩绘", RarityTier.LEGENDARY),
        "JA383A" to SpecialLivery("全日空 A380-800 彩绘", RarityTier.LEGENDARY),

        // Epic special liveries
        "B-2002" to SpecialLivery("东航 进博号 · B777-300ER", RarityTier.EPIC),
        "B-2021" to SpecialLivery("东航 进博号 · B777-300ER", RarityTier.EPIC),
        "B-5976" to SpecialLivery("东航 玩具总动员彩绘 · A330-300", RarityTier.EPIC),
        "B-6100" to SpecialLivery("东航 达菲联萌号 · A330-300", RarityTier.EPIC),
        "B-6507" to SpecialLivery("东航 疯狂动物城彩绘 · A330-300", RarityTier.EPIC),
        "B-1316" to SpecialLivery("东航 米奇米妮彩绘 · B737-800", RarityTier.EPIC),
        "B-8971" to SpecialLivery("东航 云南孔雀彩绘 · B787-9", RarityTier.EPIC),
        "B-2035" to SpecialLivery("国航 微笑中国彩绘 · B777-300ER", RarityTier.EPIC),
        "B-2047" to SpecialLivery("国航 锦绣湖北彩绘 · B777-300ER", RarityTier.EPIC),
        "B-1083" to SpecialLivery("国航 冬奥冰雪号 · A350-900", RarityTier.EPIC),
        "B-5958" to SpecialLivery("国航 秀美四川彩绘 · A330-300", RarityTier.EPIC),
        "B-6075" to SpecialLivery("国航 紫金号 · A330-200", RarityTier.EPIC),
        "B-6076" to SpecialLivery("国航 紫宸号 · A330-200", RarityTier.EPIC),
        "B-6091" to SpecialLivery("国航 星空联盟涂装 · A330-200", RarityTier.EPIC),
        "B-2007" to SpecialLivery("南航 进博号 · B777-300ER", RarityTier.EPIC),
        "B-2099" to SpecialLivery("南航 荔枝号 · B777-300ER", RarityTier.EPIC),
        "B-308T" to SpecialLivery("南航 特别涂装 · A350-900", RarityTier.EPIC),
        "B-301D" to SpecialLivery("川航 大熊猫彩绘 · A350-900", RarityTier.EPIC),
        "B-306N" to SpecialLivery("川航 成都大运号 · A350-900", RarityTier.EPIC),
        "B-8690" to SpecialLivery("川航 大运号 · A330-300", RarityTier.EPIC),
        "B-1356" to SpecialLivery("厦航 联合梦想号 · B787-9", RarityTier.EPIC),
        "B-2768" to SpecialLivery("厦航 联合国主题彩绘 · B787-8", RarityTier.EPIC),
        "B-1115" to SpecialLivery("吉祥 炫彩花瓣 · B787-9", RarityTier.EPIC),
        "B-209R" to SpecialLivery("吉祥 梦旅生花 · B787-9", RarityTier.EPIC),
        "B-1540" to SpecialLivery("海航 功夫熊猫彩绘 · B787-9", RarityTier.EPIC),
        "B-1546" to SpecialLivery("海航 海南自贸港彩绘 · B787-9", RarityTier.EPIC),
        "B-6965" to SpecialLivery("深航 深圳号 · A330-300", RarityTier.EPIC),
        "B-919C" to SpecialLivery("中国商飞 C919", RarityTier.EPIC),
        "B-919D" to SpecialLivery("中国商飞 C919", RarityTier.EPIC),
        "B-919E" to SpecialLivery("中国商飞 C919", RarityTier.EPIC),
        "B-919X" to SpecialLivery("中国商飞 C919", RarityTier.EPIC),
        "B-919J" to SpecialLivery("中国商飞 C919", RarityTier.EPIC),
        "JA873A" to SpecialLivery("全日空 R2-D2 彩绘 · B787-9", RarityTier.EPIC),
        "B-16703" to SpecialLivery("长荣 Hello Kitty 彩绘 · B777-300ER", RarityTier.EPIC),
        "B-KPB" to SpecialLivery("国泰 香港精神号 · B777-300ER", RarityTier.EPIC)
    )

    // Clean model names ONLY — no nicknames
    private val legendaryTypes: Map<String, String> = mapOf(
        "A124" to "安-124",
        "A225" to "安-225",
        "A3ST" to "空客 A300-600ST",
        "A337" to "空客 A330-743L",
        "BLCF" to "波音 747-400LCF",
        "MD11" to "麦道 MD-11",
        "DC10" to "麦道 DC-10",
        "IL96" to "伊尔-96",
        "T204" to "图-204",
        "B74S" to "波音 747SP"
    )

    private val epicTypes: Map<String, String> = mapOf(
        "A388" to "空客 A380-800",
        "B748" to "波音 747-8",
        "B744" to "波音 747-400",
        "B742" to "波音 747-200",
        "A346" to "空客 A340-600",
        "A343" to "空客 A340-300",
        "A345" to "空客 A340-500",
        "C919" to "中国商飞 C919",
        "IL76" to "伊尔-76",
        "A35K" to "空客 A350-1000",
        "A339" to "空客 A330-900",
        "A338" to "空客 A330-800",
        "B778" to "波音 777-8",
        "B779" to "波音 777-9"
    )

    private val rareTypes: Map<String, String> = mapOf(
        "B77W" to "波音 777-300ER",
        "B77L" to "波音 777-200LR",
        "B77F" to "波音 777F",
        "B772" to "波音 777-200",
        "B773" to "波音 777-300",
        "B78X" to "波音 787-10",
        "B789" to "波音 787-9",
        "B788" to "波音 787-8",
        "A359" to "空客 A350-900",
        "A333" to "空客 A330-300",
        "A332" to "空客 A330-200",
        "B763" to "波音 767-300",
        "B764" to "波音 767-400",
        "B752" to "波音 757-200",
        "B753" to "波音 757-300",
        "A306" to "空客 A300-600",
        "C909" to "中国商飞 C909",
        "ARJ21" to "中国商飞 C909",
        "AJ27" to "中国商飞 C909",
        "GL7T" to "庞巴迪 Global 7500",
        "GLEX" to "庞巴迪 Global Express",
        "GLF6" to "湾流 G650",
        "GA7C" to "湾流 G700",
        "GA6C" to "湾流 G600",
        "GA5C" to "湾流 G500",
        "FA8X" to "达索 Falcon 8X",
        "FA7X" to "达索 Falcon 7X",
        "B39M" to "波音 737 MAX 9",
        "A21N" to "空客 A321neo"
    )

    private val commonTypes: Map<String, String> = mapOf(
        "A320" to "空客 A320",
        "A20N" to "空客 A320neo",
        "A321" to "空客 A321",
        "A319" to "空客 A319",
        "A19N" to "空客 A319neo",
        "B738" to "波音 737-800",
        "B737" to "波音 737-700",
        "B739" to "波音 737-900",
        "B38M" to "波音 737 MAX 8",
        "E190" to "巴航工业 E190",
        "E195" to "巴航工业 E195",
        "CRJ9" to "庞巴迪 CRJ-900"
    )

    private val cargoTypes = setOf("A124", "A3ST", "A337", "BLCF", "MD11", "IL76", "B77F", "B744", "B748", "B763", "B752", "A306")
    private val bizjetTypes = setOf("GL7T", "GLEX", "GLF6", "GLF5", "GA7C", "GA6C", "GA5C", "FA8X", "FA7X", "CL60", "CL35", "C68A", "E55P", "LJ75")
    private val wideTypes = setOf("A388", "B748", "B744", "A346", "A343", "A35K", "A359", "A339", "A338", "A333", "A332", "B77W", "B77L", "B772", "B773", "B78X", "B789", "B788", "B763", "B764", "IL96")

    fun modelNameFor(typeCode: String): String {
        val tc = typeCode.trim().uppercase()
        if (tc.isEmpty()) return "民航客机"
        return legendaryTypes[tc]
            ?: epicTypes[tc]
            ?: rareTypes[tc]
            ?: commonTypes[tc]
            ?: tc
    }

    // Compliance filter: exclude military / sensitive airframes
    fun isCivilCompliant(dbFlags: Int, callsign: String, typeCode: String): Boolean {
        if ((dbFlags and 1) != 0) return false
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

        val matchedWatch = watchedIdentifiers.firstOrNull { w ->
            val key = w.trim().uppercase()
            key.isNotEmpty() && (reg == key || tc == key || cs == key || (key.length >= 4 && reg.contains(key)))
        }

        val special = specialRegistrations[reg]
        if (matchedWatch != null) {
            val title = special?.title ?: modelNameFor(tc).ifBlank { reg.ifBlank { cs } }
            return RarityAssessment(
                tier = RarityTier.LEGENDARY,
                tagTitle = "★ $title",
                reason = "特别关注",
                isWatchedMatch = true
            )
        }

        if (special != null) {
            return RarityAssessment(
                tier = special.tier,
                tagTitle = special.title,
                reason = if (special.tier == RarityTier.LEGENDARY) "传奇涂装/机型" else "特殊涂装"
            )
        }

        if (reg.startsWith("B-919") || tc == "C919") {
            return RarityAssessment(
                tier = RarityTier.EPIC,
                tagTitle = "中国商飞 C919",
                reason = "稀有机型"
            )
        }

        legendaryTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.LEGENDARY,
                tagTitle = desc,
                reason = "极稀有机型"
            )
        }

        epicTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.EPIC,
                tagTitle = desc,
                reason = "稀有机型"
            )
        }

        rareTypes[tc]?.let { desc ->
            return RarityAssessment(
                tier = RarityTier.RARE,
                tagTitle = desc,
                reason = "宽体/货机/公务机"
            )
        }

        return RarityAssessment(
            tier = RarityTier.COMMON,
            tagTitle = null,
            reason = "常规机型"
        )
    }
}
