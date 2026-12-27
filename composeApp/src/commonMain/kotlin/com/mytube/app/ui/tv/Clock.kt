package com.mytube.app.ui.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.domain.model.LunarDate
import com.mytube.app.domain.model.daysFromNewYear
import com.mytube.app.domain.model.lunarDateOf
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.i18n.VietnameseStrings
import com.mytube.app.ui.theme.MytubeTheme
import com.mytube.app.ui.theme.Tokens
import kotlin.time.Clock
import kotlinx.coroutines.delay
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Vietnam keeps UTC+7 the year round, and the app has no timezone database. */
private const val VN_OFFSET_SECONDS = 7 * 3_600L

/**
 * The clock in pieces, so the header can draw the time large, the date small
 * and the words about it on a colour. The weekday name and the SA/CH word
 * belong to the language and come from [Strings].
 */
data class ClockParts(
    val time: String,
    val meridiem: String,
    /** By the lunar calendar. */
    val date: String,
    val isLeapMonth: Boolean,
    val feast: Feast,
    /** Around Tết, from the day the Kitchen Gods leave to the seventh, and around New Year's Day. */
    val isFlowerSeason: Boolean,
)

/** The days the household keeps: New Year's by the sun, the others by the moon. */
enum class Feast { None, NewYear, Tet, FullMoon }

/**
 * `08:09` · `SA` · `Chủ nhật, 19/11` from a Unix second, in Vietnam time.
 *
 * The weekday by counting from the Thursday that was 1970-01-01. Twelve-hour,
 * so midnight and noon both read twelve. No year: the header has no room for
 * one and the day and month answer "what is today".
 */
fun clockParts(epochSeconds: Long, strings: Strings): ClockParts {
    val local = epochSeconds + VN_OFFSET_SECONDS
    val days = local / 86_400L
    val secondOfDay = local - days * 86_400L

    val weekday = ((days % 7L) + 4L).toInt() % 7 // 0 = Sunday
    val lunar = lunarDateOf(days)

    val hour24 = (secondOfDay / 3_600L).toInt()
    val minute = ((secondOfDay % 3_600L) / 60L).toInt()
    val hour12 = (hour24 % 12).let { if (it == 0) 12 else it }

    return ClockParts(
        time = "${two(hour12)}:${two(minute)}",
        meridiem = if (hour24 < 12) strings.clockAm else strings.clockPm,
        date = "${strings.weekdays[weekday]}, ${lunar.day}/${lunar.month}",
        isLeapMonth = lunar.isLeapMonth,
        feast = feastOf(days, lunar),
        isFlowerSeason = isFlowerSeason(days, lunar),
    )
}

private fun feastOf(day: Long, date: LunarDate): Feast = when {
    daysFromNewYear(day) == 0 -> Feast.NewYear
    date.month == 1 && !date.isLeapMonth && date.day <= 3 -> Feast.Tet
    date.day == 15 -> Feast.FullMoon
    else -> Feast.None
}

private fun isFlowerSeason(day: Long, date: LunarDate): Boolean = daysFromNewYear(day) in -1..2 ||
    (!date.isLeapMonth && ((date.month == 12 && date.day >= 23) || (date.month == 1 && date.day <= 7)))

private fun two(n: Int): String = if (n < 10) "0$n" else n.toString()

/**
 * The television header's clock, where the Mytube mark used to be: the time
 * large for a reader across the room, the date under it. It ticks on the
 * minute, lining each update up with the wall clock rather than drifting a
 * second a loop. It takes no press, as the mark did not.
 */
@Composable
internal fun HeaderClock(
    /** Grey on a page; over a picture, white: grey was lost on a bright one. */
    dateColor: Color,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    var epoch by remember { mutableStateOf(Clock.System.now().epochSeconds) }
    LaunchedEffect(Unit) {
        while (true) {
            val millis = Clock.System.now().toEpochMilliseconds()
            delay(60_000L - millis % 60_000L)
            epoch = Clock.System.now().epochSeconds
        }
    }
    val parts = clockParts(epoch, strings)
    HeaderClockContent(parts, dateColor, if (parts.isFlowerSeason) rememberTetFlowers() else null, modifier)
}

@Composable
internal fun HeaderClockContent(
    parts: ClockParts,
    dateColor: Color,
    flowers: TetFlowers?,
    modifier: Modifier = Modifier,
) {
    val strings = LocalStrings.current
    val dressed = if (flowers == null) modifier else modifier.padding(start = PEACH_ROOM).tetFlowers(flowers)
    Column(dressed, horizontalAlignment = Alignment.End) {
        Row {
            Text(
                parts.time,
                color = Tokens.text,
                fontSize = 32.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.alignByBaseline(),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                parts.meridiem,
                color = Tokens.text,
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.alignByBaseline(),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            DateText(parts.date, dateColor)
            if (parts.isLeapMonth) DateMark(strings.lunarLeapMonth, LEAP_MONTH, Color.White)
            DateText(strings.lunarSuffix, dateColor)
            when (parts.feast) {
                Feast.None -> Unit
                Feast.NewYear -> DateMark(strings.newYear, TET, Color.White)
                Feast.Tet -> DateMark(strings.lunarTet, TET, Color.White)
                Feast.FullMoon -> DateMark(strings.lunarFullMoon, FULL_MOON, Tokens.invertText)
            }
        }
    }
}

@Composable
private fun DateText(text: String, color: Color) =
    Text(text, color = color, fontSize = 15.sp, lineHeight = DATE_LINE, maxLines = 1)

/** A word on its own colour, no taller than the date it follows: the header keeps its height. */
@Composable
private fun DateMark(text: String, ground: Color, ink: Color) = Text(
    text,
    color = ink,
    fontSize = 13.sp,
    lineHeight = DATE_LINE,
    fontWeight = FontWeight.Medium,
    maxLines = 1,
    modifier = Modifier
        .clip(RoundedCornerShape(percent = 50))
        .background(ground)
        .padding(horizontal = 7.dp),
)

private val DATE_LINE = 18.sp

private val TET = Color(0xFFD32F2F)
private val FULL_MOON = Color(0xFFFFC93C)
private val LEAP_MONTH = Color(0xFF1C62B9)

@Preview(widthDp = 400, heightDp = 80)
@Composable
private fun HeaderClockTetPreview() = clockPreview(VietnameseStrings, 20_855)

@Preview(widthDp = 400, heightDp = 80)
@Composable
private fun HeaderClockFullMoonPreview() = clockPreview(EnglishStrings, 20_810)

@Preview(widthDp = 400, heightDp = 80)
@Composable
private fun HeaderClockLeapFullMoonPreview() = clockPreview(VietnameseStrings, 21_372)

@Composable
private fun clockPreview(strings: Strings, day: Long) = MytubeTheme {
    CompositionLocalProvider(LocalStrings provides strings) {
        clockParts(day * 86_400L, strings).let {
            HeaderClockContent(it, Tokens.text2, if (it.isFlowerSeason) rememberTetFlowers() else null)
        }
    }
}
