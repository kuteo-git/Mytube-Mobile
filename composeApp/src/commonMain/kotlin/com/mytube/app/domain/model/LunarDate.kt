package com.mytube.app.domain.model

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/** A day of the Vietnamese lunar calendar. A leap month carries the number of the month before it. */
data class LunarDate(val day: Int, val month: Int, val isLeapMonth: Boolean)

/**
 * The lunar date of a day in Vietnam, counted from 1970-01-01.
 *
 * Ho Ngoc Duc's method, with Meeus' series for the moon and the sun. A month
 * begins on the day of its new moon, the eleventh is the one holding the
 * winter solstice, and where thirteen months separate two solstices the first
 * without a solar term is the leap one. Days are Hanoi's, so Tết differs from
 * China's in some years.
 */
fun lunarDateOf(epochDay: Long): LunarDate {
    val today = epochDay + EPOCH_JULIAN_DAY
    // From the mean moon, which the true one can be half a day either side of.
    var moon = floor((today - FIRST_NEW_MOON) / LUNAR_MONTH_DAYS).toInt() + 1
    while (newMoonDay(moon) > today) moon--

    var eleventh = moon
    while (!holdsSolstice(eleventh)) eleventh--
    val isLeapYear = !holdsSolstice(eleventh + 12)
    val leap = if (isLeapYear) (eleventh + 1..eleventh + 12).first { solarTerm(it) == solarTerm(it + 1) } else Int.MAX_VALUE

    val sinceEleventh = moon - eleventh - if (moon >= leap) 1 else 0
    return LunarDate(
        day = (today - newMoonDay(moon)).toInt() + 1,
        month = (10 + sinceEleventh) % 12 + 1,
        isLeapMonth = moon == leap,
    )
}

private const val EPOCH_JULIAN_DAY = 2_440_588L
private const val FIRST_NEW_MOON = 2_415_021.077
private const val LUNAR_MONTH_DAYS = 29.530588853
private const val HANOI_DAYS = 7.0 / 24.0

/** The solar term, of twelve, that the sun reaches at the winter solstice. */
private const val SOLSTICE_TERM = 9

private fun holdsSolstice(moon: Int): Boolean =
    solarTerm(moon) in 4 until SOLSTICE_TERM && solarTerm(moon + 1) >= SOLSTICE_TERM

/** The twelfth of its year the sun is in as the month of new moon [moon] begins. */
private fun solarTerm(moon: Int): Int = floor(sunLongitude(newMoonDay(moon)) / 30.0).toInt()

/** The Julian day, in Hanoi, of the new moon [k] months after that of 1900-01-01. */
private fun newMoonDay(k: Int): Long {
    val t = k / 1236.85
    val t2 = t * t
    val t3 = t2 * t
    val mean = 2415020.75933 + 29.53058868 * k + 0.0001178 * t2 - 0.000000155 * t3 +
        0.00033 * sinDegrees(166.56 + 132.87 * t - 0.009173 * t2)
    val sun = 359.2242 + 29.10535608 * k - 0.0000333 * t2 - 0.00000347 * t3
    val moon = 306.0253 + 385.81691806 * k + 0.0107306 * t2 + 0.00001236 * t3
    val node = 21.2964 + 390.67050646 * k - 0.0016528 * t2 - 0.00000239 * t3
    val correction = (0.1734 - 0.000393 * t) * sinDegrees(sun) + 0.0021 * sinDegrees(2 * sun) -
        0.4068 * sinDegrees(moon) + 0.0161 * sinDegrees(2 * moon) - 0.0004 * sinDegrees(3 * moon) +
        0.0104 * sinDegrees(2 * node) - 0.0051 * sinDegrees(sun + moon) - 0.0074 * sinDegrees(sun - moon) +
        0.0004 * sinDegrees(2 * node + sun) - 0.0004 * sinDegrees(2 * node - sun) -
        0.0006 * sinDegrees(2 * node + moon) + 0.0010 * sinDegrees(2 * node - moon) +
        0.0005 * sinDegrees(2 * moon + sun)
    val clockDrift = -0.000278 + 0.000265 * t + 0.000262 * t2
    return floor(mean + correction - clockDrift + 0.5 + HANOI_DAYS).toLong()
}

/** The sun's longitude in degrees, 0 until 360, as [julianDay] begins in Hanoi. */
private fun sunLongitude(julianDay: Long): Double {
    val t = (julianDay - 2451545.5 - HANOI_DAYS) / 36525.0
    val t2 = t * t
    val anomaly = 357.52910 + 35999.05030 * t - 0.0001559 * t2 - 0.00000048 * t * t2
    val mean = 280.46645 + 36000.76983 * t + 0.0003032 * t2
    val centre = (1.914600 - 0.004817 * t - 0.000014 * t2) * sinDegrees(anomaly) +
        (0.019993 - 0.000101 * t) * sinDegrees(2 * anomaly) + 0.000290 * sinDegrees(3 * anomaly)
    return (mean + centre).mod(360.0)
}

private fun sinDegrees(degrees: Double): Double = sin(degrees * PI / 180.0)
