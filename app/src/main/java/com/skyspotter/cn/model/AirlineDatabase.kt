package com.skyspotter.cn.model

data class AirlineInfo(
    val icao: String,
    val iata: String?,
    val nameCn: String,
    val isCargoOnly: Boolean = false,
    val isMilitaryOrGov: Boolean = false,
    val isSpecialOperator: Boolean = false
)

object AirlineDatabase {

    private val airlines: List<AirlineInfo> = listOf(
        // === 中国大陆主要客运航司 ===
        AirlineInfo("CCA", "CA", "中国国际航空"),
        AirlineInfo("CES", "MU", "中国东方航空"),
        AirlineInfo("CSN", "CZ", "中国南方航空"),
        AirlineInfo("CHH", "HU", "海南航空"),
        AirlineInfo("CSZ", "ZH", "深圳航空"),
        AirlineInfo("CXA", "MF", "厦门航空"),
        AirlineInfo("CSC", "3U", "四川航空"),
        AirlineInfo("CDG", "SC", "山东航空"),
        AirlineInfo("CSH", "FM", "上海航空"),
        AirlineInfo("DKH", "HO", "吉祥航空"),
        AirlineInfo("CQH", "9C", "春秋航空"),
        AirlineInfo("CDC", "GJ", "长龙航空"),
        AirlineInfo("CBJ", "JD", "首都航空"),
        AirlineInfo("CQN", "OQ", "重庆航空"),
        AirlineInfo("GCR", "GS", "天津航空"),
        AirlineInfo("LKE", "8L", "祥鹏航空"),
        AirlineInfo("CHB", "PN", "西部航空"),
        AirlineInfo("UEA", "EU", "成都航空"),
        AirlineInfo("HXA", "G5", "华夏航空"),
        AirlineInfo("GXA", "GX", "北部湾航空"),
        AirlineInfo("CGZ", "GT", "桂林航空"),
        AirlineInfo("CUH", "UQ", "乌鲁木齐航空"),
        AirlineInfo("CUA", "KN", "中国联合航空"),
        AirlineInfo("KNA", "KY", "昆明航空"),
        AirlineInfo("OKA", "BK", "奥凯航空"),
        AirlineInfo("JYH", "AQ", "九元航空"),
        AirlineInfo("RLH", "DR", "瑞丽航空"),
        AirlineInfo("TBA", "TV", "西藏航空"),
        AirlineInfo("EPA", "DZ", "东海航空"),
        AirlineInfo("CJX", "RY", "江西航空"),
        AirlineInfo("OTT", "OT", "一二三航空"),
        AirlineInfo("FZA", "FU", "福州航空"),
        AirlineInfo("CGN", "9H", "长安航空"),
        AirlineInfo("CNM", "CN", "大新华航空"),
        AirlineInfo("CYZ", "CF", "中国邮政航空", isCargoOnly = true),
        AirlineInfo("BJV", null, "北京公务航空"),
        AirlineInfo("DER", null, "金鹿公务"),
        AirlineInfo("HBR", "A6", "红土航空"),
        AirlineInfo("QDA", "QW", "青岛航空"),
        AirlineInfo("LHA", "GI", "中原龙浩航空", isCargoOnly = true),
        AirlineInfo("CFI", null, "中国民航校飞中心", isSpecialOperator = true),
        AirlineInfo("COM", null, "中国商飞试飞", isSpecialOperator = true),

        // === 港澳台航司 ===
        AirlineInfo("CPA", "CX", "国泰航空"),
        AirlineInfo("HKE", "UO", "香港快运"),
        AirlineInfo("CRK", "HX", "香港航空"),
        AirlineInfo("HGB", "HB", "大湾区航空"),
        AirlineInfo("AMU", "NX", "澳门航空"),
        AirlineInfo("CAL", "CI", "中华航空"),
        AirlineInfo("EVA", "BR", "长荣航空"),
        AirlineInfo("SJX", "JX", "星宇航空"),
        AirlineInfo("TTW", "IT", "台湾虎航"),
        AirlineInfo("MDA", "AE", "华信航空"),
        AirlineInfo("UIA", "B7", "立荣航空"),

        // === 中国及亚太专职货运航司 ===
        AirlineInfo("CKK", "CK", "中国货运航空", isCargoOnly = true),
        AirlineInfo("CAO", "CA", "中国国际货运航空", isCargoOnly = true),
        AirlineInfo("CSS", "O3", "顺丰航空", isCargoOnly = true),
        AirlineInfo("YZR", "Y8", "金鹏航空"),
        AirlineInfo("MZT", "I9", "中州航空", isCargoOnly = true),
        AirlineInfo("JDL", "JG", "京东航空", isCargoOnly = true),
        AirlineInfo("HTK", "HT", "天津货运航空", isCargoOnly = true),
        AirlineInfo("NWC", "CO", "西北国际货航", isCargoOnly = true),
        AirlineInfo("HKC", "RH", "香港货运航空", isCargoOnly = true),
        AirlineInfo("AHK", "LD", "香港华民航空", isCargoOnly = true),
        AirlineInfo("NCA", "KZ", "日本货运航空", isCargoOnly = true),
        AirlineInfo("SQC", "SQ", "新加坡货运航空", isCargoOnly = true),
        AirlineInfo("KAC", "KU", "科威特航空"),
        AirlineInfo("KMI", "KJ", "仁川航空货运", isCargoOnly = true),

        // === 全球主要专职货运航司 ===
        AirlineInfo("FDX", "FX", "联邦快递", isCargoOnly = true),
        AirlineInfo("UPS", "5X", "联合包裹", isCargoOnly = true),
        AirlineInfo("GTI", "5Y", "阿特拉斯航空", isCargoOnly = true),
        AirlineInfo("CLX", "CV", "卢森堡货航", isCargoOnly = true),
        AirlineInfo("ICV", "C8", "卢森堡意大利货航", isCargoOnly = true),
        AirlineInfo("GEC", "LH", "汉莎货运航空", isCargoOnly = true),
        AirlineInfo("BOX", "3S", "AeroLogic 货运", isCargoOnly = true),
        AirlineInfo("DHK", "D0", "DHL 英国货运", isCargoOnly = true),
        AirlineInfo("BCS", "QY", "DHL 欧洲货运", isCargoOnly = true),
        AirlineInfo("DHX", "ES", "DHL 中东货运", isCargoOnly = true),
        AirlineInfo("ABW", "RU", "空桥货运航空", isCargoOnly = true),
        AirlineInfo("VDA", "VI", "伏尔加-第聂伯航空", isCargoOnly = true),
        AirlineInfo("ADB", "ADB", "安东诺夫航空", isCargoOnly = true, isSpecialOperator = true),
        AirlineInfo("AZG", "7L", "丝绸之路西部货航", isCargoOnly = true),
        AirlineInfo("AZQ", "ZP", "丝绸之路航空", isCargoOnly = true),
        AirlineInfo("CKS", "K4", "卡利塔航空", isCargoOnly = true),
        AirlineInfo("NCR", "N8", "美国国家航空", isCargoOnly = true),
        AirlineInfo("PAC", "PO", "极地货运航空", isCargoOnly = true),
        AirlineInfo("MPH", "MP", "马丁航空货运", isCargoOnly = true),
        AirlineInfo("TAY", "3V", "ASL 比利时货运", isCargoOnly = true),
        AirlineInfo("WGN", "KD", "西部环球航空", isCargoOnly = true),
        AirlineInfo("SOO", "9S", "南方航空货运", isCargoOnly = true),
        AirlineInfo("ATN", "8C", "美国国际航空货运", isCargoOnly = true),
        AirlineInfo("CJT", "W8", "加拿大 Cargojet", isCargoOnly = true),
        AirlineInfo("MYW", "C6", "My Freighter 货运", isCargoOnly = true),
        AirlineInfo("MNB", "MB", "MNG 土耳其货运", isCargoOnly = true),
        AirlineInfo("RUN", "9T", "ACT 土耳其货运", isCargoOnly = true),
        AirlineInfo("BGA", "4Y", "空客大白鲸运输", isCargoOnly = true, isSpecialOperator = true),

        // === 亚洲及中东国际客运航司 ===
        AirlineInfo("UAE", "EK", "阿联酋航空"),
        AirlineInfo("QTR", "QR", "卡塔尔航空"),
        AirlineInfo("ETD", "EY", "阿提哈德航空"),
        AirlineInfo("SIA", "SQ", "新加坡航空"),
        AirlineInfo("TGW", "TR", "酷航"),
        AirlineInfo("ANA", "NH", "全日空"),
        AirlineInfo("JAL", "JL", "日本航空"),
        AirlineInfo("APJ", "MM", "乐桃航空"),
        AirlineInfo("SJO", "IJ", "春秋航空日本"),
        AirlineInfo("TZP", "ZG", "ZIPAIR"),
        AirlineInfo("KAL", "KE", "大韩航空"),
        AirlineInfo("AAR", "OZ", "韩亚航空"),
        AirlineInfo("JNA", "LJ", "真航空"),
        AirlineInfo("JJA", "7C", "济州航空"),
        AirlineInfo("TWB", "TW", "德威航空"),
        AirlineInfo("ABL", "BX", "釜山航空"),
        AirlineInfo("ESR", "ZE", "易斯达航空"),
        AirlineInfo("THA", "TG", "泰国国际航空"),
        AirlineInfo("AIQ", "FD", "泰国亚洲航空"),
        AirlineInfo("AXM", "AK", "亚洲航空"),
        AirlineInfo("XAX", "D7", "亚航长途"),
        AirlineInfo("MAS", "MH", "马来西亚航空"),
        AirlineInfo("MXD", "OD", "峇迪航空"),
        AirlineInfo("VNM", "VN", "越南航空"),
        AirlineInfo("VJC", "VJ", "越捷航空"),
        AirlineInfo("PAL", "PR", "菲律宾航空"),
        AirlineInfo("CEB", "5J", "宿务太平洋航空"),
        AirlineInfo("GIA", "GA", "印尼鹰航"),
        AirlineInfo("RBA", "BI", "文莱皇家航空"),
        AirlineInfo("MGL", "OM", "蒙古民用航空"),
        AirlineInfo("KZR", "KC", "阿斯塔纳航空"),
        AirlineInfo("UZB", "HY", "乌兹别克斯坦航空"),
        AirlineInfo("AIC", "AI", "印度航空"),
        AirlineInfo("IGO", "6E", "靛蓝航空"),
        AirlineInfo("ALK", "UL", "斯里兰卡航空"),
        AirlineInfo("PIA", "PK", "巴基斯坦国际航空"),
        AirlineInfo("SVA", "SV", "沙特阿拉伯航空"),
        AirlineInfo("GFA", "GF", "海湾航空"),
        AirlineInfo("OMA", "WY", "阿曼航空"),
        AirlineInfo("IRM", "W5", "马汉航空"),

        // === 欧美大洋洲及非洲国际航司 ===
        AirlineInfo("AFR", "AF", "法国航空"),
        AirlineInfo("KLM", "KL", "荷兰皇家航空"),
        AirlineInfo("DLH", "LH", "德国汉莎航空"),
        AirlineInfo("BAW", "BA", "英国航空"),
        AirlineInfo("VIR", "VS", "维珍航空"),
        AirlineInfo("FIN", "AY", "芬兰航空"),
        AirlineInfo("SWR", "LX", "瑞士国际航空"),
        AirlineInfo("AUA", "OS", "奥地利航空"),
        AirlineInfo("SAS", "SK", "北欧航空"),
        AirlineInfo("ITY", "AZ", "意大利航空"),
        AirlineInfo("NOS", "NO", "勒奥斯航空"),
        AirlineInfo("IBE", "IB", "伊比利亚航空"),
        AirlineInfo("LOT", "LO", "波兰航空"),
        AirlineInfo("THY", "TK", "土耳其航空"),
        AirlineInfo("AFL", "SU", "俄罗斯航空"),
        AirlineInfo("SBI", "S7", "西伯利亚航空"),
        AirlineInfo("SVR", "U6", "乌拉尔航空"),
        AirlineInfo("SDM", "FV", "俄罗斯国家航空"),
        AirlineInfo("UAL", "UA", "美国联合航空"),
        AirlineInfo("DAL", "DL", "达美航空"),
        AirlineInfo("AAL", "AA", "美国航空"),
        AirlineInfo("ACA", "AC", "加拿大航空"),
        AirlineInfo("QFA", "QF", "澳洲航空"),
        AirlineInfo("ANZ", "NZ", "新西兰航空"),
        AirlineInfo("ETH", "ET", "埃塞俄比亚航空"),
        AirlineInfo("MSR", "MS", "埃及航空"),
        AirlineInfo("DTA", "DT", "安哥拉航空"),
        AirlineInfo("RAM", "AT", "摩洛哥皇家航空"),
        AirlineInfo("BEL", "SN", "布鲁塞尔航空"),
        AirlineInfo("TAP", "TP", "葡萄牙航空"),

        // === 军用 / 政府专机 / 试飞科研机构 ===
        AirlineInfo("RCH", null, "美国空军机动司令部", isMilitaryOrGov = true),
        AirlineInfo("SAM", null, "美国空军特别任务", isMilitaryOrGov = true),
        AirlineInfo("AF1", null, "美国总统专机", isMilitaryOrGov = true),
        AirlineInfo("CNV", null, "美国海军航空运输", isMilitaryOrGov = true),
        AirlineInfo("GAF", null, "德国空军", isMilitaryOrGov = true),
        AirlineInfo("CTM", null, "法国空天军", isMilitaryOrGov = true),
        AirlineInfo("FAF", null, "法国空天军", isMilitaryOrGov = true),
        AirlineInfo("RRR", null, "英国皇家空军", isMilitaryOrGov = true),
        AirlineInfo("ASY", null, "澳大利亚皇家空军", isMilitaryOrGov = true),
        AirlineInfo("CFC", null, "加拿大皇家空军", isMilitaryOrGov = true),
        AirlineInfo("JF", null, "日本政府专机", isMilitaryOrGov = true),
        AirlineInfo("JAF", null, "日本航空自卫队", isMilitaryOrGov = true),
        AirlineInfo("ROK", null, "韩国空军", isMilitaryOrGov = true),
        AirlineInfo("RSD", null, "俄罗斯总统特别飞行队", isMilitaryOrGov = true),
        AirlineInfo("RFF", null, "俄罗斯空天军", isMilitaryOrGov = true),
        AirlineInfo("PLF", null, "波兰空军", isMilitaryOrGov = true),
        AirlineInfo("IAM", null, "意大利空军", isMilitaryOrGov = true),
        AirlineInfo("AME", null, "西班牙空军", isMilitaryOrGov = true),
        AirlineInfo("SUI", null, "瑞士空军", isMilitaryOrGov = true),
        AirlineInfo("NASA", null, "NASA 科研飞行", isSpecialOperator = true),
        AirlineInfo("BOE", null, "波音试飞中心", isSpecialOperator = true),
        AirlineInfo("AIB", null, "空客试飞中心", isSpecialOperator = true)
    )

