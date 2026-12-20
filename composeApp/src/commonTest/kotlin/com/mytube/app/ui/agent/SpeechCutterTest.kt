package com.mytube.app.ui.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SpeechCutterTest {

    private val weather = "Hôm nay ở Bình Hòa Trung, Mộc Hóa, Long An đang mây cụm, khoảng 32°C, cảm giác 36°, độ ẩm 55%. " +
        "Tối nay khoảng 21h trời sẽ mưa nhẹ, bạn nhớ chuẩn bị áo mưa nhé. Ngày mai nắng."

    private val weatherPieces = listOf(
        // Its first sentence is 94 letters, past the window: cut at the last comma inside it.
        "Hôm nay ở Bình Hòa Trung, Mộc Hóa, Long An đang mây cụm, khoảng 32°C,",
        "cảm giác 36°, độ ẩm 55%.",
        // Two whole sentences fit in 80 letters, so they are one piece.
        "Tối nay khoảng 21h trời sẽ mưa nhẹ, bạn nhớ chuẩn bị áo mưa nhé. Ngày mai nắng.",
    )

    @Test
    fun anAnswerIsCutAsTheR1CutsIt() {
        assertEquals(weatherPieces, SpeechCutter().cut(weather, finished = true))
    }

    @Test
    fun theFirstPieceIsSaidBeforeTheAnswerIsWrittenAndEachSentenceAsItEnds() {
        val cutter = SpeechCutter()
        val pieces = mutableListOf<String>()
        var firstAt = -1
        for (end in 1..weather.length) {
            pieces += cutter.cut(weather.substring(0, end), finished = false)
            if (firstAt < 0 && pieces.isNotEmpty()) firstAt = end
        }
        pieces += cutter.cut(weather, finished = true)
        // Written a letter at a time, a sentence goes as soon as it ends.
        assertEquals(
            weatherPieces.take(2) + listOf("Tối nay khoảng 21h trời sẽ mưa nhẹ, bạn nhớ chuẩn bị áo mưa nhé.", "Ngày mai nắng."),
            pieces,
        )
        assertTrue(firstAt in 1 until 90, "the first piece came out at $firstAt of ${weather.length}")
    }

    @Test
    fun theFirstPieceEndsAtTheEarliestSentenceEndNeverAComma() {
        assertEquals(
            listOf("Dạ.", "Mình tìm được ba video, cả ba đều hay."),
            SpeechCutter().cut("Dạ. Mình tìm được ba video, cả ba đều hay.", finished = true),
        )
    }

    @Test
    fun anEllipsisIsOneEndAndADecimalIsNone() {
        assertEquals(
            listOf("Ừm...", "để mình xem. Có 3.5 triệu lượt xem."),
            SpeechCutter().cut("Ừm... để mình xem. Có 3.5 triệu lượt xem.", finished = true),
        )
    }

    @Test
    fun aNumberStillBeingWrittenWaits() {
        val cutter = SpeechCutter()
        assertEquals(emptyList(), cutter.cut("Khoảng 3.", finished = false))
        assertEquals(listOf("Khoảng 3.5 độ."), cutter.cut("Khoảng 3.5 độ.", finished = false))
    }

    @Test
    fun wordsWithoutAnEndWaitUntilTheAnswerIsOverOrTooLong() {
        val cutter = SpeechCutter()
        assertEquals(emptyList(), cutter.cut("Không có dấu câu nào cả", finished = false))
        assertEquals(listOf("Không có dấu câu nào cả"), cutter.cut("Không có dấu câu nào cả", finished = true))

        // Only words with no mark for longer than any sentence are cut at a space.
        val long = "một hai ba bốn năm sáu bảy tám chín mười ".repeat(6).trim()
        assertTrue(long.length > 200)
        val first = SpeechCutter().cut(long, finished = false).single()
        assertTrue(first.length <= 200 && long.startsWith(first), first)
    }

    // Measured 2026-12-20 on the TV: "...như Thỏ Ơi Full" and "Giam Sóng Gió, ..."
    // were said as two clips, a title broken by a pause and a new breath.
    @Test
    fun aLongSentenceIsCutAtACommaNeverInsideAPhrase() {
        val answer = "Đây là các phim Trấn Thành mới nhất. " +
            "Mình ưu tiên những cái vừa đăng trong tháng này như Thỏ Ơi Full Giam Sóng Gió, cùng các phim Tết 2027 sắp chiếu."
        val pieces = streamed(answer)
        assertEquals(
            listOf(
                "Đây là các phim Trấn Thành mới nhất.",
                "Mình ưu tiên những cái vừa đăng trong tháng này như Thỏ Ơi Full Giam Sóng Gió,",
                "cùng các phim Tết 2027 sắp chiếu.",
            ),
            pieces,
        )
    }

    @Test
    fun aLongSentenceWithNoCommaIsSaidWhole() {
        val sentence = "Ngoài ra còn có Kế Hoạch Trăm Tỷ và Nhà Ma Xó đều là những phim chiếu rạp được nhiều người xem nhất năm nay."
        assertTrue(sentence.length > 80)
        assertEquals(listOf("Mở nhé.", sentence), streamed("Mở nhé. $sentence"))
    }

    private fun streamed(answer: String): List<String> {
        val cutter = SpeechCutter()
        val pieces = (1..answer.length).flatMap { cutter.cut(answer.take(it), finished = false) }
        return pieces + cutter.cut(answer, finished = true)
    }
}
