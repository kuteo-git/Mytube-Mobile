package com.mytube.app.domain

import com.mytube.app.domain.model.LunarDate
import com.mytube.app.domain.model.lunarDateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Days are counted from 1970-01-01, as [lunarDateOf] takes them. */
class LunarDateTest {

    @Test
    fun todayAndTheKnownNewYears() {
        assertEquals(LunarDate(19, 11, isLeapMonth = false), lunarDateOf(20_814), "2026-12-27")
        assertEquals(LunarDate(1, 1, isLeapMonth = false), lunarDateOf(20_855), "Tết 2027")
        assertEquals(LunarDate(29, 12, isLeapMonth = false), lunarDateOf(20_854), "the day before it")
    }

    /** Hanoi's midnight, not Beijing's: these two Tết fell a day before China's. */
    @Test
    fun vietnamsTetNotChinas() {
        assertEquals(LunarDate(1, 1, isLeapMonth = false), lunarDateOf(13_561), "2007-02-17")
        assertEquals(LunarDate(1, 1, isLeapMonth = false), lunarDateOf(21_947), "2030-02-02")
    }

    @Test
    fun aLeapMonthRepeatsTheMonthBeforeIt() {
        assertEquals(LunarDate(30, 5, isLeapMonth = false), lunarDateOf(21_357), "2028-06-22")
        assertEquals(LunarDate(1, 5, isLeapMonth = true), lunarDateOf(21_358), "2028-06-23")
        assertEquals(LunarDate(29, 5, isLeapMonth = true), lunarDateOf(21_386), "2028-07-21")
        assertEquals(LunarDate(1, 6, isLeapMonth = false), lunarDateOf(21_387), "2028-07-22")
    }

    /** Every day from Tết 2020 for thirty years, against the Vietnamese calendar macOS 27 ships. */
    @Test
    fun everyDayAgreesWithApplesVietnameseCalendar() {
        for ((tet, months) in years) {
            var day = tet
            var month = 0
            for (m in months) {
                val leap = m.isUpperCase()
                if (!leap) month++
                repeat(if (m.lowercaseChar() == 'l') 30 else 29) {
                    assertEquals(LunarDate(it + 1, month, leap), lunarDateOf(day), "day $day")
                    day++
                }
            }
        }
    }

    /**
     * With nobody else's calendar: Apple's says "0/4" for 2054-05-07, where the
     * moon is new minutes after midnight, and so did this one.
     */
    @Test
    fun everyDayFollowsTheOneBefore() {
        assertEquals(LunarDate(30, 3, isLeapMonth = false), lunarDateOf(30_807), "2054-05-07")
        var before = lunarDateOf(0)
        for (day in 1L..84_000L) {
            val date = lunarDateOf(day)
            if (date.day == 1) {
                assertTrue(before.day in 29..30, "day $day begins a month after $before")
                val next = if (date.isLeapMonth) before.month else before.month % 12 + 1
                assertEquals(next, date.month, "day $day after $before")
            } else {
                assertEquals(before.copy(day = before.day + 1), date, "day $day")
            }
            before = date
        }
    }

    private companion object {
        /** Tết of each year, and its months in turn: s is 29 days, l is 30, a capital is a leap month. */
        val years = listOf(
            18286L to "slllSlsslssll",
            18670L to "sllslslslsls",
            19024L to "lslsllslslsl",
            19379L to "slSsllsllslsl",
            19763L to "slsslsllslls",
            20117L to "lslsslSlsllls",
            20501L to "lslsslssllls",
            20855L to "llslsslsslls",
            21209L to "lllslSslsslls",
            21593L to "llslslslssls",
            21947L to "llsllslslsls",
            22302L to "slsLlsllslsls",
            22686L to "slslsllsllsl",
            23041L to "slsslslslllSl",
            23425L to "slsslsslllsl",
            23779L to "lslsslssllsl",
            24133L to "llslssLsslsll",
            24517L to "lsllsslsslsl",
            24871L to "lsllslslssls",
            25225L to "llsllSlslssls",
            25609L to "lsllslsllsls",
            25964L to "slslslslllsl",
            26319L to "slSslslsllsll",
            26703L to "slsslssllsll",
            27057L to "lslsslsSlslll",
            27441L to "lslsslsslsll",
            27795L to "lslslslsslsl",
            28149L to "lsllsLslsslsl",
            28533L to "sllsllslssls",
            28887L to "lslsllslslls",
        )
    }
}
