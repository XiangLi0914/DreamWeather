package io.github.xiangli0914.dreamweather.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.xiangli0914.dreamweather.domain.model.SavedLocation
import io.github.xiangli0914.dreamweather.domain.model.WeatherSnapshot
import io.github.xiangli0914.dreamweather.domain.repository.CachedWeather
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** 缓存存取抽象，便于单元测试用内存实现替代 SQLite。 */
interface WeatherCacheStore {
    suspend fun get(locationId: String, sourceId: String): CachedWeather?
    suspend fun put(locationId: String, sourceId: String, snapshot: WeatherSnapshot, expiresAtEpochSec: Long)
    suspend fun deleteForLocation(locationId: String)
    suspend fun clearAll()
    suspend fun sizeBytes(): Long
}

class DwDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE locations (
                id TEXT PRIMARY KEY,
                name TEXT NOT NULL,
                admin_area TEXT,
                country TEXT,
                lat REAL NOT NULL,
                lon REAL NOT NULL,
                is_current_gps INTEGER NOT NULL DEFAULT 0,
                sort_order INTEGER NOT NULL,
                pinned_on_dock INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE weather_cache (
                location_id TEXT NOT NULL,
                source_id TEXT NOT NULL,
                fetched_at INTEGER NOT NULL,
                expires_at INTEGER NOT NULL,
                payload TEXT NOT NULL,
                PRIMARY KEY (location_id, source_id)
            )
            """.trimIndent(),
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE locations ADD COLUMN pinned_on_dock INTEGER NOT NULL DEFAULT 0")
        }
    }

    companion object {
        private const val DB_NAME = "dream_weather.db"
        private const val DB_VERSION = 2
    }
}

class SqliteWeatherCacheStore(
    private val dbHelper: DwDatabaseHelper,
    private val json: Json,
) : WeatherCacheStore {

    override suspend fun get(locationId: String, sourceId: String): CachedWeather? = withContext(Dispatchers.IO) {
        val db = dbHelper.readableDatabase
        db.query(
            "weather_cache",
            arrayOf("fetched_at", "expires_at", "payload"),
            "location_id = ? AND source_id = ?",
            arrayOf(locationId, sourceId),
            null,
            null,
            null,
        ).use { c ->
            if (!c.moveToFirst()) return@withContext null
            val fetchedAt = c.getLong(0)
            val expiresAt = c.getLong(1)
            val payload = c.getString(2)
            val snapshot = runCatching {
                json.decodeFromString(WeatherSnapshot.serializer(), payload)
            }.getOrNull() ?: return@withContext null
            if (snapshot.schemaVersion != WeatherSnapshot.SCHEMA_VERSION) return@withContext null
            CachedWeather(snapshot = snapshot, fetchedAtEpochSec = fetchedAt, expiresAtEpochSec = expiresAt)
        }
    }

    override suspend fun put(
        locationId: String,
        sourceId: String,
        snapshot: WeatherSnapshot,
        expiresAtEpochSec: Long,
    ) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("location_id", locationId)
            put("source_id", sourceId)
            put("fetched_at", snapshot.fetchedAtEpochSec)
            put("expires_at", expiresAtEpochSec)
            put("payload", json.encodeToString(WeatherSnapshot.serializer(), snapshot))
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "weather_cache",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        // 自动淘汰：清理超过 7 天的旧缓存，且最多保留最近 80 条（总占用严格控制在几百 KB 内）
        val cutoff = snapshot.fetchedAtEpochSec - MAX_CACHE_AGE_SEC
        dbHelper.writableDatabase.delete("weather_cache", "fetched_at < ?", arrayOf(cutoff.toString()))
        dbHelper.writableDatabase.execSQL(
            """
            DELETE FROM weather_cache
            WHERE rowid NOT IN (
                SELECT rowid FROM weather_cache ORDER BY fetched_at DESC LIMIT $MAX_CACHE_ENTRIES
            )
            """.trimIndent(),
        )
        Unit
    }

    override suspend fun deleteForLocation(locationId: String) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("weather_cache", "location_id = ?", arrayOf(locationId))
        Unit
    }

    override suspend fun clearAll() = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("weather_cache", null, null)
        dbHelper.writableDatabase.execSQL("VACUUM")
    }

    override suspend fun sizeBytes(): Long = withContext(Dispatchers.IO) {
        dbHelper.readableDatabase.rawQuery(
            "SELECT COALESCE(SUM(LENGTH(payload)), 0) FROM weather_cache",
            null,
        ).use { c ->
            if (c.moveToFirst()) c.getLong(0) else 0L
        }
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 80
        private const val MAX_CACHE_AGE_SEC = 7L * 24 * 3600
    }
}

class SqliteLocationDao(private val dbHelper: DwDatabaseHelper) {
    private val _locations = MutableStateFlow(queryAllSync())
    val locations: Flow<List<SavedLocation>> = _locations.asStateFlow()

    fun currentList(): List<SavedLocation> = _locations.value

    suspend fun upsert(location: SavedLocation) = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put("id", location.id)
            put("name", location.name)
            put("admin_area", location.adminArea)
            put("country", location.country)
            put("lat", location.lat)
            put("lon", location.lon)
            put("is_current_gps", if (location.isCurrentGps) 1 else 0)
            put("sort_order", location.sortOrder)
            put("pinned_on_dock", if (location.pinnedOnDock) 1 else 0)
        }
        dbHelper.writableDatabase.insertWithOnConflict(
            "locations",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        _locations.value = queryAllSync()
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        dbHelper.writableDatabase.delete("locations", "id = ?", arrayOf(id))
        _locations.value = queryAllSync()
    }

    suspend fun updateOrders(ordered: List<SavedLocation>) = withContext(Dispatchers.IO) {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        try {
            ordered.forEachIndexed { idx, loc ->
                val cv = ContentValues().apply { put("sort_order", idx) }
                db.update("locations", cv, "id = ?", arrayOf(loc.id))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        _locations.value = queryAllSync()
    }

    suspend fun setPinned(id: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        val cv = ContentValues().apply { put("pinned_on_dock", if (pinned) 1 else 0) }
        dbHelper.writableDatabase.update("locations", cv, "id = ?", arrayOf(id))
        _locations.value = queryAllSync()
    }

    private fun queryAllSync(): List<SavedLocation> {
        val list = mutableListOf<SavedLocation>()
        dbHelper.readableDatabase.query(
            "locations",
            arrayOf("id", "name", "admin_area", "country", "lat", "lon", "is_current_gps", "sort_order", "pinned_on_dock"),
            null,
            null,
            null,
            null,
            "is_current_gps DESC, sort_order ASC",
        ).use { c ->
            while (c.moveToNext()) {
                list += SavedLocation(
                    id = c.getString(0),
                    name = c.getString(1),
                    adminArea = c.getString(2),
                    country = c.getString(3),
                    lat = c.getDouble(4),
                    lon = c.getDouble(5),
                    isCurrentGps = c.getInt(6) == 1,
                    sortOrder = c.getInt(7),
                    pinnedOnDock = c.getInt(8) == 1,
                )
            }
        }
        return list
    }
}