    private val byIcao: Map<String, AirlineInfo> = airlines.associateBy { it.icao }
    private val byIata: Map<String, AirlineInfo> = airlines
        .filter { !it.iata.isNullOrBlank() && !it.isCargoOnly }
        .associateBy { it.iata!! }
    private val cargoByIata: Map<String, AirlineInfo> = airlines
        .filter { !it.iata.isNullOrBlank() && it.isCargoOnly }
        .associateBy { it.iata!! }

    // Known passenger-airline B747/B777 freighter registration prefixes or callsign patterns
    private val cargoOnlyTypes = setOf(
        "A124", "A225", "A3ST", "A337", "BLCF", "MD11", "DC10", "IL76", "AN12", "AN26",
        "B77F", "B74F", "B748F", "B744F", "B763F", "B752F", "B738F", "B734F", "B733F",
        "A306", "A30B", "A332F", "A321F", "A320F", "B742", "B743", "B733", "B734"
    )

    private val militaryTypes = setOf(
        "C17", "C5", "C5M", "A400", "Y20", "C130", "C30J", "C2", "C32", "C40", "VC25",
        "E3CF", "E3TF", "E4", "E4B", "E6", "E8", "P8", "P3", "KC10", "KC35", "K35R", "KC46",
        "A332MRTT", "A330MRTT", "MRTT", "B52", "B1", "B2", "F15", "F16", "F18", "F22", "F35",
        "RQ4", "MQ9", "IL78", "AN22", "TU95", "TU160", "Y8", "Y9", "KJ500", "KJ2000", "H6"
    )

