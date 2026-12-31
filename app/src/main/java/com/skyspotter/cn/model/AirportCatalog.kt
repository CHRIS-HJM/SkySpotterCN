package com.skyspotter.cn.model

object AirportCatalog {
    val all: List<Airport> = listOf(
        Airport("PVG", "ZSPD", "上海浦东", "上海", 31.1434, 121.8052, 345.0),
        Airport("SHA", "ZSSS", "上海虹桥", "上海", 31.1979, 121.3363, 355.0),
        Airport("PEK", "ZBAA", "北京首都", "北京", 40.0799, 116.6031, 358.0),
        Airport("PKX", "ZBAD", "北京大兴", "北京", 39.5098, 116.4105, 350.0),
        Airport("CAN", "ZGGG", "广州白云", "广州", 23.3924, 113.2988, 17.0),
        Airport("SZX", "ZGSZ", "深圳宝安", "深圳", 22.6393, 113.8107, 150.0),
        Airport("TFU", "ZUTF", "成都天府", "成都", 30.3125, 104.4414, 11.0),
        Airport("CTU", "ZUUU", "成都双流", "成都", 30.5785, 103.9471, 20.0),
        Airport("CKG", "ZUCK", "重庆江北", "重庆", 29.7192, 106.6417, 22.0),
        Airport("HGH", "ZSHC", "杭州萧山", "杭州", 30.2295, 120.4344, 65.0),
        Airport("NKG", "ZSNJ", "南京禄口", "南京", 31.7420, 118.8620, 58.0),
        Airport("XIY", "ZLXY", "西安咸阳", "西安", 34.4471, 108.7516, 48.0),
        Airport("WUH", "ZHHH", "武汉天河", "武汉", 30.7838, 114.2081, 38.0),
        Airport("KMG", "ZPPP", "昆明长水", "昆明", 25.1019, 102.9292, 28.0),
        Airport("XMN", "ZSAM", "厦门高崎", "厦门", 24.5440, 118.1277, 48.0),
        Airport("TAO", "ZSQD", "青岛胶东", "青岛", 36.3661, 120.0894, 345.0),
        Airport("CGO", "ZHCC", "郑州新郑", "郑州", 34.5197, 113.8409, 116.0),
        Airport("CSX", "ZGHA", "长沙黄花", "长沙", 28.1892, 113.2196, 178.0),
        Airport("HAK", "ZJHK", "海口美兰", "海口", 19.9349, 110.4590, 88.0),
        Airport("SYX", "ZJSY", "三亚凤凰", "三亚", 18.3029, 109.4123, 78.0),
        Airport("HKG", "VHHH", "香港赤鱲角", "香港", 22.3080, 113.9185, 73.0),
        Airport("TPE", "RCTP", "台北桃园", "台北", 25.0777, 121.2328, 52.0)
    )

    fun byIata(iata: String): Airport =
        all.firstOrNull { it.iata.equals(iata, ignoreCase = true) } ?: all.first()
}
