package com.selios.reend.foundation.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class ReEndFormatTest {

    private val en = ReEndFormat.English
    private val id = ReEndFormat.Indonesian
    private val date = LocalDate.of(2026, 2, 15)
    private val timestamp = Instant.parse("2026-02-15T14:32:07Z")

    @Test
    fun `factory picks the locale of each language`() {
        assertSame(ReEndLanguage.English, en.language)
        assertSame(ReEndLanguage.Indonesian, id.language)
        assertEquals("en_GB", en.dateLocale.toString())
        assertEquals("en_US", en.numberLocale.toString())
        assertEquals("id_ID", id.dateLocale.toString())
        assertEquals(ReEndLanguage.Indonesian, ReEndFormat.of("id-ID").language)
    }

    @Test
    fun `full date is day month year with abbreviated month`() {
        assertEquals("15 Feb 2026", en.dateFull(date))
        assertEquals("15 Mei 2026", id.dateFull(LocalDate.of(2026, 5, 15)))
        assertEquals("15 Feb 2026", en.dateFull(LocalDateTime.of(2026, 2, 15, 23, 59)))
    }

    @Test
    fun `compact date is zero-padded and dot separated`() {
        assertEquals("2026.02.15", en.dateCompact(date))
        assertEquals("2026.02.15", id.dateCompact(date))
        assertEquals("2026.01.05", en.dateCompact(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun `timestamp is compact plus UTC time`() {
        assertEquals("2026.02.15 / 14:32:07 UTC", en.dateTimestamp(timestamp))
        assertEquals("2026.02.15 / 14:32:07 UTC", id.dateTimestamp(timestamp))
        assertEquals(
            "2026.02.15 / 14:32:07 UTC",
            en.dateTimestamp(LocalDateTime.of(2026, 2, 15, 14, 32, 7)),
        )
        assertEquals(
            "2026.02.15 / 14:32:07 UTC",
            en.dateTimestamp(timestamp.toEpochMilli()),
        )
    }

    @Test
    fun `relative dates round down and localize the unit`() {
        assertEquals(
            "3 hours ago",
            en.dateRelative(Instant.parse("2026-02-15T11:32:07Z"), timestamp),
        )
        assertEquals(
            "3 jam yang lalu",
            id.dateRelative(Instant.parse("2026-02-15T11:32:07Z"), timestamp),
        )
        assertEquals("just now", en.dateRelative(timestamp.minusSeconds(30), timestamp))
        assertEquals("baru saja", id.dateRelative(timestamp.minusSeconds(30), timestamp))
        assertEquals("1 minute ago", en.dateRelative(timestamp.minusSeconds(90), timestamp))
        assertEquals("2 minutes ago", en.dateRelative(timestamp.minusSeconds(120), timestamp))
        assertEquals("1 day ago", en.dateRelative(timestamp.minusSeconds(86_400), timestamp))
        assertEquals("1 week ago", en.dateRelative(timestamp.minusSeconds(604_800), timestamp))
        assertEquals("1 month ago", en.dateRelative(timestamp.minusSeconds(2_592_000), timestamp))
        assertEquals("1 year ago", en.dateRelative(timestamp.minusSeconds(31_536_000), timestamp))
    }

    @Test
    fun `blog meta uses day dot month dot year`() {
        assertEquals("15.02.2026", en.dateBlogMeta(date))
        assertEquals("05.01.2026", id.dateBlogMeta(LocalDate.of(2026, 1, 5)))
    }

    @Test
    fun `count uses the grouping separator of the locale`() {
        assertEquals("1,247", en.numberCount(1_247))
        assertEquals("1.247", id.numberCount(1_247))
        assertEquals("1,234,567", en.numberCount(1_234_567))
    }

    @Test
    fun `percentage is rounded without a space`() {
        assertEquals("67%", en.numberPercentage(0.67))
        assertEquals("67%", en.numberPercentage(0.666))
        assertEquals("100%", en.numberPercentage(1.0))
        assertEquals("0%", en.numberPercentage(0.0))
    }

    @Test
    fun `version is semver without a v prefix`() {
        assertEquals("2.4.1", en.numberVersion(2, 4, 1))
        assertEquals("1.2.2", en.numberVersion("v1.2.2"))
        assertEquals("1.2.2", en.numberVersion(" 1.2.2 "))
    }

    @Test
    fun `file size uses one decimal and the locale separator`() {
        assertEquals("12.4 MB", en.numberFileSize(13_002_342))
        assertEquals("12,4 MB", id.numberFileSize(13_002_342))
        assertEquals("1.5 KB", en.numberFileSize(1_536))
        assertEquals("512 B", en.numberFileSize(512))
        assertEquals("1.0 GB", en.numberFileSize(1_073_741_824))
    }

    @Test
    fun `error code normalizes the hex suffix and never localizes`() {
        assertEquals("EF-404-3B2C", en.numberErrorCode(404, "3b2c"))
        assertEquals("EF-404-3B2C", id.numberErrorCode(404, "#3B2C"))
        assertEquals("EF-500-A01F", en.numberErrorCode("500", "a01f"))
    }

    @Test
    fun `decimal helper respects the locale`() {
        assertEquals("12.4", en.numberDecimal(12.4))
        assertEquals("12,4", id.numberDecimal(12.4))
        assertEquals("12", en.numberDecimal(12.4, fractionDigits = 0))
    }
}