    private val bizjetTypes = setOf(
        "GL7T", "GLEX", "GL5T", "GLF6", "GLF5", "GLF4", "GA7C", "GA6C", "GA5C", "G280",
        "FA8X", "FA7X", "F900", "F2TH", "CL60", "CL35", "CL30", "C68A", "C700", "C750",
        "C56X", "E55P", "E50P", "LJ75", "LJ60", "LJ45", "HDJT", "PC24", "A318", "BBJ"
    )

    // Known passenger-only Chinese B747-8I registrations (Air China) so they are never misclassified as cargo
    private val knownPassenger747Regs = setOf(
        "B-2479", "B-2480", "B-2481", "B-2482", "B-2485", "B-2486", "B-2487", "B-2447", "B-2472"
    )

    fun resolveAirline(
        airlineIcaoHint: String?,
        callsign: String,
        flightNumber: String?,
        registration: String
    ): AirlineInfo? {
        val hint = airlineIcaoHint?.trim()?.uppercase().orEmpty()
        if (hint.isNotEmpty()) {
            byIcao[hint]?.let { return it }
        }

        val cs = callsign.trim().uppercase()
        if (cs.length >= 3) {
            val p4 = cs.take(4)
            byIcao[p4]?.let { return it }
            val p3 = cs.take(3)
            byIcao[p3]?.let { return it }
        }

        val flt = flightNumber?.trim()?.uppercase().orEmpty()
        if (flt.length >= 2) {
            val iata2 = flt.take(2)
            cargoByIata[iata2]?.let { return it }
            byIata[iata2]?.let { return it }
        }

        val reg = registration.trim().uppercase()
        if (reg.startsWith("B-001") || reg.startsWith("B-002")) {
            return byIcao["COM"]
        }
        return null
    }

