package com.mytube.app.ui.tv

import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The header clock, split into its three sizes.
 *
 * Pure, so the civil-date maths and the twelve-hour conversion are tested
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
        assertEquals("Chủ nhật, 27/12", c.date)
    }

    @Test
    fun morningIsAmInEnglish() {
        val c = clockParts(sundayMorning, EnglishStrings)
        assertEquals("08:09", c.time)
        assertEquals("AM", c.meridiem)
        assertEquals("Sunday, 27/12", c.date)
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
        assertEquals("Chủ nhật, 27/12", c.date)
    }

    @Test
    fun noonReadsTwelvePm() {
        // UTC 2026-12-27 05:00:00 -> VN Sunday 12:00 -> 12:00 CH.
        val c = clockParts(1_798_347_600L, VietnameseStrings)
        assertEquals("12:00", c.time)
        assertEquals("CH", c.meridiem)
    }

    @Test
    fun singleDigitDayAndMonthArePadded() {
        // UTC 2026-01-05 02:07:00 -> VN Monday 09:07, 05/01.
        val vi = clockParts(1_767_578_820L, VietnameseStrings)
        assertEquals("09:07", vi.time)
        assertEquals("SA", vi.meridiem)
        assertEquals("Thứ Hai, 05/01", vi.date)
        assertEquals("Monday, 05/01", clockParts(1_767_578_820L, EnglishStrings).date)
    }

    @Test
    fun theSevenHourOffsetCanRollIntoTheNewYear() {
        // UTC 2026-12-31 18:00:00 -> VN Friday 2027-01-01 01:00.
        val c = clockParts(1_798_740_000L, VietnameseStrings)
        assertEquals("01:00", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Thứ Sáu, 01/01", c.date)
    }

    @Test
    fun leapDayIsTheTwentyNinth() {
        // UTC 2028-02-29 03:00:00 -> VN Tuesday 2028-02-29 10:00.
        val c = clockParts(1_835_406_000L, VietnameseStrings)
        assertEquals("10:00", c.time)
        assertEquals("Thứ Ba, 29/02", c.date)
    }

    @Test
    fun aNonLeapFebruaryRollsToMarchFirst() {
        // UTC 2027-02-28 17:30:00 -> VN Monday 2027-03-01 00:30 -> 12:30 SA.
        val c = clockParts(1_803_835_800L, VietnameseStrings)
        assertEquals("12:30", c.time)
        assertEquals("SA", c.meridiem)
        assertEquals("Thứ Hai, 01/03", c.date)
    }
}
