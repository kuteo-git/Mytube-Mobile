package com.mytube.app.domain.model

import kotlin.math.roundToInt

/** Days from the nearest first of January to [epochDay], counted from 1970-01-01: 0 on it, -1 on its eve. */
fun daysFromNewYear(epochDay: Long): Int {
    val nearest = 1970 + (epochDay / DAYS_IN_YEAR).roundToInt()
    return (epochDay - newYearsDay(nearest)).toInt()
}

private fun newYearsDay(year: Int): Long {
    val before = year - 1
    return 365L * (year - 1970) + before / 4 - before / 100 + before / 400 - LEAP_DAYS_BEFORE_1970
}

private const val DAYS_IN_YEAR = 365.2425
private const val LEAP_DAYS_BEFORE_1970 = 477
