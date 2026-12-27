package com.mytube.app.ui.tv

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mytube.app.ui.i18n.LocalStrings
import com.mytube.app.ui.i18n.Strings
import com.mytube.app.ui.theme.Tokens
import kotlin.time.Clock
import kotlinx.coroutines.delay

/** Vietnam keeps UTC+7 the year round, and the app has no timezone database. */
private const val VN_OFFSET_SECONDS = 7 * 3_600L

/**
 * The clock in three pieces, so the header can draw the time large and the
 * date small. The weekday name and the SA/CH word belong to the language and
 * come from [Strings].
 */
data class ClockParts(val time: String, val meridiem: String, val date: String)

/**
 * `08:09` · `SA` · `Chủ nhật, 27/12` from a Unix second, in Vietnam time.
 *
 * Civil date from the day count by Howard Hinnant's algorithm, the weekday by
 * counting from the Thursday that was 1970-01-01. Twelve-hour, so midnight and
 * noon both read twelve. No year: the header has no room for one and the day
 * and month answer "what is today".
 */
fun clockParts(epochSeconds: Long, strings: Strings): ClockParts {
    val local = epochSeconds + VN_OFFSET_SECONDS
    val days = local / 86_400L
    val secondOfDay = local - days * 86_400L

    val weekday = ((days % 7L) + 4L).toInt() % 7 // 0 = Sunday

    val z = days + 719_468L
    val era = z / 146_097L
    val doe = z - era * 146_097L
    val yoe = (doe - doe / 1_460L + doe / 36_524L - doe / 146_096L) / 365L
    val dayOfYear = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * dayOfYear + 2L) / 153L
    val day = (dayOfYear - (153L * mp + 2L) / 5L + 1L).toInt()
    val month = (if (mp < 10L) mp + 3L else mp - 9L).toInt()

    val hour24 = (secondOfDay / 3_600L).toInt()
    val minute = ((secondOfDay % 3_600L) / 60L).toInt()
    val hour12 = (hour24 % 12).let { if (it == 0) 12 else it }

    return ClockParts(
        time = "${two(hour12)}:${two(minute)}",
        meridiem = if (hour24 < 12) strings.clockAm else strings.clockPm,
        date = "${strings.weekdays[weekday]}, ${two(day)}/${two(month)}",
    )
}

private fun two(n: Int): String = if (n < 10) "0$n" else n.toString()

/**
 * The television header's clock, where the Mytube mark used to be: the time
 * large for a reader across the room, the date under it. It ticks on the
 * minute, lining each update up with the wall clock rather than drifting a
 * second a loop. It takes no press, as the mark did not.
 */
@Composable
internal fun HeaderClock(modifier: Modifier = Modifier) {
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
    Column(modifier, horizontalAlignment = Alignment.End) {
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
        Text(parts.date, color = Tokens.text2, fontSize = 15.sp, lineHeight = 18.sp)
    }
}
