package io.github.xiangli0914.dreamweather.data.geo

import io.github.xiangli0914.dreamweather.domain.model.GeoResult
import kotlin.math.abs

/**
 * 极轻量本地常用城市索引：支持中文单字、全拼、首字母缩写、英文名 0ms 即时联想，
 * 并与在线 Open-Meteo Geocoding 结果去重合并。
 */
object LocalCitySuggestions {

    private data class Entry(
        val geo: GeoResult,
        val pinyin: String,
        val initials: String,
        val english: String,
        val aliases: String = "",
    )

    private val entries: List<Entry> = listOf(
        e("北京", "北京市", "中国", 39.9042, 116.4074, "beijing", "bj", "beijing"),
        e("上海", "上海市", "中国", 31.2304, 121.4737, "shanghai", "sh", "shanghai"),
        e("广州", "广东省", "中国", 23.1291, 113.2644, "guangzhou", "gz", "guangzhou"),
        e("深圳", "广东省", "中国", 22.5431, 114.0579, "shenzhen", "sz", "shenzhen"),
        e("成都", "四川省", "中国", 30.5728, 104.0668, "chengdu", "cd", "chengdu"),
        e("杭州", "浙江省", "中国", 30.2741, 120.1551, "hangzhou", "hz", "hangzhou"),
        e("重庆", "重庆市", "中国", 29.5630, 106.5516, "chongqing", "cq", "chongqing"),
        e("武汉", "湖北省", "中国", 30.5928, 114.3055, "wuhan", "wh", "wuhan"),
        e("西安", "陕西省", "中国", 34.3416, 108.9398, "xian", "xa", "xi'an"),
        e("南京", "江苏省", "中国", 32.0603, 118.7969, "nanjing", "nj", "nanjing"),
        e("苏州", "江苏省", "中国", 31.2989, 120.5853, "suzhou", "sz", "suzhou"),
        e("长沙", "湖南省", "中国", 28.2282, 112.9388, "changsha", "cs", "changsha"),
        e("宁乡市", "长沙市 · 湖南省", "中国", 28.2774, 112.5518, "ningxiang", "nx", "ningxiang"),
        e("浏阳市", "长沙市 · 湖南省", "中国", 28.1637, 113.6431, "liuyang", "ly", "liuyang"),
        e("常德", "湖南省", "中国", 29.0316, 111.6985, "changde", "cd", "changde"),
        e("株洲", "湖南省", "中国", 27.8274, 113.1338, "zhuzhou", "zz", "zhuzhou"),
        e("湘潭", "湖南省", "中国", 27.8297, 112.9441, "xiangtan", "xt", "xiangtan"),
        e("衡阳", "湖南省", "中国", 26.8932, 112.5719, "hengyang", "hy", "hengyang"),
        e("岳阳", "湖南省", "中国", 29.3571, 113.1289, "yueyang", "yy", "yueyang"),
        e("张家界", "湖南省", "中国", 29.1171, 110.4792, "zhangjiajie", "zjj", "zhangjiajie"),
        e("郴州", "湖南省", "中国", 25.7705, 113.0147, "chenzhou", "cz", "chenzhou"),
        e("东莞", "广东省", "中国", 23.0207, 113.7518, "dongguan", "dg", "dongguan"),
        e("佛山", "广东省", "中国", 23.0215, 113.1214, "foshan", "fs", "foshan"),
        e("珠海", "广东省", "中国", 22.2710, 113.5767, "zhuhai", "zh", "zhuhai"),
        e("宁波", "浙江省", "中国", 29.8683, 121.5440, "ningbo", "nb", "ningbo"),
        e("温州", "浙江省", "中国", 27.9938, 120.6994, "wenzhou", "wz", "wenzhou"),
        e("义乌市", "金华市 · 浙江省", "中国", 29.3068, 120.0750, "yiwu", "yw", "yiwu"),
        e("无锡", "江苏省", "中国", 31.4912, 120.3119, "wuxi", "wx", "wuxi"),
        e("昆山市", "苏州市 · 江苏省", "中国", 31.3856, 120.9807, "kunshan", "ks", "kunshan"),
        e("桂林", "广西", "中国", 25.2736, 110.2900, "guilin", "gl", "guilin"),
        e("天津", "天津市", "中国", 39.0842, 117.2009, "tianjin", "tj", "tianjin"),
        e("郑州", "河南省", "中国", 34.7466, 113.6253, "zhengzhou", "zz", "zhengzhou"),
        e("青岛", "山东省", "中国", 36.0671, 120.3826, "qingdao", "qd", "qingdao"),
        e("济南", "山东省", "中国", 36.6512, 117.1201, "jinan", "jn", "jinan"),
        e("厦门", "福建省", "中国", 24.4798, 118.0894, "xiamen", "xm", "xiamen"),
        e("福州", "福建省", "中国", 26.0745, 119.2965, "fuzhou", "fz", "fuzhou"),
        e("合肥", "安徽省", "中国", 31.8206, 117.2272, "hefei", "hf", "hefei"),
        e("昆明", "云南省", "中国", 24.8801, 102.8329, "kunming", "km", "kunming"),
        e("沈阳", "辽宁省", "中国", 41.8057, 123.4315, "shenyang", "sy", "shenyang"),
        e("大连", "辽宁省", "中国", 38.9140, 121.6147, "dalian", "dl", "dalian"),
        e("哈尔滨", "黑龙江省", "中国", 45.8038, 126.5350, "haerbin", "heb", "harbin"),
        e("长春", "吉林省", "中国", 43.8171, 125.3235, "changchun", "cc", "changchun"),
        e("南昌", "江西省", "中国", 28.6820, 115.8579, "nanchang", "nc", "nanchang"),
        e("南宁", "广西", "中国", 22.8170, 108.3665, "nanning", "nn", "nanning"),
        e("贵阳", "贵州省", "中国", 26.6470, 106.6302, "guiyang", "gy", "guiyang"),
        e("海口", "海南省", "中国", 20.0440, 110.1999, "haikou", "hk", "haikou"),
        e("三亚", "海南省", "中国", 18.2528, 109.5119, "sanya", "sy", "sanya"),
        e("太原", "山西省", "中国", 37.8706, 112.5489, "taiyuan", "ty", "taiyuan"),
        e("石家庄", "河北省", "中国", 38.0428, 114.5149, "shijiazhuang", "sjz", "shijiazhuang"),
        e("兰州", "甘肃省", "中国", 36.0611, 103.8343, "lanzhou", "lz", "lanzhou"),
        e("乌鲁木齐", "新疆", "中国", 43.8256, 87.6168, "wulumuqi", "wlmq", "urumqi"),
        e("拉萨", "西藏", "中国", 29.6500, 91.1000, "lasa", "ls", "lhasa"),
        e("香港", null, "中国", 22.3193, 114.1694, "xianggang", "xg", "hong kong"),
        e("澳门", null, "中国", 22.1987, 113.5439, "aomen", "am", "macau"),
        e("台北", "台湾", "中国", 25.0330, 121.5654, "taibei", "tb", "taipei"),
        e("东京", "东京都", "日本", 35.6762, 139.6503, "dongjing", "dj", "tokyo"),
        e("大阪", "大阪府", "日本", 34.6937, 135.5023, "daban", "db", "osaka"),
        e("京都", "京都府", "日本", 35.0116, 135.7681, "jingdu", "jd", "kyoto"),
        e("横滨", "神奈川县", "日本", 35.4437, 139.6380, "hengbin", "hb", "yokohama"),
        e("名古屋", "爱知县", "日本", 35.1815, 136.9066, "mingguwu", "mgw", "nagoya"),
        e("札幌", "北海道", "日本", 43.0618, 141.3545, "zhahuang", "zh", "sapporo"),
        e("福冈", "福冈县", "日本", 33.5902, 130.4017, "fugang", "fg", "fukuoka"),
        e("那霸", "冲绳县", "日本", 26.2124, 127.6809, "naba", "nb", "naha", "冲绳"),
        e("首尔", "首尔特别市", "韩国", 37.5665, 126.9780, "shouer", "se", "seoul"),
        e("釜山", "釜山广域市", "韩国", 35.1796, 129.0756, "fushan", "fs", "busan"),
        e("济州", "济州特别自治道", "韩国", 33.4996, 126.5312, "jizhou", "jz", "jeju", "济州岛"),
        e("新加坡", null, "新加坡", 1.3521, 103.8198, "xinjiapo", "xjp", "singapore"),
        e("曼谷", "曼谷直辖市", "泰国", 13.7563, 100.5018, "mangu", "mg", "bangkok"),
        e("清迈", "清迈府", "泰国", 18.7883, 98.9853, "qingmai", "qm", "chiang mai"),
        e("普吉", "普吉府", "泰国", 7.8804, 98.3923, "puji", "pj", "phuket", "普吉岛"),
        e("吉隆坡", "联邦直辖区", "马来西亚", 3.1390, 101.6869, "jilongpo", "jlp", "kuala lumpur"),
        e("河内", "河内市", "越南", 21.0285, 105.8542, "henei", "hn", "hanoi"),
        e("胡志明市", "南部", "越南", 10.8231, 106.6297, "huzhiming", "hzm", "ho chi minh"),
        e("马尼拉", "大马尼拉", "菲律宾", 14.5995, 120.9842, "manila", "mnl", "manila"),
        e("雅加达", "雅加达特区", "印度尼西亚", -6.2088, 106.8456, "yajiada", "yjd", "jakarta"),
        e("巴厘岛", "巴厘省", "印度尼西亚", -8.4095, 115.1889, "balidao", "bld", "bali"),
        e("新德里", "德里国家首都辖区", "印度", 28.6139, 77.2090, "xindeli", "xdl", "new delhi", "德里"),
        e("孟买", "马哈拉施特拉邦", "印度", 19.0760, 72.8777, "mengmai", "mm", "mumbai"),
        e("迪拜", "迪拜酋长国", "阿联酋", 25.2048, 55.2708, "dibai", "db", "dubai"),
        e("阿布扎比", "阿布扎比酋长国", "阿联酋", 24.4539, 54.3773, "abuzhabi", "abzb", "abu dhabi"),
        e("纽约", "纽约州", "美国", 40.7128, -74.0060, "niuyue", "ny", "new york"),
        e("洛杉矶", "加利福尼亚州", "美国", 34.0522, -118.2437, "luoshanji", "lsj", "los angeles"),
        e("旧金山", "加利福尼亚州", "美国", 37.7749, -122.4194, "jiujinshan", "jjs", "san francisco", "三藩市 圣弗朗西斯科"),
        e("休斯顿", "得克萨斯州", "美国", 29.7604, -95.3698, "xiusidun", "xsd", "houston", "休斯敦 休士顿"),
        e("达拉斯", "得克萨斯州", "美国", 32.7767, -96.7970, "dalasi", "dls", "dallas"),
        e("奥斯汀", "得克萨斯州", "美国", 30.2672, -97.7431, "aositing", "ast", "austin"),
        e("芝加哥", "伊利诺伊州", "美国", 41.8781, -87.6298, "zhijiage", "zjg", "chicago"),
        e("西雅图", "华盛顿州", "美国", 47.6062, -122.3321, "xiyatu", "xyt", "seattle"),
        e("波士顿", "马萨诸塞州", "美国", 42.3601, -71.0589, "boshidun", "bsd", "boston"),
        e("华盛顿", "哥伦比亚特区", "美国", 38.9072, -77.0369, "huashengdun", "hsd", "washington"),
        e("迈阿密", "佛罗里达州", "美国", 25.7617, -80.1918, "maiami", "mam", "miami"),
        e("亚特兰大", "佐治亚州", "美国", 33.7490, -84.3880, "yatelanda", "ytld", "atlanta"),
        e("拉斯维加斯", "内华达州", "美国", 36.1699, -115.1398, "lasiweijiasi", "lswjs", "las vegas"),
        e("费城", "宾夕法尼亚州", "美国", 39.9526, -75.1652, "feicheng", "fc", "philadelphia"),
        e("丹佛", "科罗拉多州", "美国", 39.7392, -104.9903, "danfo", "df", "denver"),
        e("凤凰城", "亚利桑那州", "美国", 33.4484, -112.0740, "fenghuangcheng", "fhc", "phoenix", "菲尼克斯"),
        e("多伦多", "安大略省", "加拿大", 43.6532, -79.3832, "duolunduo", "dld", "toronto"),
        e("温哥华", "不列颠哥伦比亚省", "加拿大", 49.2827, -123.1207, "wengehua", "wgh", "vancouver"),
        e("蒙特利尔", "魁北克省", "加拿大", 45.5017, -73.5673, "mengtelier", "mtle", "montreal"),
        e("渥太华", "安大略省", "加拿大", 45.4215, -75.6972, "wotaihua", "wth", "ottawa"),
        e("卡尔加里", "艾伯塔省", "加拿大", 51.0447, -114.0719, "kaerjiali", "kejl", "calgary"),
        e("伦敦", "英格兰", "英国", 51.5074, -0.1278, "lundun", "ld", "london"),
        e("曼彻斯特", "英格兰", "英国", 53.4808, -2.2426, "manchesite", "mcst", "manchester"),
        e("爱丁堡", "苏格兰", "英国", 55.9533, -3.1883, "aidingbao", "adb", "edinburgh"),
        e("巴黎", "法兰西岛大区", "法国", 48.8566, 2.3522, "bali", "bl", "paris"),
        e("马赛", "普罗旺斯大区", "法国", 43.2965, 5.3698, "masai", "ms", "marseille"),
        e("里昂", "奥弗涅大区", "法国", 45.7640, 4.8357, "liang", "la", "lyon"),
        e("柏林", "柏林州", "德国", 52.5200, 13.4050, "bolin", "bl", "berlin"),
        e("慕尼黑", "巴伐利亚州", "德国", 48.1351, 11.5820, "munihei", "mnh", "munich"),
        e("法兰克福", "黑森州", "德国", 50.1109, 8.6821, "falankefu", "flkf", "frankfurt"),
        e("汉堡", "汉堡州", "德国", 53.5511, 9.9937, "hanbao", "hb", "hamburg"),
        e("罗马", "拉齐奥大区", "意大利", 41.9028, 12.4964, "luoma", "lm", "rome"),
        e("米兰", "伦巴第大区", "意大利", 45.4642, 9.1900, "milan", "ml", "milan"),
        e("威尼斯", "威尼托大区", "意大利", 45.4408, 12.3155, "weinisi", "wns", "venice"),
        e("马德里", "马德里自治区", "西班牙", 40.4168, -3.7038, "madeli", "mdl", "madrid"),
        e("巴塞罗那", "加泰罗尼亚", "西班牙", 41.3874, 2.1686, "basailuona", "bsln", "barcelona"),
        e("阿姆斯特丹", "北荷兰省", "荷兰", 52.3676, 4.9041, "amusitedan", "amstd", "amsterdam"),
        e("布鲁塞尔", "布鲁塞尔大区", "比利时", 50.8503, 4.3517, "bulusaier", "blse", "brussels"),
        e("苏黎世", "苏黎世州", "瑞士", 47.3769, 8.5417, "sulishi", "sls", "zurich"),
        e("日内瓦", "日内瓦州", "瑞士", 46.2044, 6.1432, "rineiwa", "rnw", "geneva"),
        e("维也纳", "维也纳州", "奥地利", 48.2082, 16.3738, "weiyena", "wyn", "vienna"),
        e("布拉格", "布拉格直辖市", "捷克", 50.0755, 14.4378, "bulage", "blg", "prague"),
        e("华沙", "马佐夫舍省", "波兰", 52.2297, 21.0122, "huasha", "hs", "warsaw"),
        e("斯德哥尔摩", "斯德哥尔摩省", "瑞典", 59.3293, 18.0686, "sidegeermo", "sdgem", "stockholm"),
        e("奥斯陆", "奥斯陆郡", "挪威", 59.9139, 10.7522, "aosilu", "asl", "oslo"),
        e("哥本哈根", "首都大区", "丹麦", 55.6761, 12.5683, "gebenhagen", "gbhg", "copenhagen"),
        e("赫尔辛基", "新地区", "芬兰", 60.1699, 24.9384, "heerxinji", "hexj", "helsinki"),
        e("莫斯科", "莫斯科联邦直辖市", "俄罗斯", 55.7558, 37.6173, "mosike", "msk", "moscow"),
        e("圣彼得堡", "圣彼得堡直辖市", "俄罗斯", 59.9311, 30.3609, "shengbidebao", "sbdb", "saint petersburg"),
        e("伊斯坦布尔", "伊斯坦布尔省", "土耳其", 41.0082, 28.9784, "yisitanbuer", "ystbe", "istanbul"),
        e("雅典", "阿提卡大区", "希腊", 37.9838, 23.7275, "yadian", "yd", "athens"),
        e("悉尼", "新南威尔士州", "澳大利亚", -33.8688, 151.2093, "xini", "xn", "sydney", "雪梨"),
        e("墨尔本", "维多利亚州", "澳大利亚", -37.8136, 144.9631, "moerben", "meb", "melbourne"),
        e("布里斯班", "昆士兰州", "澳大利亚", -27.4698, 153.0251, "bulisiban", "blsb", "brisbane"),
        e("奥克兰", "奥克兰大区", "新西兰", -36.8509, 174.7645, "aokelan", "akl", "auckland"),
        e("圣保罗", "圣保罗州", "巴西", -23.5505, -46.6333, "shengbaoluo", "sbl", "sao paulo"),
        e("里约热内卢", "里约热内卢州", "巴西", -22.9068, -43.1729, "liyuereneilu", "ly", "rio de janeiro"),
        e("布宜诺斯艾利斯", "联邦首都", "阿根廷", -34.6037, -58.3816, "buyinuosiailisi", "by", "buenos aires"),
        e("墨西哥城", "墨西哥城联邦区", "墨西哥", 19.4326, -99.1332, "moxigecheng", "mxg", "mexico city"),
        e("开罗", "开罗省", "埃及", 30.0444, 31.2357, "kailuo", "kl", "cairo"),
        e("约翰内斯堡", "豪登省", "南非", -26.2041, 28.0473, "yuehanneisibao", "yhnsb", "johannesburg"),
    )