    fun airlineDisplayName(
        airlineInfo: AirlineInfo?,
        airlineIcaoHint: String?,
        callsign: String
    ): String {
        if (airlineInfo != null) return airlineInfo.nameCn
        val hint = airlineIcaoHint?.trim()?.uppercase().orEmpty()
        if (hint.length == 3 && hint.all { it.isLetter() }) return "$hint 航空"
        val cs = callsign.trim().uppercase()
        val prefix = cs.takeWhile { it.isLetter() }
        if (prefix.length == 3) return "$prefix 航空"
        return "通用/私人"
    }

    fun isMilitaryAircraft(
        dbFlags: Int,
        airlineInfo: AirlineInfo?,
        callsign: String,
        typeCode: String
    ): Boolean {
        if ((dbFlags and 1) != 0) return true
        if (airlineInfo?.isMilitaryOrGov == true) return true
        val tc = typeCode.trim().uppercase()
        val cs = callsign.trim().uppercase()
        if (tc in militaryTypes) return true
        if (tc.startsWith("C17") || tc.startsWith("C130") || tc.startsWith("KC135") ||
            tc.startsWith("KC46") || tc.startsWith("A400") || tc.startsWith("Y20") ||
            tc.startsWith("E3") || tc.startsWith("P8") || tc.startsWith("VC25") ||
            tc.startsWith("C32") || tc.startsWith("E4")
        ) return true
        if (cs.startsWith("RCH") || cs.startsWith("SAM") || cs.startsWith("CNV") ||
            cs.startsWith("AF1") || cs.startsWith("RSD") || cs.startsWith("RFF") ||
            cs.startsWith("GAF") || cs.startsWith("RRR") || cs.startsWith("CTM") ||
            cs.startsWith("PLAF")
        ) return true
        return false
    }

