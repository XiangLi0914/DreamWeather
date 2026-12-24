package io.github.xiangli0914.dreamweather.data.geo

import io.github.xiangli0914.dreamweather.data.network.HttpClientFactory
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File

class CnPlaceSearchTest {

    companion object {
        @JvmStatic
        @BeforeClass
        fun loadRealAsset() {
            val candidates = listOf(
                File("src/main/assets/cn_places.tsv"),
                File("app/src/main/assets/cn_places.tsv"),
            )
            val asset = candidates.firstOrNull { it.exists() }
                ?: error("cn_places.tsv not found in ${File(".").absolutePath}")
            asset.inputStream().use { CnPlaceIndex.loadFromPlainStream(it) }
        }
    }

    @Test
    fun indexLoadsOverThreeThousandChinaPlaces() {
        assertTrue("Expected > 3000 China places, got ${CnPlaceIndex.size()}", CnPlaceIndex.size() > 3000)
        val nx = CnPlaceIndex.findById("101250102")
        assertNotNull(nx)
        assertEquals("宁乡", nx!!.name)
        assertEquals("湖南省 · 长沙市", nx.geo.adminArea)
    }

    @Test
    fun searchMatchesCountyWithProvinceAndCitySubtitle() {
        val r1 = CnPlaceIndex.search("宁乡市")
        assertTrue(r1.isNotEmpty())
        assertEquals("宁乡", r1.first().displayName)
        assertEquals("湖南省 · 长沙市", r1.first().adminArea)

        val r2 = CnPlaceIndex.search("长沙 宁乡")
        assertTrue(r2.isNotEmpty())
        assertEquals("宁乡", r2.first().displayName)

        val r3 = CnPlaceIndex.search("ningxiang")
        assertTrue(r3.isNotEmpty())
        assertEquals("宁乡", r3.first().displayName)

        val r4 = CnPlaceIndex.search("岳麓区")
        assertTrue(r4.isNotEmpty())
        assertEquals("岳麓", r4.first().displayName)
        assertEquals("湖南省 · 长沙市", r4.first().adminArea)
    }

    @Test
    fun cnWeatherPlaceClientParsesTownshipsWithCountyCoords() {
        val sample = """([
            {"ref":"101250102~hunan~宁乡~Ningxiang~宁乡~Ningxiang~731~410600~NX~湖南"},
            {"ref":"101250102010~hunan~花明楼镇~huaminglouzhen~宁乡~ningxiang~0731~410600~hunan~湖南"},
            {"ref":"101250102011~hunan~黄材镇~huangcaizhen~宁乡~ningxiang~0731~410600~hunan~湖南"}
        ])"""
        val client = CnWeatherPlaceClient(OkHttpClient(), HttpClientFactory.json)
        val list = client.parseResponse(sample)
        assertEquals(3, list.size)

        val town = list[1]
        assertEquals("花明楼镇", town.displayName)
        assertEquals("湖南省 · 长沙市 · 宁乡", town.adminArea)
        assertTrue(town.lat in 28.0..28.5 && town.lon in 112.0..113.0)

        assertEquals(listOf("玉潭街道", "玉潭"), client.buildSearchTerms("玉潭街道"))
        assertEquals(listOf("宁乡市", "宁乡"), client.buildSearchTerms("宁乡市"))
        assertEquals(listOf("长沙 花明楼镇", "长沙 花明楼", "花明楼镇", "花明楼"), client.buildSearchTerms("长沙 花明楼镇"))
    }

    @Test
    fun enrichAdminAreaFillsMissingProvinceCityCountyByCoords() {
        val bare = io.github.xiangli0914.dreamweather.domain.model.GeoResult(
            lat = 28.2539,
            lon = 112.5532,
            displayName = "花明楼镇",
            adminArea = null,
            country = "中国",
        )
        val enriched = CnPlaceIndex.enrichAdminArea(bare)
        assertEquals("湖南省 · 长沙市 · 宁乡", enriched.adminArea)
    }

    @Test
    fun globalCitiesInstantLookupHasCountryAndRegion() {
        val h1 = LocalCitySuggestions.suggest("休斯顿").firstOrNull()
        assertNotNull(h1)
        assertEquals("休斯顿", h1!!.displayName)
        assertEquals("得克萨斯州", h1.adminArea)
        assertEquals("美国", h1.country)

        val h2 = LocalCitySuggestions.suggest("休斯敦").firstOrNull()
        assertNotNull(h2)
        assertEquals("休斯顿", h2!!.displayName)

        val h3 = LocalCitySuggestions.suggest("houston").firstOrNull()
        assertNotNull(h3)
        assertEquals("休斯顿", h3!!.displayName)
    }
}