    val popularCities: List<GeoResult> = entries.take(12).map { it.geo }

    fun suggest(query: String, limit: Int = 10): List<GeoResult> {
        val raw = query.trim().lowercase()
        if (raw.isEmpty()) return emptyList()
        val q = OpenMeteoGeocodingProvider.stripAdminSuffix(raw).lowercase().ifBlank { raw }
        val builtin = entries
            .mapNotNull { entry ->
                val name = entry.geo.displayName.lowercase()
                val strippedName = OpenMeteoGeocodingProvider.stripAdminSuffix(name)
                val admin = entry.geo.adminArea?.lowercase().orEmpty()
                val score = when {
                    name == raw || strippedName == q || entry.pinyin == raw || entry.english == raw ||
                        entry.initials == raw || entry.aliases.split(' ').any { it == raw || it == q } -> 100
                    name.startsWith(q) || strippedName.startsWith(q) || entry.pinyin.startsWith(raw) ||
                        entry.english.startsWith(raw) || entry.aliases.contains(q) -> 80
                    entry.initials.startsWith(raw) -> 70
                    name.contains(q) || admin.contains(q) || entry.pinyin.contains(raw) || entry.english.contains(raw) -> 50
                    else -> 0
                }
                if (score > 0) entry.geo to score else null
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }

        // 结合全国 3,577+ 省/市/区/县全量离线坐标索引（0ms 瞬出）
        val cnMatches = CnPlaceIndex.search(query, limit = limit)
        if (cnMatches.isEmpty()) return builtin
        if (builtin.isEmpty()) return cnMatches
        return merge(local = builtin, remote = cnMatches, maxItems = limit)
    }

