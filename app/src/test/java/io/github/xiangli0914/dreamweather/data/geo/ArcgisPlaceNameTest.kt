package io.github.xiangli0914.dreamweather.data.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class ArcgisPlaceNameTest {

    @Test
    fun extractsTownOrSpotFromConcatenatedChineseAddress() {
        assertEquals(
            "花明楼镇",
            ArcgisPlaceClient.cleanChineseHierarchicalName("湖南省长沙市宁乡市花明楼镇", "", "", ""),
        )
        assertEquals(
            "五一广场",
            ArcgisPlaceClient.cleanChineseHierarchicalName("湖南省长沙市芙蓉区五一广场", "湖南省", "长沙市", "芙蓉区"),
        )
        assertEquals(
            "玉潭街道",
            ArcgisPlaceClient.cleanChineseHierarchicalName("湖南省长沙市宁乡市玉潭街道", "湖南省", "长沙市", "宁乡市"),
        )
        assertEquals(
            "宁乡市",
            ArcgisPlaceClient.cleanChineseHierarchicalName("湖南省长沙市宁乡市", "", "", ""),
        )
    }

    @Test
    fun buildsProvinceCityDistrictSubtitleEvenWhenStructuredFieldsMissing() {
        assertEquals(
            "湖南省 · 长沙市 · 宁乡市",
            ArcgisPlaceClient.buildCleanSubtitle(
                primary = "花明楼镇",
                neighborhood = "",
                district = "",
                city = "",
                region = "",
                placeAddr = "湖南省长沙市宁乡市花明楼镇",
            ),
        )
        assertEquals(
            "湖南省 · 长沙市 · 芙蓉区 · 定王台街道",
            ArcgisPlaceClient.buildCleanSubtitle(
                primary = "五一广场",
                neighborhood = "定王台街道",
                district = "芙蓉区",
                city = "长沙市",
                region = "湖南省",
                placeAddr = "湖南省长沙市芙蓉区定王台街道",
            ),
        )
    }
}
