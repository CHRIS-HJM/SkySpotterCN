package com.skyspotter.cn.model

object RarityDatabase {

    private data class SpecialLivery(
        val title: String,
        val tier: RarityTier
    )

    // Curated China & China-visiting special liveries (clean official names only, zero nicknames)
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

    // RED TIER (MYTHIC): World-renowned ultra-rare heavy transports, VIP / Gov, military heavy & special aircraft, prototypes
    private val mythicTypes: Map<String, String> = mapOf(
        "A124" to "安-124",
        "A225" to "安-225",
        "A3ST" to "空客 A300-600ST",
        "A337" to "空客 A330-743L",
        "BLCF" to "波音 747-400LCF",
        "Y20" to "运-20",
        "C17" to "波音 C-17",
        "C5" to "洛克希德 C-5",
        "C5M" to "洛克希德 C-5M",
        "A400" to "空客 A400M",
        "VC25" to "波音 VC-25",
        "E4" to "波音 E-4B",
        "E4B" to "波音 E-4B",
        "C32" to "波音 C-32",
        "C40" to "波音 C-40",
        "E3CF" to "波音 E-3",
        "E3TF" to "波音 E-3",
        "E6" to "波音 E-6B",
        "P8" to "波音 P-8",
        "KC10" to "麦道 KC-10",
        "KC35" to "波音 KC-135",
        "K35R" to "波音 KC-135R",
        "KC46" to "波音 KC-46",
        "C130" to "洛克希德 C-130",
        "C30J" to "洛克希德 C-130J",
        "C2" to "川崎 C-2",
        "B52" to "波音 B-52",
        "B1" to "罗克韦尔 B-1B",
        "B2" to "诺斯罗普 B-2",
        "RQ4" to "诺斯罗普 RQ-4",
        "IL78" to "伊尔-78",
        "AN22" to "安-22",
        "TU95" to "图-95",
        "TU160" to "图-160",
        "B779" to "波音 777-9",
        "B778" to "波音 777-8"
    )

    // GOLD TIER (LEGENDARY): Ultra-rare commercial / trijet / classic quads
    private val legendaryTypes: Map<String, String> = mapOf(
        "MD11" to "麦道 MD-11",
        "DC10" to "麦道 DC-10",
        "IL96" to "伊尔-96",
        "IL76" to "伊尔-76",
        "T204" to "图-204",
        "B74S" to "波音 747SP",
        "B742" to "波音 747-200",
        "B743" to "波音 747-300",
        "AN12" to "安-12"
    )

    // PURPLE TIER (EPIC): Rare quads, flagship widebodies, C919
    private val epicTypes: Map<String, String> = mapOf(
        "A388" to "空客 A380-800",
        "B748" to "波音 747-8",
        "B748F" to "波音 747-8F",
        "B744" to "波音 747-400",
        "B744F" to "波音 747-400F",
        "B74F" to "波音 747F",
        "A346" to "空客 A340-600",
        "A343" to "空客 A340-300",
        "A345" to "空客 A340-500",
        "C919" to "中国商飞 C919",
        "A35K" to "空客 A350-1000",
        "A339" to "空客 A330-900",
        "A338" to "空客 A330-800"
    )