    /**
     * 将本地秒出联想与在线精准地点结果去重合并（500m 精细粒度，确保同县/同区下的具体街道、小区、镇全保留）。
     * remote 排在前面，同名且同行政区（或 5km 内）时优先保留 remote 的更精确坐标与层级。
     */
    fun merge(local: List<GeoResult>, remote: List<GeoResult>, maxItems: Int = 18): List<GeoResult> {
        val out = mutableListOf<GeoResult>()
        fun addUnique(item: GeoResult) {
            val itemShort = OpenMeteoGeocodingProvider.stripAdminSuffix(item.displayName)
            val dup = out.any {
                val itShort = OpenMeteoGeocodingProvider.stripAdminSuffix(it.displayName)
                val exactSame = abs(it.lat - item.lat) < 0.004 && abs(it.lon - item.lon) < 0.004 &&
                    it.displayName == item.displayName
                val sameCityEntry = (it.displayName == item.displayName || itShort == itemShort) &&
                    abs(it.lat - item.lat) < 0.08 && abs(it.lon - item.lon) < 0.08
                exactSame || sameCityEntry
            }
            if (!dup) out += item
        }
        remote.forEach(::addUnique)
        local.forEach(::addUnique)
        return out.take(maxItems)
    }

    private fun e(
        name: String,
        admin: String?,
        country: String,
        lat: Double,
        lon: Double,
        pinyin: String,
        initials: String,
        english: String,
        aliases: String = "",
    ) = Entry(GeoResult(lat, lon, name, admin, country), pinyin, initials, english, aliases)
}
