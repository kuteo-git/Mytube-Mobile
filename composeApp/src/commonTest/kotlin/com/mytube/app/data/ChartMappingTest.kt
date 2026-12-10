package com.mytube.app.data

import com.mytube.app.data.remote.dto.ChartDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.data.remote.dto.wireName
import com.mytube.app.domain.model.ChartKind
import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.domain.model.RankMove
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * `GET /api/charts/{chart}?region=`, as the gateway answers it. The first body
 * is copied from the running gateway on 2026-12-10; the second is the same
 * shape with the ranks of a chart that has changed since it was first seen.
 */
class ChartMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun aChartSeenForTheFirstTimeHasRanksAndNoMovement() {
        val chart = json.decodeFromString<ChartDto>(
            """
            {"chart":"top-videos","region":"vn","title":"Top 100 Music Videos Vietnam",
             "checkedAt":"2026-12-10T04:19:32Z","hasPrevious":false,
             "entries":[
              {"rank":1,"previousRank":0,"video":{"id":"hGu7BVQy5G0",
               "title":"Như Một Người Rưng - Chủ Tịch Mai x Giám Đốc Hà | Official M/V",
               "channelName":"OSAD Official and Hà An Huy Official","durationSeconds":180,
               "viewCount":30000000,"thumbnailUrl":"https://i.ytimg.com/vi/hGu7BVQy5G0/hqdefault.jpg",
               "sourceUrl":"https://www.youtube.com/watch?v=hGu7BVQy5G0",
               "publishedAt":"2026-11-10T04:19:31Z","inLibrary":false}},
              {"rank":2,"previousRank":0,"video":{"id":"L-m02SZQtTI",
               "title":"500K NHẠC LỘN XỘN SIÊU PEAK","channelName":"Việt Mino and 2 more",
               "durationSeconds":300,"viewCount":5200000,
               "thumbnailUrl":"https://i.ytimg.com/vi/L-m02SZQtTI/hqdefault.jpg",
               "sourceUrl":"https://www.youtube.com/watch?v=L-m02SZQtTI",
               "publishedAt":"2026-11-12T04:19:31Z","inLibrary":true}}
             ]}
            """.trimIndent(),
        ).toDomain(ChartKind.TopVideos, ChartRegion.Vietnam)

        assertEquals("Top 100 Music Videos Vietnam", chart.title)
        assertEquals("2026-12-10T04:19:32Z", chart.checkedAt)
        assertEquals(listOf(1, 2), chart.entries.map { it.rank })
        assertEquals(listOf(RankMove.Untracked, RankMove.Untracked), chart.entries.map { it.move })

        val first = chart.entries.first().video
        assertEquals("hGu7BVQy5G0", first.id)
        assertEquals("OSAD Official and Hà An Huy Official", first.channel.name)
        assertEquals(180, first.durationSeconds)
        assertEquals("https://www.youtube.com/watch?v=hGu7BVQy5G0", first.sourceUrl)
        assertFalse(first.inLibrary, "a row not in the library must be written before it is opened")
        assertEquals(true, chart.entries[1].video.inLibrary)
    }

    @Test
    fun movementIsReadAgainstThePreviousRank() {
        val chart = json.decodeFromString<ChartDto>(
            """
            {"title":"Top 100 Songs Vietnam","checkedAt":"2026-12-17T04:00:00Z","hasPrevious":true,
             "entries":[
              {"rank":1,"previousRank":3,"video":{"id":"a"}},
              {"rank":2,"previousRank":2,"video":{"id":"b"}},
              {"rank":3,"previousRank":1,"video":{"id":"c"}},
              {"rank":4,"previousRank":0,"video":{"id":"d"}}
             ]}
            """.trimIndent(),
        ).toDomain(ChartKind.TopSongs, ChartRegion.Vietnam)

        assertEquals(
            listOf(RankMove.Up(2), RankMove.Same, RankMove.Down(2), RankMove.New),
            chart.entries.map { it.move },
        )
    }

    @Test
    fun theWireNamesAreTheGatewaysRoutes() {
        assertEquals(
            listOf("top-videos", "daily-videos", "top-songs"),
            ChartKind.entries.map { it.wireName },
        )
        assertEquals(listOf("vn", "global", "us"), ChartRegion.entries.map { it.wireName })
    }
}