    // BLUE TIER (RARE): Widebodies, freighters, C909, long-range bizjets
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
        "A332F" to "空客 A330-200F",
        "B763" to "波音 767-300",
        "B763F" to "波音 767-300F",
        "B764" to "波音 767-400",
        "B752" to "波音 757-200",
        "B752F" to "波音 757-200F",
        "B753" to "波音 757-300",
        "A306" to "空客 A300-600",
        "C909" to "中国商飞 C909",
        "ARJ21" to "中国商飞 C909",
        "AJ27" to "中国商飞 C909",
        "GL7T" to "庞巴迪 Global 7500",
        "GLEX" to "庞巴迪 Global Express",
        "GLF6" to "湾流 G650",
        "GLF5" to "湾流 G550",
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
        "B733" to "波音 737-300",
        "B734" to "波音 737-400",
        "B38M" to "波音 737 MAX 8",
        "E190" to "巴航工业 E190",
        "E195" to "巴航工业 E195",
        "CRJ9" to "庞巴迪 CRJ-900"
    )

    private val bizjetTypes = setOf(
        "GL7T", "GLEX", "GLF6", "GLF5", "GA7C", "GA6C", "GA5C",
        "FA8X", "FA7X", "CL60", "CL35", "C68A", "E55P", "LJ75"
    )
    private val wideTypes = setOf(
        "A388", "B748", "B748F", "B744", "B744F", "B74F", "B742", "B743", "B74S",
        "A346", "A343", "A345", "A35K", "A359", "A339", "A338", "A333", "A332", "A332F",
        "B77W", "B77L", "B77F", "B772", "B773", "B778", "B779",
        "B78X", "B789", "B788", "B763", "B763F", "B764",
        "IL96", "IL76", "A124", "A225", "A3ST", "A337", "BLCF", "MD11", "DC10",
        "C17", "C5", "C5M", "Y20", "A400", "VC25", "E4", "E4B", "KC10", "KC35", "K35R", "KC46"
    )

    fun modelNameFor(typeCode: String): String {
        val tc = typeCode.trim().uppercase()
        if (tc.isEmpty()) return "未知机型"
        return mythicTypes[tc]
            ?: legendaryTypes[tc]
            ?: epicTypes[tc]
            ?: rareTypes[tc]
            ?: commonTypes[tc]
            ?: tc
    }

    fun classifySilhouette(typeCode: String, role: AircraftRole): AircraftSilhouette {
        val tc = typeCode.trim().uppercase()
        if (role == AircraftRole.BIZJET || tc in bizjetTypes) return AircraftSilhouette.BIZJET
        if (role == AircraftRole.CARGO || role == AircraftRole.MILITARY) {
            return if (tc in wideTypes || tc == "A306") AircraftSilhouette.CARGO else AircraftSilhouette.NARROW
        }
        if (tc in wideTypes) return AircraftSilhouette.QUAD_OR_WIDE
        return AircraftSilhouette.NARROW
    }

    // Cargo-specific classic / retiring trijet & vintage freighter types -> Purple (EPIC)
    private val classicCargoTypes: Set<String> = setOf(
        "MD11", "DC10", "IL76", "B742", "B743", "AN12"
    )

    // Cargo-specific 747 widebody freighter types -> Blue (RARE)
    private val rareCargoTypes: Set<String> = setOf(
        "B748", "B748F", "B744", "B744F", "B74F", "B74S"
    )

    fun normalizeOverrideBaseType(typeCode: String): String {
        val tc = typeCode.trim().uppercase()
        return when (tc) {
            "B748F" -> "B748"
            "B744F" -> "B744"
            "B763F" -> "B763"
            "B752F" -> "B752"
            "A332F" -> "A332"
            else -> tc
        }
    }

    fun defaultTierFor(typeCode: String, scope: RarityRoleScope): RarityTier {
        val role = when (scope) {
            RarityRoleScope.PASSENGER -> AircraftRole.PASSENGER
            RarityRoleScope.CARGO -> AircraftRole.CARGO
            RarityRoleScope.BIZJET -> AircraftRole.BIZJET
            RarityRoleScope.SPECIAL -> AircraftRole.MILITARY
        }
        return assess(
            registration = "",
            typeCode = typeCode,
            callsign = "",
            watchedIdentifiers = emptySet(),
            role = role,
            isMilitaryOrGov = scope == RarityRoleScope.SPECIAL,
            customRarityOverrides = emptyMap()
        ).defaultTier
    }

    fun assess(
        registration: String,
        typeCode: String,
        callsign: String,
        watchedIdentifiers: Set<String>,
        role: AircraftRole = AircraftRole.PASSENGER,
        isMilitaryOrGov: Boolean = false,
        customRarityOverrides: Map<String, RarityTier> = emptyMap()
    ): RarityAssessment {
        val reg = registration.trim().uppercase()
        val tc = typeCode.trim().uppercase()
        val cs = callsign.trim().uppercase()

        val matchedWatch = watchedIdentifiers.firstOrNull { w ->
            val key = w.trim().uppercase()
            key.isNotEmpty() && (reg == key || tc == key || cs == key || (key.length >= 4 && reg.contains(key)))
        }

        val special = specialRegistrations[reg]

        // 1. Compute objective system default assessment (strictly differentiating cargo vs passenger)
        val defaultAssessment: RarityAssessment = run {
            // 1a. World-renowned ultra-rare / military / government VIP / prototype test airframes -> RED (MYTHIC)
            mythicTypes[tc]?.let { desc ->
                return@run RarityAssessment(
                    tier = RarityTier.MYTHIC,
                    tagTitle = desc,
                    reason = when (role) {
                        AircraftRole.GOVERNMENT_VIP -> "政要专机"
                        AircraftRole.MILITARY -> "军用特种机型"
                        else -> "世界瞩目特种机型"
                    }
                )
            }

            if (isMilitaryOrGov || role == AircraftRole.MILITARY || role == AircraftRole.GOVERNMENT_VIP || role == AircraftRole.TEST_OR_SPECIAL) {
                val desc = special?.title ?: modelNameFor(tc)
                return@run RarityAssessment(
                    tier = RarityTier.MYTHIC,
                    tagTitle = desc,
                    reason = when (role) {
                        AircraftRole.GOVERNMENT_VIP -> "政要/政府专机"
                        AircraftRole.MILITARY -> "军用公开目标"
                        else -> "试飞/科研特种机"
                    }
                )
            }

            // 1b. Curated special liveries & iconic airframes
            if (special != null) {
                return@run RarityAssessment(
                    tier = special.tier,
                    tagTitle = special.title,
                    reason = if (special.tier == RarityTier.LEGENDARY) "超级稀有涂装/机型" else "特别涂装"
                )
            }

            // 1c. Commercial Cargo aircraft (realistic downgrade: retired large jets converted to freighters are NOT Red/Gold)
            if (role == AircraftRole.CARGO) {
                val desc = modelNameFor(tc).takeIf { it != "未知机型" }
                return@run when {
                    tc in classicCargoTypes -> RarityAssessment(
                        tier = RarityTier.EPIC,
                        tagTitle = desc,
                        reason = "老派经典货机"
                    )
                    tc in rareCargoTypes -> RarityAssessment(
                        tier = RarityTier.RARE,
                        tagTitle = desc,
                        reason = "四发大型货机"
                    )
                    else -> RarityAssessment(
                        tier = RarityTier.COMMON,
                        tagTitle = desc,
                        reason = "常见商业货机"
                    )
                }
            }

            // 1d. Non-cargo (Passenger / Bizjet / General)
            if (reg.startsWith("B-919") || tc == "C919") {
                return@run RarityAssessment(
                    tier = RarityTier.EPIC,
                    tagTitle = "中国商飞 C919",
                    reason = "稀有机型"
                )
            }

            legendaryTypes[tc]?.let { desc ->
                return@run RarityAssessment(
                    tier = RarityTier.LEGENDARY,
                    tagTitle = desc,
                    reason = "超级稀有机型"
                )
            }

            epicTypes[tc]?.let { desc ->
                return@run RarityAssessment(
                    tier = RarityTier.EPIC,
                    tagTitle = desc,
                    reason = "稀有客运机型"
                )
            }

            rareTypes[tc]?.let { desc ->
                return@run RarityAssessment(
                    tier = RarityTier.RARE,
                    tagTitle = desc,
                    reason = if (role == AircraftRole.BIZJET) "少见远程公务机" else "少见宽体客机"
                )
            }

            RarityAssessment(
                tier = RarityTier.COMMON,
                tagTitle = null,
                reason = "常见机型"
            )
        }

        // 2. Apply user's per-(typeCode + roleScope) custom rarity override if configured
        val scope = role.toWeightScope()
        val exactKey = RarityOverrideKey.of(tc, scope)
        val baseKey = RarityOverrideKey.of(normalizeOverrideBaseType(tc), scope)
        val overrideTier = if (tc.isNotEmpty()) {
            customRarityOverrides[exactKey] ?: customRarityOverrides[baseKey]
        } else null

        val afterOverride = if (overrideTier != null) {
            defaultAssessment.copy(
                tier = overrideTier,
                tagTitle = defaultAssessment.tagTitle ?: modelNameFor(tc).takeIf { it != "未知机型" },
                reason = "自定义权重 · ${scope.label}",
                defaultTier = defaultAssessment.tier,
                isCustomWeight = true
            )
        } else {
            defaultAssessment.copy(
                defaultTier = defaultAssessment.tier,
                isCustomWeight = false
            )
        }

        // 3. Apply user's explicit watchlist star without falsifying objective rarity tier to RED
        return if (matchedWatch != null) {
            val baseTitle = afterOverride.tagTitle ?: modelNameFor(tc).ifBlank { reg.ifBlank { cs } }
            afterOverride.copy(
                tagTitle = if (baseTitle.startsWith("★")) baseTitle else "★ $baseTitle",
                reason = "特别关注 · ${afterOverride.reason}",
                isWatchedMatch = true
            )
        } else {
            afterOverride
        }
    }
}
