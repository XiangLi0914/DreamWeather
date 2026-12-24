package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.data.geo.LocalCitySuggestions
import io.github.xiangli0914.dreamweather.data.update.VersionComparator
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateAndDockTest {

    @Test
    fun localCitySuggestionsSupportPinyinInitialsAndSingleChar() {
        assertEquals("北京", LocalCitySuggestions.suggest("bj").first().displayName)
        assertEquals("北京", LocalCitySuggestions.suggest("北").first().displayName)
        assertTrue(LocalCitySuggestions.suggest("chang").any { it.displayName == "常德" })
        assertTrue(LocalCitySuggestions.suggest("tokyo").any { it.displayName == "东京" })
    }

    @Test
    fun versionComparisonHandlesTagsAndSuffixes() {
        assertTrue(VersionComparator.isNewer("v0.2.0", "0.1.0"))
        assertTrue(VersionComparator.isNewer("1.0.0", "0.9.9"))
        assertTrue(VersionComparator.isNewer("v0.1.1", "0.1.0-debug"))
        assertFalse(VersionComparator.isNewer("v0.1.0", "0.1.0"))
        assertFalse(VersionComparator.isNewer("0.0.9", "0.1.0"))
        assertFalse(VersionComparator.isNewer("0.1.0", "0.1.0-debug"))
    }

    @Test
    fun dockPlacesGpsFirstAndPinnedCitiesAfter() {
        val gps = SavedLocation(SavedLocation.GPS_ID, "当前位置", null, null, 39.9, 116.4, isCurrentGps = true, sortOrder = -1)
        val c1 = SavedLocation("c1", "上海", null, null, 31.2, 121.5, pinnedOnDock = false, sortOrder = 0)
        val c2 = SavedLocation("c2", "广州", null, null, 23.1, 113.2, pinnedOnDock = true, sortOrder = 1)
        val c3 = SavedLocation("c3", "深圳", null, null, 22.5, 114.0, pinnedOnDock = true, sortOrder = 2)
        val c4 = SavedLocation("c4", "成都", null, null, 30.6, 104.0, pinnedOnDock = false, sortOrder = 3)

        val dock = SavedLocation.resolveDockCities(listOf(gps, c1, c2, c3, c4))
        assertEquals(3, dock.size)
        // 首位为 GPS，右侧依次为已钉选的自选城市
        assertEquals(SavedLocation.GPS_ID, dock[0].id)
        assertEquals("c2", dock[1].id)
        assertEquals("c3", dock[2].id)
    }

    @Test
    fun dockFallsBackToFirstCitiesWhenNonePinned() {
        val gps = SavedLocation(SavedLocation.GPS_ID, "定位", null, null, 39.9, 116.4, isCurrentGps = true, sortOrder = -1)
        val c1 = SavedLocation("c1", "北京", null, null, 39.9, 116.4, sortOrder = 0)
        val c2 = SavedLocation("c2", "东京", null, null, 35.6, 139.7, sortOrder = 1)

        val dockWithGps = SavedLocation.resolveDockCities(listOf(gps, c1, c2))
        assertEquals(listOf(SavedLocation.GPS_ID, "c1", "c2"), dockWithGps.map { it.id })

        val dockWithoutGps = SavedLocation.resolveDockCities(listOf(c1, c2))
        assertEquals(listOf("c1", "c2"), dockWithoutGps.map { it.id })
    }
}
