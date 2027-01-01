package com.skyspotter.cn.data

import com.skyspotter.cn.model.*
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class ForecastFetchResult(
    val items: List<RareForecastItem>,
    val activeSources: List<String>,
    val errorMessage: String? = null
)

class RareForecastClient {

    companion object {
        private const val USER_AGENT =
            "SkySpotterCN/1.1 (Android aviation spotter app; contact 1950172140@qq.com)"

        private val airportAliases: Map<String, List<String>> = mapOf(
            "PEK" to listOf("首都机场", "北京首都", "PEK", "ZBAA", "Beijing Capital", "Beijing"),
            "PKX" to listOf("大兴机场", "北京大兴", "PKX", "ZBAD", "Beijing Daxing", "Daxing"),
            "PVG" to listOf("浦东机场", "上海浦东", "PVG", "ZSPD", "Shanghai Pu Dong", "Shanghai Pudong", "Pudong"),
            "SHA" to listOf("虹桥机场", "上海虹桥", "SHA", "ZSSS", "Shanghai Hongqiao", "Hongqiao"),
            "CAN" to listOf("白云机场", "广州白云", "CAN", "ZGGG", "Guangzhou", "Baiyun"),
            "SZX" to listOf("宝安机场", "深圳机场", "深圳宝安", "SZX", "ZGSZ", "Shenzhen"),
            "TFU" to listOf("天府机场", "成都天府", "TFU", "ZUTF", "Chengdu Tianfu", "Tianfu"),
            "CTU" to listOf("双流机场", "成都双流", "CTU", "ZUUU", "Chengdu Shuangliu", "Chengdu"),
            "HGH" to listOf("萧山机场", "杭州萧山", "HGH", "ZSHC", "Hangzhou"),
            "CKG" to listOf("江北机场", "重庆江北", "CKG", "ZUCK", "Chongqing"),
            "XIY" to listOf("咸阳机场", "西安咸阳", "XIY", "ZLXY", "Xi'an", "Xian"),
            "KMG" to listOf("长水机场", "昆明长水", "KMG", "ZPPP", "Kunming"),
            "WUH" to listOf("天河机场", "武汉天河", "WUH", "ZHHH", "Wuhan"),
            "CGO" to listOf("新郑机场", "郑州新郑", "CGO", "ZHCC", "Zhengzhou"),
            "XMN" to listOf("高崎机场", "厦门高崎", "XMN", "ZSAM", "Xiamen"),
            "TAO" to listOf("胶东机场", "青岛胶东", "TAO", "ZSQD", "Qingdao"),
            "NKG" to listOf("禄口机场", "南京禄口", "NKG", "ZSNJ", "Nanjing"),
            "CSX" to listOf("黄花机场", "长沙黄花", "CSX", "ZGHA", "Changsha"),
            "HAK" to listOf("美兰机场", "海口美兰", "HAK", "ZJHK", "Haikou"),
            "HKG" to listOf("香港国际机场", "香港机场", "赤鱲角", "HKG", "VHHH", "Hong Kong"),
            "MFM" to listOf("澳门国际机场", "澳门机场", "MFM", "VMMC", "Macau", "Macao"),
            "TPE" to listOf("桃园机场", "台北桃园", "TPE", "RCTP", "Taipei", "Taoyuan")
        )

        private val aircraftKeywordRules: List<Triple<Regex, String, Pair<String, RarityTier>>> = listOf(
            Triple(Regex("\\b(AN-?124|A124|安-?124)\\b", RegexOption.IGNORE_CASE), "A124", "安-124" to RarityTier.MYTHIC),
            Triple(Regex("(大白鲸|Beluga\\s?XL|Beluga|A3ST|A337)", RegexOption.IGNORE_CASE), "A337", "空客 A330-743L" to RarityTier.MYTHIC),
            Triple(Regex("(Dreamlifter|梦想运输者|BLCF)", RegexOption.IGNORE_CASE), "BLCF", "波音 747-400LCF" to RarityTier.MYTHIC),
            Triple(Regex("\\b(C-?17|Y-?20|运-?20|A400M|C-?5M?)\\b", RegexOption.IGNORE_CASE), "C17", "重型特种运输机" to RarityTier.MYTHIC),
            Triple(Regex("\\b(MD-?11|麦道\\s?11)\\b", RegexOption.IGNORE_CASE), "MD11", "麦道 MD-11" to RarityTier.LEGENDARY),
            Triple(Regex("\\b(IL-?96|伊尔-?96)\\b", RegexOption.IGNORE_CASE), "IL96", "伊尔-96" to RarityTier.LEGENDARY),
            Triple(Regex("\\b(A380|A388|空客\\s?380)\\b", RegexOption.IGNORE_CASE), "A388", "空客 A380-800" to RarityTier.EPIC),
            Triple(Regex("\\b(747-?8|B748|748F)\\b", RegexOption.IGNORE_CASE), "B748", "波音 747-8" to RarityTier.EPIC),
            Triple(Regex("\\b(747-?400|B744|747F|波音\\s?747|747)\\b", RegexOption.IGNORE_CASE), "B744", "波音 747-400" to RarityTier.EPIC),
            Triple(Regex("\\b(A340|A346|A343|空客\\s?340)\\b", RegexOption.IGNORE_CASE), "A346", "空客 A340-600" to RarityTier.EPIC),
            Triple(Regex("\\b(C919)\\b", RegexOption.IGNORE_CASE), "C919", "中国商飞 C919" to RarityTier.EPIC),
            Triple(Regex("\\b(IL-?76|伊尔-?76)\\b", RegexOption.IGNORE_CASE), "IL76", "伊尔-76" to RarityTier.EPIC),
            Triple(Regex("\\b(A350-?1000|A35K)\\b", RegexOption.IGNORE_CASE), "A35K", "空客 A350-1000" to RarityTier.EPIC),
            Triple(Regex("\\b(A330-?900|A330neo|A339)\\b", RegexOption.IGNORE_CASE), "A339", "空客 A330-900" to RarityTier.EPIC),
            Triple(Regex("\\b(777X|777-?9|B779)\\b", RegexOption.IGNORE_CASE), "B779", "波音 777-9" to RarityTier.EPIC),
            Triple(Regex("\\b(A350|A359|空客\\s?350)\\b", RegexOption.IGNORE_CASE), "A359", "空客 A350-900" to RarityTier.RARE),
            Triple(Regex("\\b(777-?300ER|777F|B77W|B77F|波音\\s?777|777-?200ER)\\b", RegexOption.IGNORE_CASE), "B77W", "波音 777-300ER" to RarityTier.RARE),
            Triple(Regex("\\b(787-?10|787-?9|787-?8|B789|B78X|波音\\s?787|梦想客机)\\b", RegexOption.IGNORE_CASE), "B789", "波音 787-9" to RarityTier.RARE),
            Triple(Regex("\\b(A330|A333|A332|空客\\s?330)\\b", RegexOption.IGNORE_CASE), "A333", "空客 A330-300" to RarityTier.RARE),
            Triple(Regex("\\b(C909|ARJ21)\\b", RegexOption.IGNORE_CASE), "C909", "中国商飞 C909" to RarityTier.RARE),
            Triple(Regex("\\b(767|B763|757|B752)\\b", RegexOption.IGNORE_CASE), "B763", "波音 767-300" to RarityTier.RARE)
        )

        private val specialEventRegex = Regex(
            "(彩绘|特涂|涂装|首航|复航|换季|调机|交付|包机|执飞|加开|宽体|货机|主题航班|进博号|亚运号|大运号|迪士尼|熊猫|海龟|special livery|livery|inaugural|replaces|extends|adds|resumes|charter)",
            RegexOption.IGNORE_CASE
        )

        private val registrationRegex = Regex("\\b(B-\\d{3,4}[A-Z0-9]?|JA\\d{3}[A-Z]|HL\\d{4}|N\\d{3,5}[A-Z]{0,2})\\b")
        private val cnDateRegex = Regex("(\\d{1,2})月(\\d{1,2})[日号]")
        private val enDayMonthRegex = Regex("\\b(\\d{1,2})(JAN|FEB|MAR|APR|MAY|JUN|JUL|AUG|SEP|OCT|NOV|DEC)(\\d{2})?\\b", RegexOption.IGNORE_CASE)
        private val enMonthDayRegex = Regex("\\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+(\\d{1,2})\\b", RegexOption.IGNORE_CASE)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .build()

    private data class RawNewsEntry(
        val title: String,
        val description: String,
        val url: String?,
        val sourceName: String,
        val publishedAtMs: Long,
        val explicitAirportIata: String? = null,
        val explicitTypeCode: String? = null,
        val explicitDaysAhead: Int? = null
    )

    suspend fun fetchForecasts(settings: AppSettings): ForecastFetchResult = withContext(Dispatchers.IO) {
        val followedAirports = settings.favoriteAirports.ifEmpty { setOf(settings.selectedAirportIata) }
        val watched = settings.watchedIdentifiers

        if (settings.demoSimulationMode) {
            val demoItems = buildDemoForecasts(settings, followedAirports, watched)
            return@withContext ForecastFetchResult(
                items = demoItems,
                activeSources = listOf("演练情报引擎")
            )
        }

        val activeSources = Collections.synchronizedList(mutableListOf<String>())
        val rawEntries = Collections.synchronizedList(mutableListOf<RawNewsEntry>())

        coroutineScope {
            val jobs = mutableListOf<Job>()

            // 1. Sina China Aviation News (Directly reachable in Mainland China)
            jobs += launch {
                val list = fetchSinaAviationNews()
                if (list.isNotEmpty()) {
                    activeSources += "新浪航空"
                    rawEntries += list
                }
            }

            // 2. Google News CN Aviation RSS (Tailored to user's followed airports + rare jets)
            jobs += launch {
                val airportTerms = followedAirports.take(4).map { AirportCatalog.byIata(it).cityCn }.distinct()
                val cityQuery = if (airportTerms.isNotEmpty()) airportTerms.joinToString(" OR ") else "浦东 OR 首都 OR 白云 OR 成都"
                val q = "(彩绘机 OR A380 OR 747 OR C919 OR 安124 OR 宽体机 OR 首航) ($cityQuery OR 机场)"
                val list = fetchGoogleNewsRss(q, "航空资讯")
                if (list.isNotEmpty()) {
                    activeSources += "航空资讯RSS"
                    rawEntries += list
                }
            }

            // 3. AeroRoutes RSS (Global & China upcoming fleet/aircraft schedule changes)
            jobs += launch {
                val list = fetchStandardRss("https://www.aeroroutes.com/eng?format=rss", "AeroRoutes")
                if (list.isNotEmpty()) {
                    activeSources += "AeroRoutes"
                    rawEntries += list
                }
            }

            // 4. Simple Flying RSS (Rare aircraft deployments & liveries)
            jobs += launch {
                val list = fetchStandardRss("https://simpleflying.com/feed/", "SimpleFlying")
                if (list.isNotEmpty()) {
                    activeSources += "SimpleFlying"
                    rawEntries += list
                }
            }

            // 5. Optional Custom Feed (RSS or JSON)
            if (settings.customForecastFeedUrl.isNotBlank()) {
                jobs += launch {
                    val list = fetchCustomFeed(settings.customForecastFeedUrl.trim())
                    if (list.isNotEmpty()) {
                        activeSources += "自定义情报源"
                        rawEntries += list
                    }
                }
            }

            jobs.joinAll()
        }

        val nowMs = System.currentTimeMillis()
        val parsed = rawEntries
            .mapNotNull { entry -> condenseEntry(entry, followedAirports, watched, nowMs) }
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<RareForecastItem> { it.matchesWatchedAircraft }
                    .thenByDescending { it.matchesFollowedAirport }
                    .thenBy { it.daysUntilArrival ?: 99 }
                    .thenByDescending { it.rarityTier.rank }
                    .thenByDescending { it.publishedAtMs }
            )
            .take(40)

        if (activeSources.isEmpty()) {
            ForecastFetchResult(
                items = emptyList(),
                activeSources = emptyList(),
                errorMessage = "当前网络暂未拉取到公开航空资讯，可稍后重试或在设置中开启模拟演练"
            )
        } else {
            ForecastFetchResult(
                items = parsed,
                activeSources = activeSources.distinct()
            )
        }
    }

