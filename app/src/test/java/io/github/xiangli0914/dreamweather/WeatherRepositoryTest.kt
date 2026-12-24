package io.github.xiangli0914.dreamweather

import io.github.xiangli0914.dreamweather.core.result.AppError
import io.github.xiangli0914.dreamweather.data.local.WeatherCacheStore
import io.github.xiangli0914.dreamweather.data.repository.WeatherRepositoryImpl
import io.github.xiangli0914.dreamweather.domain.model.CurrentWeather
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherCondition
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCapabilities
import io.github.xiangli0914.dreamweather.domain.provider.ProviderCredentials
import io.github.xiangli0914.dreamweather.domain.provider.WeatherProvider
import io.github.xiangli0914.dreamweather.domain.repository.CachedWeather
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRepositoryTest {

    private class InMemoryCache : WeatherCacheStore {
        private val map = mutableMapOf<Pair<String, String>, CachedWeather>()
        override suspend fun get(locationId: String, sourceId: String): CachedWeather? = map[locationId to sourceId]
        override suspend fun put(locationId: String, sourceId: String, snapshot: WeatherSnapshot, expiresAtEpochSec: Long) {
            map[locationId to sourceId] = CachedWeather(snapshot, snapshot.fetchedAtEpochSec, expiresAtEpochSec)
        }
        override suspend fun deleteForLocation(locationId: String) {
            map.keys.removeAll { it.first == locationId }
        }
        override suspend fun clearAll() = map.clear()
        override suspend fun sizeBytes(): Long = map.size * 512L
    }

    private class FakeProvider(
        override val id: String,
        var nextResult: () -> Result<WeatherSnapshot>,
    ) : WeatherProvider {
        var callCount = 0
        override val displayName = id
        override val attribution = id
        override val attributionUrl = "https://example.com"
        override val capabilities = ProviderCapabilities(
            hasMinutelyRain = false,
            hasAirQuality = false,
            hasAlerts = false,
            maxForecastDays = 7,
            requiresApiKey = false,
            cacheTtlSec = 1800,
            minRefreshIntervalSec = 60,
        )

        override suspend fun fetchWeather(lat: Double, lon: Double, credentials: ProviderCredentials?): Result<WeatherSnapshot> {
            callCount++
            return nextResult()
        }
    }

    private val loc = SavedLocation("loc1", "Beijing", null, "CN", 39.9, 116.4)

    private fun sampleSnapshot(sourceId: String, tempC: Double, fetchedAt: Long) = WeatherSnapshot(
        sourceId = sourceId,
        fetchedAtEpochSec = fetchedAt,
        current = CurrentWeather(fetchedAt, WeatherCondition.CLEAR, true, tempC),
    )

    @Test
    fun cacheHitAndExpiryAndStaleFallback() = runTest {
        var now = 10_000L
        val cache = InMemoryCache()
        val p1 = FakeProvider("open-meteo") { Result.success(sampleSnapshot("open-meteo", 20.0, now)) }
        val p2 = FakeProvider("met-no") { Result.success(sampleSnapshot("met-no", 18.0, now)) }
        val repo = WeatherRepositoryImpl(mapOf(p1.id to p1, p2.id to p2), cache, clock = { now })

        // 1. 首次拉取走网络
        val first = repo.load(loc, "open-meteo", force = false)
        assertFalse(first.fromCache)
        assertNull(first.error)
        assertEquals(20.0, first.snapshot!!.current.temperatureC, 1e-6)
        assertEquals(1, p1.callCount)

        // 2. TTL 内自动加载命中缓存
        now += 300
        val second = repo.load(loc, "open-meteo", force = false)
        assertTrue(second.fromCache)
        assertEquals(1, p1.callCount)

        // 3. 强刷但距上次成功不足 60 秒（假设 now 仍在节流内）-> 先测超过 60 秒后强刷会走网络
        p1.nextResult = { Result.success(sampleSnapshot("open-meteo", 22.0, now)) }
        val forced = repo.load(loc, "open-meteo", force = true)
        assertFalse(forced.fromCache)
        assertEquals(22.0, forced.snapshot!!.current.temperatureC, 1e-6)
        assertEquals(2, p1.callCount)

        // 4. 刚刷新完 10 秒内再次强刷，命中硬性节流
        now += 10
        val throttled = repo.load(loc, "open-meteo", force = true)
        assertTrue(throttled.fromCache)
        assertEquals(2, p1.callCount)

        // 5. 过期后遭遇 429，应回退旧缓存并带上 RateLimited 错误
        now += 3600
        p1.nextResult = { Result.failure(AppError.RateLimited(120)) }
        val fallback = repo.load(loc, "open-meteo", force = false)
        assertTrue(fallback.fromCache)
        assertNotNull(fallback.snapshot)
        assertEquals(22.0, fallback.snapshot!!.current.temperatureC, 1e-6)
        assertTrue(fallback.error is AppError.RateLimited)

        // 6. 联合主键 (locationId, sourceId)：切换数据源独立缓存
        val other = repo.load(loc, "met-no", force = false)
        assertFalse(other.fromCache)
        assertEquals(18.0, other.snapshot!!.current.temperatureC, 1e-6)
        assertEquals(1, p2.callCount)
    }
}
