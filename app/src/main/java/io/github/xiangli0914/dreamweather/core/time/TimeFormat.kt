package io.github.xiangli0914.dreamweather.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** 时间工具：统一以 epoch 秒 + 目标地点 UTC 偏移处理（minSdk 29 可直接使用 java.time）。 */
object TimeFormat {
    private val HOUR_MINUTE: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun nowEpochSec(): Long = System.currentTimeMillis() / 1000

    fun hourMinute(epochSec: Long, utcOffsetSec: Int): String =
        Instant.ofEpochSecond(epochSec).atOffset(ZoneOffset.ofTotalSeconds(utcOffsetSec)).format(HOUR_MINUTE)

    fun localDate(epochSec: Long, utcOffsetSec: Int): LocalDate =
        Instant.ofEpochSecond(epochSec).atOffset(ZoneOffset.ofTotalSeconds(utcOffsetSec)).toLocalDate()

    fun weekdayShort(date: LocalDate, locale: Locale): String =
        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

    fun monthDay(date: LocalDate): String = "${date.monthValue}/${date.dayOfMonth}"

    /** 解析 ISO-8601（如 MET Norway 的 `2026-12-21T14:00:00Z`）。 */
    fun parseIso(text: String): Long = OffsetDateTime.parse(text).toEpochSecond()
}