    private fun fetchSinaAviationNews(): List<RawNewsEntry> {
        val result = mutableListOf<RawNewsEntry>()
        val queries = listOf("C919", "彩绘机", "首航")
        for (kw in queries) {
            try {
                val encoded = URLEncoder.encode(kw, "UTF-8")
                val url = "https://feed.mix.sina.com.cn/api/roll/get?pageid=153&lid=2509&k=$encoded&num=12&page=1"
                val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val body = resp.body?.string() ?: return@use
                    val dataArr = JSONObject(body)
                        .optJSONObject("result")
                        ?.optJSONArray("data") ?: return@use
                    for (i in 0 until dataArr.length()) {
                        val o = dataArr.optJSONObject(i) ?: continue
                        val title = cleanHtml(o.optString("title"))
                        val intro = cleanHtml(o.optString("intro"))
                        val link = o.optString("url").takeIf { it.startsWith("http") }
                        val ctimeSec = o.optString("ctime").toLongOrNull()
                        val ts = if (ctimeSec != null && ctimeSec > 0) ctimeSec * 1000L else System.currentTimeMillis()
                        if (title.isNotBlank()) {
                            result += RawNewsEntry(title, intro, link, "新浪航空", ts)
                        }
                    }
                }
            } catch (_: Exception) {
                // Skip failed sub-query
            }
        }
        return result
    }

    private fun fetchGoogleNewsRss(query: String, sourceLabel: String): List<RawNewsEntry> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://news.google.com/rss/search?q=$encoded&hl=zh-CN&gl=CN&ceid=CN:zh-Hans"
        return fetchStandardRss(url, sourceLabel)
    }

    private fun fetchStandardRss(url: String, defaultSource: String): List<RawNewsEntry> {
        val out = mutableListOf<RawNewsEntry>()
        try {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val xml = resp.body?.string() ?: return emptyList()
                val factory = XmlPullParserFactory.newInstance()
                factory.isNamespaceAware = false
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                var insideItem = false
                var tag = ""
                var title = ""
                var desc = ""
                var link = ""
                var pubDate = ""
                var sourceTag = ""

                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            tag = parser.name.lowercase(Locale.US)
                            if (tag == "item" || tag == "entry") {
                                insideItem = true
                                title = ""
                                desc = ""
                                link = ""
                                pubDate = ""
                                sourceTag = ""
                            } else if (insideItem && tag == "link") {
                                val href = parser.getAttributeValue(null, "href")
                                if (!href.isNullOrBlank()) link = href
                            }
                        }
                        XmlPullParser.TEXT -> {
                            if (insideItem) {
                                val text = parser.text ?: ""
                                when (tag) {
                                    "title" -> title += text
                                    "description", "summary" -> desc += text
                                    "link" -> if (link.isBlank()) link += text
                                    "pubdate", "published", "updated" -> pubDate += text
                                    "source" -> sourceTag += text
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            val endTag = parser.name.lowercase(Locale.US)
                            if (endTag == "item" || endTag == "entry") {
                                insideItem = false
                                val cleanTitle = cleanHtml(title)
                                val cleanDesc = cleanHtml(desc)
                                if (cleanTitle.isNotBlank()) {
                                    out += RawNewsEntry(
                                        title = cleanTitle,
                                        description = cleanDesc,
                                        url = link.trim().takeIf { it.startsWith("http") },
                                        sourceName = sourceTag.trim().ifBlank { defaultSource },
                                        publishedAtMs = parseRssDate(pubDate.trim())
                                    )
                                }
                                if (out.size >= 30) break
                            }
                            tag = ""
                        }
                    }
                    event = parser.next()
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }
        return out
    }

    private fun fetchCustomFeed(url: String): List<RawNewsEntry> {
        return try {
            val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.string()?.trim() ?: return emptyList()
                if (body.startsWith("[") || body.startsWith("{")) {
                    val arr = if (body.startsWith("[")) JSONArray(body)
                    else JSONObject(body).optJSONArray("items")
                        ?: JSONObject(body).optJSONArray("data")
                        ?: JSONArray()
                    val out = mutableListOf<RawNewsEntry>()
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val title = o.optString("title").ifBlank { o.optString("summary") }
                        if (title.isBlank()) continue
                        out += RawNewsEntry(
                            title = cleanHtml(title),
                            description = cleanHtml(o.optString("summary")),
                            url = o.optString("url").takeIf { it.startsWith("http") },
                            sourceName = o.optString("source").ifBlank { "自定义源" },
                            publishedAtMs = System.currentTimeMillis(),
                            explicitAirportIata = o.optString("airport").uppercase().takeIf { it.length == 3 },
                            explicitTypeCode = o.optString("type").uppercase().takeIf { it.isNotBlank() },
                            explicitDaysAhead = if (o.has("daysAhead")) o.optInt("daysAhead") else null
                        )
                    }
                    out
                } else {
                    fetchStandardRss(url, "自定义订阅")
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun condenseEntry(
        entry: RawNewsEntry,
        followedAirports: Set<String>,
        watchedIdentifiers: Set<String>,
        nowMs: Long
    ): RareForecastItem? {
        val combined = "${entry.title} ${entry.description}"

        // Drop articles older than 14 days so forecast stays fresh
        val ageDays = ((nowMs - entry.publishedAtMs) / (24 * 3600 * 1000L)).toInt()
        if (ageDays > 14) return null

        // 1. Detect aircraft registration & type
        val regMatch = registrationRegex.find(combined)?.groupValues?.getOrNull(1)?.uppercase()
        var detectedType = entry.explicitTypeCode
        var detectedTitle: String? = null
        var tier = RarityTier.COMMON

        if (regMatch != null) {
            val assessed = RarityDatabase.assess(regMatch, detectedType ?: "", "", watchedIdentifiers)
            if (assessed.tier.rank > tier.rank) {
                tier = assessed.tier
                detectedTitle = assessed.tagTitle
            }
        }

        for ((regex, code, info) in aircraftKeywordRules) {
            if (regex.containsMatchIn(combined)) {
                if (detectedType == null) detectedType = code
                if (info.second.rank > tier.rank) {
                    tier = info.second
                    if (detectedTitle == null) detectedTitle = info.first
                }
                break
            }
        }

        val hasLiveryOrSpecial = combined.contains("彩绘") || combined.contains("特涂") ||
            combined.contains("livery", ignoreCase = true) || combined.contains("主题航班")
        val hasAviationEvent = specialEventRegex.containsMatchIn(combined)

        if (hasLiveryOrSpecial && tier.rank < RarityTier.EPIC.rank) {
            tier = RarityTier.EPIC
            if (detectedTitle == null) detectedTitle = "特别彩绘涂装航班"
        }

        // Must have either a recognized rare aircraft OR special livery + aviation keyword
        if (tier == RarityTier.COMMON && !hasLiveryOrSpecial) return null
        if (!hasAviationEvent && detectedType == null && regMatch == null) return null

        // 2. Match Chinese/HK/TW airport
        var matchedAirport: Airport? = entry.explicitAirportIata?.let { iata ->
            AirportCatalog.all.firstOrNull { it.iata == iata }
        }
        if (matchedAirport == null) {
            for ((iata, aliases) in airportAliases) {
                if (aliases.any { alias -> combined.contains(alias, ignoreCase = true) }) {
                    matchedAirport = AirportCatalog.byIata(iata)
                    break
                }
            }
        }

        // For English international sources (AeroRoutes / SimpleFlying), keep only China-relevant or legendary jets
        val isChinaRelevant = matchedAirport != null ||
            combined.contains("中国") || combined.contains("民航") ||
            combined.contains("China", ignoreCase = true) ||
            combined.contains("Air China", ignoreCase = true) ||
            combined.contains("China Eastern", ignoreCase = true) ||
            combined.contains("China Southern", ignoreCase = true) ||
            combined.contains("Cathay", ignoreCase = true) ||
            combined.contains("Hainan", ignoreCase = true) ||
            combined.contains("Sichuan", ignoreCase = true) ||
            combined.contains("Xiamen", ignoreCase = true) ||
            combined.contains("Juneyao", ignoreCase = true) ||
            combined.contains("C919", ignoreCase = true)

        if (!isChinaRelevant && tier.rank < RarityTier.LEGENDARY.rank) return null

        val finalType = detectedType ?: if (hasLiveryOrSpecial) "B77W" else "A359"
        val finalTitle = detectedTitle ?: when {
            hasLiveryOrSpecial -> "特别涂装彩绘机"
            else -> "${finalType} 稀有航班"
        }

        // 3. Check user watch matches (registration, aircraft type, or followed airport)
        val matchesAirport = matchedAirport != null && matchedAirport.iata in followedAirports
        val matchesWatch = watchedIdentifiers.any { w ->
            val key = w.trim().uppercase()
            key.isNotEmpty() && (
                key == regMatch ||
                    key == finalType ||
                    (key == "A380" && finalType == "A388") ||
                    (key == "B747" && finalType.startsWith("B74")) ||
                    (key == "AN124" && finalType == "A124") ||
                    combined.contains(key, ignoreCase = true)
                )
        }
        if (matchesWatch) tier = RarityTier.MYTHIC

        // 4. Estimate planned arrival window (days ahead)
        val (daysAhead, dateLabel) = extractPlannedWindow(combined, entry.explicitDaysAhead, nowMs)

        // 5. Condense raw news title into crisp 1-2 line spotter digest
        val concise = buildConciseSummary(entry.title, matchedAirport, finalType)
        val stableId = "fc_${abs((matchedAirport?.iata.orEmpty() + finalType + concise.take(24)).hashCode()).toString(36)}"

        return RareForecastItem(
            id = stableId,
            airportIata = matchedAirport?.iata,
            airportNameCn = matchedAirport?.nameCn ?: "国内/亚太航线",
            aircraftTypeCode = finalType,
            aircraftTitle = if (regMatch != null && !finalTitle.contains(regMatch)) "$finalTitle · $regMatch" else finalTitle,
            registration = regMatch,
            rarityTier = tier,
            plannedDateLabel = dateLabel,
            daysUntilArrival = daysAhead,
            conciseSummary = concise,
            sourceName = entry.sourceName.take(12),
            sourceUrl = entry.url,
            publishedAtMs = entry.publishedAtMs,
            matchesFollowedAirport = matchesAirport,
            matchesWatchedAircraft = matchesWatch,
            isSimulated = false
        )
    }

    private fun extractPlannedWindow(
        text: String,
        explicitDays: Int?,
        nowMs: Long
    ): Pair<Int?, String> {
        if (explicitDays != null) {
            return explicitDays to formatDaysLabel(explicitDays)
        }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayDayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val currentYear = cal.get(Calendar.YEAR)

        // Relative Chinese words
        when {
            text.contains("明日") || text.contains("明天") || text.contains("tomorrow", ignoreCase = true) ->
                return 1 to "明日"
            text.contains("后天") ->
                return 2 to "2天后"
            text.contains("今日") || text.contains("今天") || text.contains("今起") ->
                return 0 to "今日"
            text.contains("本周末") || text.contains("周末") ->
                return 2 to "本周末"
            text.contains("下周") || text.contains("next week", ignoreCase = true) ->
                return 5 to "下周计划"
        }

        // Explicit Chinese date e.g. "1月4日"
        cnDateRegex.find(text)?.let { m ->
            val month = m.groupValues[1].toIntOrNull()
            val day = m.groupValues[2].toIntOrNull()
            if (month != null && day != null && month in 1..12 && day in 1..31) {
                val target = Calendar.getInstance().apply {
                    set(Calendar.YEAR, currentYear)
                    set(Calendar.MONTH, month - 1)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                var diff = target.get(Calendar.DAY_OF_YEAR) - todayDayOfYear
                if (diff < -180) diff += 365
                if (diff in 0..14) {
                    return diff to if (diff <= 3) formatDaysLabel(diff) else "${month}月${day}日"
                }
                return null to "${month}月${day}日"
            }
        }

        // AeroRoutes format e.g. "03JAN27" or "Jan 4"
        val monthMap = mapOf(
            "JAN" to 0, "FEB" to 1, "MAR" to 2, "APR" to 3, "MAY" to 4, "JUN" to 5,
            "JUL" to 6, "AUG" to 7, "SEP" to 8, "OCT" to 9, "NOV" to 10, "DEC" to 11
        )
        enDayMonthRegex.find(text)?.let { m ->
            val day = m.groupValues[1].toIntOrNull()
            val mon = monthMap[m.groupValues[2].uppercase(Locale.US)]
            if (day != null && mon != null) {
                val target = Calendar.getInstance().apply {
                    set(Calendar.YEAR, currentYear)
                    set(Calendar.MONTH, mon)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                var diff = target.get(Calendar.DAY_OF_YEAR) - todayDayOfYear
                if (diff < -180) diff += 365
                if (diff in 0..14) {
                    return diff to if (diff <= 3) formatDaysLabel(diff) else "${mon + 1}月${day}日"
                }
                return null to "${mon + 1}月${day}日"
            }
        }

        enMonthDayRegex.find(text)?.let { m ->
            val mon = monthMap[m.groupValues[1].take(3).uppercase(Locale.US)]
            val day = m.groupValues[2].toIntOrNull()
            if (day != null && mon != null) {
                val target = Calendar.getInstance().apply {
                    set(Calendar.YEAR, currentYear)
                    set(Calendar.MONTH, mon)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                var diff = target.get(Calendar.DAY_OF_YEAR) - todayDayOfYear
                if (diff < -180) diff += 365
                if (diff in 0..14) {
                    return diff to if (diff <= 3) formatDaysLabel(diff) else "${mon + 1}月${day}日"
                }
            }
        }

        return null to "近日动向"
    }

    private fun formatDaysLabel(days: Int): String = when (days) {
        0 -> "今日"
        1 -> "明日"
        2 -> "后天"
        else -> "${days}天后"
    }

    private fun buildConciseSummary(rawTitle: String, airport: Airport?, typeCode: String): String {
        var cleaned = rawTitle
            .replace(Regex("\\s*[-|｜_—]\\s*[^-|｜_—]{2,18}$"), "") // Strip trailing publisher suffix
            .replace(Regex("[【\\[].*?[】\\]]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length > 54) {
            cleaned = cleaned.take(53).trimEnd() + "…"
        }
        return cleaned.ifBlank { "${airport?.nameCn ?: "关注机场"} 预计有 $typeCode 稀有航班动态" }
    }

    private fun cleanHtml(input: String): String = input
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun parseRssDate(dateStr: String): Long {
        if (dateStr.isBlank()) return System.currentTimeMillis()
        val formats = listOf(
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (fmt in formats) {
            runCatching {
                val sdf = SimpleDateFormat(fmt, Locale.US)
                sdf.parse(dateStr)?.time?.let { return it }
            }
        }
        return System.currentTimeMillis()
    }

    private fun buildDemoForecasts(
        settings: AppSettings,
        followedAirports: Set<String>,
        watched: Set<String>
    ): List<RareForecastItem> {
        val primary = AirportCatalog.byIata(settings.selectedAirportIata)
        val secondIata = followedAirports.firstOrNull { it != primary.iata } ?: if (primary.iata == "PVG") "PEK" else "PVG"
        val second = AirportCatalog.byIata(secondIata)
        val thirdIata = followedAirports.firstOrNull { it != primary.iata && it != second.iata } ?: "CAN"
        val third = AirportCatalog.byIata(thirdIata)
        val now = System.currentTimeMillis()

        val list = listOf(
            RareForecastItem(
                id = "demo_fc_1_${primary.iata}",
                airportIata = primary.iata,
                airportNameCn = primary.nameCn,
                aircraftTypeCode = "A388",
                aircraftTitle = "空客 A380-800",
                registration = "A6-EUX",
                rarityTier = RarityTier.LEGENDARY,
                plannedDateLabel = "明日",
                daysUntilArrival = 1,
                conciseSummary = "阿联酋航空换季加密，明日午后计划由 A380 执飞降落${primary.nameCn}",
                sourceName = "演练情报",
                publishedAtMs = now - 2 * 3600_000L,
                matchesFollowedAirport = primary.iata in followedAirports,
                matchesWatchedAircraft = "A388" in watched || "A380" in watched,
                isSimulated = true
            ),
            RareForecastItem(
                id = "demo_fc_2_${primary.iata}",
                airportIata = primary.iata,
                airportNameCn = primary.nameCn,
                aircraftTypeCode = "B77W",
                aircraftTitle = "东航 进博号 彩绘 · B-2002",
                registration = "B-2002",
                rarityTier = RarityTier.EPIC,
                plannedDateLabel = "后天",
                daysUntilArrival = 2,
                conciseSummary = "主题彩绘机调配至干线航班，预计后天上午抵达${primary.nameCn}",
                sourceName = "演练情报",
                publishedAtMs = now - 5 * 3600_000L,
                matchesFollowedAirport = primary.iata in followedAirports,
                matchesWatchedAircraft = "B-2002" in watched,
                isSimulated = true
            ),
            RareForecastItem(
                id = "demo_fc_3_${second.iata}",
                airportIata = second.iata,
                airportNameCn = second.nameCn,
                aircraftTypeCode = "B748",
                aircraftTitle = "国航 波音 747-8 · B-2485",
                registration = "B-2485",
                rarityTier = RarityTier.LEGENDARY,
                plannedDateLabel = "3天后",
                daysUntilArrival = 3,
                conciseSummary = "四发旗舰波音 747-8 计划执飞国内精品快线，3天后降落${second.nameCn}",
                sourceName = "演练情报",
                publishedAtMs = now - 8 * 3600_000L,
                matchesFollowedAirport = second.iata in followedAirports,
                matchesWatchedAircraft = "B748" in watched || "B-2485" in watched,
                isSimulated = true
            ),
            RareForecastItem(
                id = "demo_fc_4_${third.iata}",
                airportIata = third.iata,
                airportNameCn = third.nameCn,
                aircraftTypeCode = "C919",
                aircraftTitle = "中国商飞 C919 · B-919A",
                registration = "B-919A",
                rarityTier = RarityTier.EPIC,
                plannedDateLabel = "4天后",
                daysUntilArrival = 4,
                conciseSummary = "国产大飞机 C919 计划执行新开验证航线，4天后飞抵${third.nameCn}",
                sourceName = "演练情报",
                publishedAtMs = now - 11 * 3600_000L,
                matchesFollowedAirport = third.iata in followedAirports,
                matchesWatchedAircraft = "B-919A" in watched || "C919" in watched,
                isSimulated = true
            ),
            RareForecastItem(
                id = "demo_fc_5_CGO",
                airportIata = "CGO",
                airportNameCn = "郑州新郑",
                aircraftTypeCode = "A124",
                aircraftTitle = "安-124",
                registration = "UR-82008",
                rarityTier = RarityTier.MYTHIC,
                plannedDateLabel = "5天后",
                daysUntilArrival = 5,
                conciseSummary = "特种大型包机货运任务预告，计划 5 天后经停郑州新郑机场",
                sourceName = "演练情报",
                publishedAtMs = now - 14 * 3600_000L,
                matchesFollowedAirport = "CGO" in followedAirports,
                matchesWatchedAircraft = "A124" in watched || "AN124" in watched,
                isSimulated = true
            )
        )
        return list.sortedWith(
            compareByDescending<RareForecastItem> { it.matchesWatchedAircraft }
                .thenByDescending { it.matchesFollowedAirport }
                .thenBy { it.daysUntilArrival ?: 99 }
        )
    }
}
