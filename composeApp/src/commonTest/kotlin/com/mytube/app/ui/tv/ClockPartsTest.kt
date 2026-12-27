package com.mytube.app.ui.tv

import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The header clock, split into its three sizes.
 *
 * Pure, so the date and the twelve-hour conversion are tested
 * without a screen. The clock reads Vietnam time (UTC+7), the one convention
 * the app already keeps (`vietnamHour`), so a television whose own zone drifts
 * still shows the house's time. The weekday name and the SA/CH word come from
 * [com.mytube.app.ui.i18n.Strings], never a table in here, for the reason the
 * server charter records: the web app's formatters carried one language's
 * grammar into another and printed "3 ngàys trước".
 */
class ClockPartsTest {

    // UTC 2026-12-27 01:09:00 -> VN Sunday 08:09.
    private val sundayMorning = 1_798_333_740L

    @Test
    fun morningIsSaInVietnamese() {
        val c = clockParts(sundayMorning, VietnameseStrings)
        assertEquals("08:09", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Chủ nhật, 19/11", c.date)
    }

    @Test
    fun morningIsAmInEnglish() {
        val c = clockParts(sundayMorning, EnglishStrings)
        assertEquals("08:09", c.time)
        assertEquals("AM", c.meridiem)
        assertEquals("Sunday, 19/11", c.date)
    }

    @Test
    fun afternoonIsPm() {
        // UTC 2026-12-27 13:09:00 -> VN Sunday 20:09 -> 08:09 PM.
        val c = clockParts(1_798_376_940L, VietnameseStrings)
        assertEquals("08:09", c.time)
        assertEquals("CH", c.meridiem)
    }

    @Test
    fun midnightReadsTwelve() {
        // UTC 2026-12-26 17:30:00 -> VN Sunday 00:30 -> 12:30 SA.
        val c = clockParts(1_798_306_200L, VietnameseStrings)
        assertEquals("12:30", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Chủ nhật, 19/11", c.date)
    }

    @Test
    fun noonReadsTwelvePm() {
        // UTC 2026-12-27 05:00:00 -> VN Sunday 12:00 -> 12:00 CH.
        val c = clockParts(1_798_347_600L, VietnameseStrings)
        assertEquals("12:00", c.time)
        assertEquals("CH", c.meridiem)
    }

    @Test
    fun aMondayInJanuary() {
        // UTC 2026-01-05 02:07:00 -> VN Monday 09:07, 17/11 by the moon.
        val vi = clockParts(1_767_578_820L, VietnameseStrings)
        assertEquals("09:07", vi.time)
        assertEquals("SA", vi.meridiem)
        assertEquals("Thứ Hai, 17/11", vi.date)
        assertEquals("Monday, 17/11", clockParts(1_767_578_820L, EnglishStrings).date)
    }

    @Test
    fun theSevenHourOffsetCanRollIntoTheNextDay() {
        // UTC 2026-12-31 18:00:00 -> VN Friday 2027-01-01 01:00.
        val c = clockParts(1_798_740_000L, VietnameseStrings)
        assertEquals("01:00", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Thứ Sáu, 24/11", c.date)
    }

    @Test
    fun theLunarDateIsNotPadded() {
        // UTC 2028-02-29 03:00:00 -> VN Tuesday 2028-02-29 10:00.
        val c = clockParts(1_835_406_000L, VietnameseStrings)
        assertEquals("10:00", c.time)
        assertEquals("Thứ Ba, 5/2", c.date)
    }

    @Test
    fun theDateChangesAtMidnightInVietnam() {
        // UTC 2027-02-28 17:30:00 -> VN Monday 2027-03-01 00:30 -> 12:30 SA.
        val c = clockParts(1_803_835_800L, VietnameseStrings)
        assertEquals("12:30", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Thứ Hai, 24/1", c.date)
    }

    private fun noonOf(day: Long) = clockParts(day * 86_400L + 5 * 3_600L, VietnameseStrings)

    @Test
    fun tetIsItsFirstThreeDays() {
        assertEquals(Feast.None, noonOf(20_854).feast, "the last day of the old year")
        assertEquals("Thứ Bảy, 1/1", noonOf(20_855).date)
        assertEquals(Feast.Tet, noonOf(20_855).feast)
        assertEquals(Feast.Tet, noonOf(20_857).feast, "the third")
        assertEquals(Feast.None, noonOf(20_858).feast, "the fourth")
    }

    @Test
    fun theFlowersComeWithTheKitchenGodsAndGoAfterTheSeventh() {
        assertEquals("Thứ Sáu, 22/12", noonOf(20_847).date)
        assertEquals(false, noonOf(20_847).isFlowerSeason)
        assertEquals("Thứ Bảy, 23/12", noonOf(20_848).date)
        assertEquals("Thứ Sáu, 7/1", noonOf(20_861).date)
        (20_848L..20_861L).forEach { assertEquals(true, noonOf(it).isFlowerSeason, noonOf(it).date) }
        assertEquals(false, noonOf(20_862).isFlowerSeason, "the eighth")
    }

    @Test
    fun newYearsDayByTheSunHasFlowersFromItsEve() {
        assertEquals(false, noonOf(20_817).isFlowerSeason, "2026-12-30")
        assertEquals(Feast.None, noonOf(20_818).feast, "the eve")
        assertEquals(Feast.NewYear, noonOf(20_819).feast, "2027-01-01")
        assertEquals(Feast.None, noonOf(20_820).feast, "the second")
        (20_818L..20_821L).forEach { assertEquals(true, noonOf(it).isFlowerSeason, "day $it") }
        assertEquals(false, noonOf(20_822).isFlowerSeason, "2027-01-04")
        assertEquals(Feast.NewYear, noonOf(21_184).feast, "2028-01-01")
        assertEquals(Feast.NewYear, noonOf(21_550).feast, "2029-01-01, after a leap year")
    }

    @Test
    fun theFifteenthIsTheFullMoonOfEveryMonth() {
        assertEquals("Thứ Tư, 15/11", noonOf(20_810).date)
        assertEquals(Feast.FullMoon, noonOf(20_810).feast)
        assertEquals(Feast.FullMoon, noonOf(20_869).feast, "of the first month too")
        assertEquals(Feast.None, noonOf(20_814).feast)
    }

    @Test
    fun aLeapMonthSaysSoAndKeepsItsFullMoon() {
        assertEquals(false, noonOf(21_357).isLeapMonth)
        assertEquals("Thứ Sáu, 1/5", noonOf(21_358).date)
        assertEquals(true, noonOf(21_358).isLeapMonth)
        assertEquals(true, noonOf(21_372).isLeapMonth)
        assertEquals(Feast.FullMoon, noonOf(21_372).feast)
    }
}
