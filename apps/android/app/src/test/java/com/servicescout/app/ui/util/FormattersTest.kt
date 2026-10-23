package com.servicescout.app.ui.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Date

class FormattersTest {
    private fun ago(minutes: Long) = Formatters.toIsoUtc(Date(System.currentTimeMillis() - minutes * 60_000))

    @Test
    fun rupiah_usesIndonesianGroupingWithoutDecimals() {
        assertEquals("Rp 157.500", Formatters.rupiah(157_500.0))
        assertEquals("Rp 52.500", Formatters.rupiah(52_499.6))
        assertEquals("Rp 0", Formatters.rupiah(0.0))
    }

    @Test
    fun compactNumber_shortensThousandsAndMillions() {
        assertEquals("150k", Formatters.compactNumber(150_000.0))
        assertEquals("1.2M", Formatters.compactNumber(1_240_000.0))
        assertEquals("1.3M", Formatters.compactNumber(1_250_000.0))
        assertEquals("2M", Formatters.compactNumber(2_000_000.0))
        assertEquals("900", Formatters.compactNumber(900.0))
    }

    @Test
    fun percent_showsTheSignOfPricingRules() {
        assertEquals("+15%", Formatters.percent(15.0))
        assertEquals("−10%", Formatters.percent(-10.0))
        assertEquals("+7.5%", Formatters.percent(7.5))
        assertEquals("0%", Formatters.percent(0.0))
        assertEquals("5%", Formatters.percentPlain(5.0))
        assertEquals("7.5%", Formatters.percentPlain(7.5))
    }

    @Test
    fun ratingAndDistance_haveOneDecimal() {
        assertEquals("4.8", Formatters.rating(4.75))
        assertEquals("2.1 km", Formatters.distance(2.14))
    }

    @Test
    fun parseIso_readsTheApiFormatsAndRejectsGarbage() {
        val utc = Formatters.parseIso("2026-10-03T03:00:00.000Z")
        assertEquals(Formatters.parseIso("2026-10-03T10:00:00+07:00"), utc)
        assertEquals(utc, Formatters.parseIso("2026-10-03T03:00:00Z"))
        assertNull(Formatters.parseIso("yesterday"))
        assertNull(Formatters.parseIso(null))
        assertEquals("2026-10-03T03:00:00.000Z", Formatters.toIsoUtc(utc!!))
    }

    @Test
    fun ago_countsHoursAndDaysThenShowsTheDate() {
        assertEquals(Formatters.Ago.JustNow, Formatters.ago(ago(5)))
        assertEquals(Formatters.Ago.Hours(1), Formatters.ago(ago(61)))
        assertEquals(Formatters.Ago.Hours(5), Formatters.ago(ago(5 * 60 + 10)))
        assertEquals(Formatters.Ago.Days(1), Formatters.ago(ago(25 * 60)))
        assertEquals(Formatters.Ago.Days(3), Formatters.ago(ago(3 * 24 * 60 + 5)))
        assertEquals(Formatters.Ago.OnDate("29 Sep 2026"), Formatters.ago("2026-09-29T05:00:00.000Z"))
        assertNull(Formatters.ago(null))
    }

    @Test
    fun initials_takeTheFirstTwoNames() {
        assertEquals("BS", Formatters.initials("Budi Santoso"))
        assertEquals("R", Formatters.initials("  rina  "))
        assertEquals("AW", Formatters.initials("Andi Wijaya Kusuma"))
        assertEquals("?", Formatters.initials(" "))
    }

    @Test
    fun isToday_isTrueOnlyForToday() {
        assertNotNull(Formatters.parseIso(ago(0)))
        assertEquals(true, Formatters.isToday(Formatters.toIsoUtc(Date())))
        assertEquals(false, Formatters.isToday(ago(3 * 24 * 60)))
    }
}