    fun resolveRole(
        dbFlags: Int,
        airlineInfo: AirlineInfo?,
        callsign: String,
        typeCode: String,
        registration: String,
        modelTextHint: String? = null
    ): AircraftRole {
        val tc = typeCode.trim().uppercase()
        val cs = callsign.trim().uppercase()
        val reg = registration.trim().uppercase()
        val hint = modelTextHint?.uppercase().orEmpty()

        // 1. Military / Government VIP
        if (isMilitaryAircraft(dbFlags, airlineInfo, cs, tc)) {
            if (cs.startsWith("SAM") || cs.startsWith("AF1") || cs.startsWith("RSD") ||
                cs.startsWith("JF") || tc == "VC25" || tc == "C32" || tc == "C40" || tc == "IL96"
            ) {
                return AircraftRole.GOVERNMENT_VIP
            }
            return AircraftRole.MILITARY
        }

        // 2. Test / Special research operators
        if (airlineInfo?.isSpecialOperator == true && !airlineInfo.isCargoOnly) {
            return AircraftRole.TEST_OR_SPECIAL
        }
        if (reg.startsWith("B-001") || cs.startsWith("BOE") || cs.startsWith("AIB") || cs.startsWith("NASA")) {
            return AircraftRole.TEST_OR_SPECIAL
        }

        // 3. Explicit model text freighter cue (e.g. from FR24 clickhandler)
        if (hint.contains("FREIGHTER") || hint.contains("CARGO") ||
            hint.contains("(F)") || hint.contains("BCF") || hint.contains("BDSF") ||
            hint.contains("P2F") || hint.contains("-F")
        ) {
            return AircraftRole.CARGO
        }

        // 4. Dedicated cargo-only airline or dedicated cargo-only type
        if (airlineInfo?.isCargoOnly == true) return AircraftRole.CARGO
        if (tc in cargoOnlyTypes) return AircraftRole.CARGO
        if (tc.length >= 4 && tc.endsWith("F") && (tc.startsWith("B7") || tc.startsWith("A3"))) {
            return AircraftRole.CARGO
        }

        // 5. Mixed-fleet airlines operating cargo callsign ranges or freighter widebodies
        val digits = cs.dropWhile { it.isLetter() }.toIntOrNull()
        val prefix = cs.takeWhile { it.isLetter() }
        val isKnownCargoFlightNumber = when (prefix) {
            "CSN" -> digits != null && digits in 400..499
            "CCA" -> digits != null && digits in 1000..1099
            "CES" -> digits != null && (digits in 201..299 || digits in 7100..7999)
            "CPA" -> digits != null && (digits in 1..99 || digits in 2000..3999)
            "QTR" -> digits != null && digits in 8000..8999
            "UAE" -> digits != null && digits in 9000..9999
            "THY" -> digits != null && digits in 6000..6999
            "ETH" -> digits != null && digits in 3500..3999
            "CAL" -> digits != null && digits in 5000..5999
            "EVA" -> digits != null && digits in 600..699
            "KAL" -> digits != null && (digits in 200..399 || digits in 500..599)
            "SIA" -> digits != null && digits in 7000..7999
            "YZR" -> tc.startsWith("B74") || tc.startsWith("B73") && (digits != null && digits >= 7400)
            else -> false
        }
        if (isKnownCargoFlightNumber && reg !in knownPassenger747Regs) {
            return AircraftRole.CARGO
        }

        // 6. Business jets
        if (tc in bizjetTypes) return AircraftRole.BIZJET

        // 7. Commercial passenger airlines / airliners
        if (airlineInfo != null) return AircraftRole.PASSENGER
        if (tc.startsWith("A3") || tc.startsWith("A2") || tc.startsWith("B7") || tc.startsWith("B3") ||
            tc.startsWith("C9") || tc.startsWith("E1") || tc.startsWith("CRJ") || tc.startsWith("AT7") ||
            tc.startsWith("DH8") || tc.startsWith("ARJ") || tc == "AJ27"
        ) {
            return AircraftRole.PASSENGER
        }

        return AircraftRole.UNKNOWN
    }
}
