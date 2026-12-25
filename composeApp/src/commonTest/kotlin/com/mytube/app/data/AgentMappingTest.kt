package com.mytube.app.data

import com.mytube.app.data.remote.dto.AgentConversationDto
import com.mytube.app.data.remote.dto.AgentEventDto
import com.mytube.app.data.remote.dto.toDomain
import com.mytube.app.domain.model.AgentCard
import com.mytube.app.domain.model.AgentEvent
import com.mytube.app.domain.model.AgentFact
import com.mytube.app.domain.model.AgentIntent
import com.mytube.app.domain.model.AgentSource
import com.mytube.app.domain.model.StartAt
import com.mytube.app.domain.model.AgentTurn
import com.mytube.app.domain.model.AnswerPart
import com.mytube.app.domain.model.withoutCues
import com.mytube.app.domain.model.FilmCard
import com.mytube.app.domain.model.answerParts
import com.mytube.app.domain.model.AgentSeek
import com.mytube.app.domain.model.GuideStatus
import com.mytube.app.domain.model.VideoChapter
import com.mytube.app.domain.model.answerMoments
import com.mytube.app.domain.model.chapterAt
import com.mytube.app.data.remote.dto.VideoChaptersDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

/**
 * What `POST /api/agent/search` streams, line by line, and what the app makes
 * of it. Every line below is copied from the running gateway (2026-12-19).
 */
class AgentMappingTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun events(line: String) = json.decodeFromString(AgentEventDto.serializer(), line).toDomain()

    private fun event(line: String) = events(line).lastOrNull()

    @Test
    fun aReplyIsTheAgentsLine() {
        val reply = assertIs<AgentEvent.Reply>(event("""{"type":"reply","text":"Okee, mình tìm Bí Kíp Luyện Rồng cho bạn ngay!"}"""))
        assertEquals("Okee, mình tìm Bí Kíp Luyện Rồng cho bạn ngay!", reply.text)
    }

    @Test
    fun aReplySaysAPlaylistIsComingBeforeItsSongs() {
        val reply = assertIs<AgentEvent.Reply>(
            event("""{"type":"reply","text":"Mình lập playlist indie Việt hay cho bạn nè.","intent":"playlist","playlistTitle":"Indie Việt Discovery"}"""),
        )
        assertEquals(AgentIntent.Playlist, reply.intent)
        assertEquals("Indie Việt Discovery", reply.playlistTitle)
    }

    @Test
    fun aReplyFromAnOlderGatewayIsAFind() {
        assertEquals(AgentIntent.Find, assertIs<AgentEvent.Reply>(event("""{"type":"reply","text":"ok"}""")).intent)
    }

    @Test
    fun aFilmCardIsAPlexMovie() {
        val cards = assertIs<AgentEvent.Cards>(
            event(
                """{"type":"cards","cards":[{"source":"films","film":{"id":"plex-921","kind":"movie","title":"Bí Kíp Luyện Rồng","year":2025,"posterPath":"plex-921/poster.jpg","progress":0,"addedAt":"2026-06-09T04:11:03Z","thumbnailPath":"plex-921/backdrop.jpg","durationSeconds":7519,"genres":["Phim Gia Đình","Phim Hành Động"],"seasonCount":0,"episodeCount":0,"unwatchedCount":0,"showId":"","season":0,"episode":0,"episodeTitle":""}}]}""",
            ),
        ).cards
        val card = assertIs<AgentCard.OfFilm>(cards.single())
        val movie = assertIs<FilmCard.Movie>(card.film)
        assertEquals("plex-921", card.id)
        assertEquals("Bí Kíp Luyện Rồng", movie.title)
        assertEquals(2025, movie.year)
        assertEquals("plex-921/poster.jpg", movie.posterPath)
    }

    @Test
    fun aChannelCardIsAVideoWithItsChannelAndPicture() {
        val cards = assertIs<AgentEvent.Cards>(
            event(
                """{"type":"cards","cards":[{"source":"channel","video":{"id":"bgSQw8dLg0g","title":"Cận Cảnh iPhone Air sau 1 năm không ốp","channelName":"Tinh tế","channelId":"UCyQobySFx_h9oFwsBV0KGdg","durationSeconds":346,"viewCount":24000,"thumbnailUrl":"https://i.ytimg.com/vi/bgSQw8dLg0g/hq720.jpg?sqp=-oaymwEXCNAFEJQDSFryq4qpAwkIARUAAIhCGAE=&rs=AOn4CLBzmB0OaFSpFBUlDS-tfEhheyhJHg","sourceUrl":"https://www.youtube.com/watch?v=bgSQw8dLg0g","publishedAt":"2026-12-15T13:25:40Z","inLibrary":true}}]}""",
            ),
        ).cards
        val card = assertIs<AgentCard.OfVideo>(cards.single())
        assertEquals(AgentSource.Channel, card.source)
        assertEquals("bgSQw8dLg0g", card.video.id)
        assertEquals("Tinh tế", card.video.channel.name)
        assertEquals(346, card.video.durationSeconds)
        assertTrue(card.video.thumbnailPath.startsWith("https://i.ytimg.com/vi/bgSQw8dLg0g/"))
        assertEquals("https://www.youtube.com/watch?v=bgSQw8dLg0g", card.video.sourceUrl)
        assertTrue(card.video.inLibrary)
    }

    @Test
    fun aFactIsACodeWithItsName() {
        val fact = assertIs<AgentEvent.Fact>(event("""{"type":"fact","fact":"film_found","name":"Bí Kíp Luyện Rồng"}"""))
        assertEquals(AgentFact.FilmFound("Bí Kíp Luyện Rồng"), fact.fact)
        assertEquals(AgentFact.NothingFound, assertIs<AgentEvent.Fact>(event("""{"type":"fact","fact":"nothing"}""")).fact)
    }

    @Test
    fun theEndSaysWhatToOpen() {
        val done = assertIs<AgentEvent.Done>(event("""{"type":"done","intent":"film","openId":"plex-921","moreQuery":"Bí Kíp Luyện Rồng"}"""))
        assertEquals(AgentIntent.Film, done.intent)
        assertEquals("plex-921", done.openId)
        assertEquals("Bí Kíp Luyện Rồng", done.moreQuery)
        assertEquals("", done.playlistTitle)
        assertEquals(false, done.fallback)
    }

    @Test
    fun aChannelAnswerOpensNothing() {
        val done = assertIs<AgentEvent.Done>(event("""{"type":"done","intent":"channel","moreQuery":"Tinh tế best videos"}"""))
        assertEquals(AgentIntent.Channel, done.intent)
        assertEquals("", done.openId)
    }

    @Test
    fun whatANewerGatewaySendsIsLeftOut() {
        assertNull(event("""{"type":"thinking","text":"…"}"""))
        assertNull(event("""{"type":"fact","fact":"weather_sunny"}"""))
    }

    // Lines copied from the gateway (2026-12-20), the cards cut to one.
    @Test
    fun aStreamedPieceOfTheAnswerIsAPiece() {
        assertEquals(AgentEvent.AnswerPiece(" như ⟦2⟧ và "), event("""{"type":"answer","delta":" như ⟦2⟧ và "}"""))
    }

    @Test
    fun aQuickLineWithACodeIsAReply() {
        val reply = assertIs<AgentEvent.Reply>(event("""{"type":"reply","text":"Mình tìm bài \"Cô Hàng Xóm\" của Quang Lê trong thư viện trước nhé.","code":"looking"}"""))
        assertEquals("Mình tìm bài \"Cô Hàng Xóm\" của Quang Lê trong thư viện trước nhé.", reply.text)
    }

    @Test
    fun cardsThatSayTheirKindGiveTheShapeFirst() {
        val line = """{"type":"cards","cards":[{"source":"youtube","video":{"id":"wxPPcumAiU4","title":"PBN 72 | Quang Lê - Cô Hàng Xóm","channelName":"Thuy Nga","channelId":"UC7nMrW3baKp0dA5Tz9ulVYQ","channelAvatarPath":"channels/UC7nMrW3baKp0dA5Tz9ulVYQ/avatar.jpg","durationSeconds":303,"viewCount":24502769,"thumbnailUrl":"https://i.ytimg.com/vi/wxPPcumAiU4/hqdefault.jpg","sourceUrl":"https://www.youtube.com/watch?v=wxPPcumAiU4","publishedAt":"2019-12-20T00:00:00Z","inLibrary":false}}],"intent":"playlist","playlistTitle":"Quang Lê"}"""
        val (shape, cards) = events(line)
        assertEquals(AgentEvent.Shape(AgentIntent.Playlist, "Quang Lê"), shape)
        assertEquals(listOf("wxPPcumAiU4"), assertIs<AgentEvent.Cards>(cards).cards.map { it.id })
    }

    @Test
    fun aKeptTurnIsReadWhole() {
        val dto = json.decodeFromString(
            AgentConversationDto.serializer(),
            """{"turns":[{"question":"nhạc US","answer":"Đây là chart Mỹ ⟦1⟧","kind":"playlist","intent":"playlist","title":"US","cards":[{"source":"chart","video":{"id":"a1","title":"Espresso","channelName":"Sabrina","durationSeconds":175,"viewCount":2000000,"thumbnailUrl":"","sourceUrl":"https://www.youtube.com/watch?v=a1","inLibrary":false}}],"at":"2026-12-20T12:00:00+07:00"}]}""",
        )
        val turn = dto.turns.single().toDomain()
        assertEquals(AgentTurn("nhạc US", "Đây là chart Mỹ ⟦1⟧", AgentIntent.Playlist, "US", turn.cards), turn)
        assertEquals(listOf("a1"), turn.cards.map { it.id })
    }

    @Test
    fun anAnswerIsCutIntoWordsAndPointers() {
        assertEquals(
            listOf(AnswerPart.Words("Nghe "), AnswerPart.Cite(1), AnswerPart.Words(" rồi "), AnswerPart.Words(".")),
            answerParts("Nghe ⟦1⟧ rồi ⟦9⟧.", cards = 2),
        )
        assertEquals(listOf(AnswerPart.Words("Nghe ")), answerParts("Nghe ⟦1", cards = 2), "half a pointer waits")
    }

    // The voice laughs, sighs and clears its throat as the R1's does; no
    // screen shows the cue.
    @Test
    fun aSoundCueIsAPartOfItsOwnNeverWords() {
        val parts = answerParts("[cười] Có chứ bạn, tối nay [Thở dài ] mưa rồi ⟦1⟧ [hắng giọng]", cards = 1)
        assertEquals(
            listOf(
                AnswerPart.Cue("cười"), AnswerPart.Words("Có chứ bạn, tối nay "), AnswerPart.Cue("thở dài"),
                AnswerPart.Words("mưa rồi "), AnswerPart.Cite(1), AnswerPart.Words(" "), AnswerPart.Cue("hắng giọng"),
            ),
            parts,
        )
        assertEquals(listOf(AnswerPart.Words("Vui quá ")), answerParts("Vui quá [cư", cards = 0), "half a cue waits")
        assertEquals(listOf(AnswerPart.Words("Ồ [vỗ tay]")), answerParts("Ồ [vỗ tay]", cards = 0), "a bracket the voice cannot make is the answer's own words")
        assertEquals(listOf(AnswerPart.Words("Giá [2025] đây")), answerParts("Giá [2025] đây", cards = 0))
    }

    @Test
    fun aChannelCardIsTheChannelAndHowManyOfItsVideosFit() {
        val cards = assertIs<AgentEvent.Cards>(event("""{"type":"cards","cards":[{"source":"channels","channel":{"id":"UCyQobySFx_h9oFwsBV0KGdg","name":"Tinh tế","handle":"@tinhte","avatarPath":"channels/UCyQobySFx_h9oFwsBV0KGdg/avatar.jpg","subscriberCount":1630000,"subscribed":true,"videos":6}}]}"""))
        val card = assertIs<AgentCard.OfChannel>(cards.cards.single())
        assertEquals("channel:UCyQobySFx_h9oFwsBV0KGdg", card.id)
        assertEquals(1_630_000, card.channel.subscriberCount)
        assertTrue(card.channel.subscribed)
        assertEquals(6, card.videos)
    }

    @Test
    fun anEpisodeOfAListCarriesItsNumberAndAnyOtherCardNone() {
        val cards = assertIs<AgentEvent.Cards>(
            event("""{"type":"cards","cards":[{"source":"youtube","video":{"id":"8U0LmWFADl4","title":"THAM VỌNG GIÀU SANG Tập 44"},"number":44},{"source":"films","film":{"id":"plex-295","kind":"episode","title":"Trò Chơi Vương Quyền","season":2,"episode":3},"number":3},{"source":"youtube","video":{"id":"a","title":"Bolero"}}],"intent":"playlist","playlistTitle":"THAM VỌNG GIÀU SANG"}"""),
        ).cards
        assertEquals(listOf(44, 3, 0), cards.map { it.number })
    }

    @Test
    fun aPassageCardOpensAtItsSecond() {
        val cards = assertIs<AgentEvent.Cards>(event("""{"type":"cards","cards":[{"source":"transcript","startSeconds":754,"video":{"id":"talk","title":"Lex Fridman #400","channelName":"Lex Fridman","durationSeconds":9000,"viewCount":1,"thumbnailUrl":"","sourceUrl":"https://www.youtube.com/watch?v=talk","inLibrary":true}}]}"""))
        val card = assertIs<AgentCard.OfVideo>(cards.cards.single())
        assertEquals(AgentSource.Transcript, card.source)
        assertEquals(StartAt.At(754), card.start)
    }

    /** The gateway omits a zero second: a passage said at 0:00 still opens there, not where it was left. */
    @Test
    fun aPassageAtTheVeryStartOpensAtZero() {
        val cards = assertIs<AgentEvent.Cards>(event("""{"type":"cards","cards":[{"source":"transcript","video":{"id":"talk","title":"Intro","channelName":"C","durationSeconds":90,"viewCount":1,"thumbnailUrl":"","sourceUrl":"https://www.youtube.com/watch?v=talk","inLibrary":true}},{"source":"library","video":{"id":"song","title":"Song","channelName":"C","durationSeconds":200,"viewCount":1,"thumbnailUrl":"","sourceUrl":"https://www.youtube.com/watch?v=song","inLibrary":true}}]}"""))
        assertEquals(StartAt.At(0), assertIs<AgentCard.OfVideo>(cards.cards[0]).start)
        assertEquals(StartAt.Resume, assertIs<AgentCard.OfVideo>(cards.cards[1]).start, "any other card opens where it was left")
    }

    @Test
    fun theMomentAskedForOverAVideoIsSought() {
        // Copied from the gateway: "tới đoạn nói về số 0 đi" at 15:00.
        val done = assertIs<AgentEvent.Done>(event("""{"type":"done","intent":"chat","seekSeconds":1172,"moreQuery":"tới đoạn nói về số 0 đi"}"""))
        assertEquals(AgentSeek.To(1172), done.seek)
        assertEquals(AgentSeek.Stay, assertIs<AgentEvent.Done>(event("""{"type":"done","intent":"chat"}""")).seek)
        assertEquals(AgentSeek.To(0), assertIs<AgentEvent.Done>(event("""{"type":"done","seekSeconds":0}""")).seek, "the start is a moment too")
    }

    @Test
    fun aMomentIsAButtonAndKeepsThePhraseItWasNamedIn() {
        val answer = "Video kể từ mảnh xương ở Lebombo ⟦@0⟧, qua sổ sách Lưỡng Hà ⟦@224⟧ ⟦@353⟧. Đến đoạn ⟦@890⟧ thì căng."
        val parts = answerParts(answer, cards = 0)
        assertEquals(
            listOf(AnswerPart.Moment(0), AnswerPart.Moment(224), AnswerPart.Moment(353), AnswerPart.Moment(890)),
            parts.filterIsInstance<AnswerPart.Moment>(),
        )
        assertEquals(listOf(AnswerPart.Words("Đến đoạn ")), answerParts("Đến đoạn ⟦@89", cards = 0), "half a moment waits")
        assertEquals(
            listOf(
                0 to "Video kể từ mảnh xương ở Lebombo",
                224 to "Qua sổ sách Lưỡng Hà",
                353 to "Qua sổ sách Lưỡng Hà",
                890 to "Đến đoạn thì căng",
            ),
            answerMoments(answer, cards = 0),
        )
        assertEquals(listOf(0), answerMoments("⟦@0⟧ rồi lại ⟦@0⟧", cards = 0).map { it.first }, "each moment once")
    }

    @Test
    fun aChapterListKeepsEachTitleWholeWithoutItsWrittenTime() {
        // As the gateway wrote it (2026-12-21): the colon inside "0:00" cut
        // the title, which read "00 Chín quốc gia…".
        val answer = "Bạn ơi, mình liệt kê lại cho bạn nha :\n0:00 Chín quốc gia sở hữu vũ khí hạt nhân ⟦@0⟧\n1:02 Manhattan Project và Mỹ có bom đầu tiên ⟦@62⟧\nBom nổ bằng 21.000 tấn TNT ⟦@700⟧"
        assertEquals(
            listOf(
                0 to "Chín quốc gia sở hữu vũ khí hạt nhân",
                62 to "Manhattan Project và Mỹ có bom đầu tiên",
                700 to "Bom nổ bằng 21.000 tấn TNT",
            ),
            answerMoments(answer, cards = 0),
        )
    }

    @Test
    fun aTimeWrittenBeforeItsTitleTakesTheTitleAfterIt() {
        // As the gateway wrote it (2026-12-21).
        val answer = "Mục lục: bắt đầu từ ⟦@0⟧ Chín quốc gia sở hữu vũ khí hạt nhân, rồi ⟦@62⟧ Manhattan Project, ⟦@378⟧ gián điệp Liên Xô."
        assertEquals(
            listOf(0 to "Chín quốc gia sở hữu vũ khí hạt nhân", 62 to "Manhattan Project", 378 to "Gián điệp Liên Xô"),
            answerMoments(answer, cards = 0),
        )
    }

    @Test
    fun momentsNamedInOneSentenceEachKeepTheirOwnPhrase() {
        // As the gateway wrote it (2026-12-21): three rows had read the same sentence.
        val answer = "Các đoạn hay bạn có thể xem: đoạn bàn về Crillion ở ⟦@36⟧, đoạn kể về giải thưởng ở ⟦@317⟧ và đoạn phỏng vấn Witcher 4 ở ⟦@2856⟧."
        assertEquals(
            listOf(
                36 to "Đoạn bàn về Crillion",
                317 to "Đoạn kể về giải thưởng",
                2856 to "Đoạn phỏng vấn Witcher 4",
            ),
            answerMoments(answer, cards = 0),
        )
    }

    @Test
    fun chaptersComeAsTheGatewayWroteThem() {
        // Copied from the gateway (doHm3dK2qRY, first two of twelve).
        val guide = json.decodeFromString(
            VideoChaptersDto.serializer(),
            """{"status":"ready","chapters":[{"startSeconds":0,"title":"Mảnh xương khắc vạch 40.000 năm"},{"startSeconds":93,"title":"Trẻ em và cảm giác về số lượng"}],"questions":["Ai là người đầu tiên phát minh ra toán học?","Toán học là phát minh hay khám phá?"]}""",
        ).toDomain()
        assertEquals(GuideStatus.Ready, guide.status)
        assertEquals(VideoChapter(93, "Trẻ em và cảm giác về số lượng"), guide.chapters[1])
        assertEquals(2, guide.questions.size)
        val making = json.decodeFromString(VideoChaptersDto.serializer(), """{"status":"making","chapters":[],"questions":[]}""").toDomain()
        assertEquals(GuideStatus.Making, making.status)
        assertEquals(GuideStatus.None, json.decodeFromString(VideoChaptersDto.serializer(), """{}""").toDomain().status)
    }

    @Test
    fun theChapterPlayingIsTheLastStarted() {
        val chapters = listOf(VideoChapter(0, "a"), VideoChapter(93, "b"), VideoChapter(192, "c"))
        assertEquals(0, chapterAt(chapters, 92.9))
        assertEquals(1, chapterAt(chapters, 93.0))
        assertEquals(2, chapterAt(chapters, 4000.0))
        assertEquals(-1, chapterAt(emptyList(), 10.0))
    }

    private companion object {
        /** Copied from the gateway: a channel's video, a film and a YouTube result. */
        const val CARDS_LINE = """{"type":"cards","cards":[{"source":"channel","video":{"id":"bgSQw8dLg0g","title":"Cận Cảnh iPhone Air sau 1 năm không ốp","channelName":"Tinh tế","channelId":"UCyQobySFx_h9oFwsBV0KGdg","durationSeconds":346,"viewCount":24000,"thumbnailUrl":"https://i.ytimg.com/vi/bgSQw8dLg0g/hq720.jpg?sqp=-oaymwEXCNAFEJQDSFryq4qpAwkIARUAAIhCGAE=&rs=AOn4CLBzmB0OaFSpFBUlDS-tfEhheyhJHg","sourceUrl":"https://www.youtube.com/watch?v=bgSQw8dLg0g","publishedAt":"2026-12-15T13:25:40Z","inLibrary":true}},{"source":"films","film":{"id":"plex-921","kind":"movie","title":"Bí Kíp Luyện Rồng","year":2025,"posterPath":"plex-921/poster.jpg","progress":0,"addedAt":"2026-06-09T04:11:03Z","thumbnailPath":"plex-921/backdrop.jpg","durationSeconds":7519,"genres":["Phim Gia Đình","Phim Hành Động"],"seasonCount":0,"episodeCount":0,"unwatchedCount":0,"showId":"","season":0,"episode":0,"episodeTitle":""}},{"source":"youtube","video":{"id":"CxbMDiwPTs0","title":"Is the iPhone 17 still worth buying?","channelName":"Duy Luân Dễ Thương","channelId":"UCQ0jSGgYMLmRMeTE6UaPPXg","channelAvatarPath":"channels/UCQ0jSGgYMLmRMeTE6UaPPXg/avatar.jpg","durationSeconds":533,"viewCount":37093,"thumbnailUrl":"https://i.ytimg.com/vi/CxbMDiwPTs0/hq720.jpg","sourceUrl":"https://www.youtube.com/watch?v=CxbMDiwPTs0","publishedAt":"2026-11-29T00:00:00Z","inLibrary":true}}]}"""
    }

    @Test
    fun theSeekBarBreaksWhereEachChapterAfterTheFirstStarts() {
        val chapters = listOf(VideoChapter(0, "a"), VideoChapter(250, "b"), VideoChapter(750, "c"), VideoChapter(1200, "past the end"))
        assertEquals(listOf(0.25f, 0.75f), com.mytube.app.domain.model.chapterMarks(chapters, 1000.0))
        assertEquals(emptyList(), com.mytube.app.domain.model.chapterMarks(chapters, 0.0))
    }

    @Test
    fun theQuickLineIsShownWithoutItsSoundCues() {
        // Seen on the TV: "[cười] Mình tìm lại nhạc Sơn Tùng M-TP cho bạn nha!"
        // over the cards. The cue is for the voice that reads the line.
        assertEquals(
            "Mình tìm lại nhạc Sơn Tùng M-TP cho bạn nha!",
            withoutCues("[cười] Mình tìm lại nhạc Sơn Tùng M-TP cho bạn nha!"),
        )
        assertEquals("Ừ, để mình xem.", withoutCues("Ừ, [hắng giọng] để mình xem. [thở dài]"))
    }

    @Test
    fun aTitlesOwnBracketsStayAndOnlyTheVoicesSoundsGo() {
        assertEquals(
            "Nơi Này Có Anh [Official MV] và Lạc Trôi [Lyrics Video]",
            withoutCues("Nơi Này Có Anh [Official MV] và Lạc Trôi [Lyrics Video]"),
        )
        assertEquals("Ba triệu view. Có cả bản live.", withoutCues("Ba triệu view [cười]. Có cả bản live."))
    }

    @Test
    fun aCueTheModelVariesIsStillHidden() {
        // The reported leak was "cười" and "hắng giọng" read on screen: a model
        // that writes "[cười nhẹ]" or "[Hắng giọng một cái]" means the same sound.
        assertEquals("Nghe hay đấy.", withoutCues("[cười nhẹ] Nghe hay đấy."))
        assertEquals("Ừ, để mình xem.", withoutCues("Ừ, [Hắng giọng một cái] để mình xem."))
        assertEquals(
            listOf(AnswerPart.Cue("cười"), AnswerPart.Words("Nghe hay đấy.")),
            answerParts("[cười lớn] Nghe hay đấy.", cards = 0),
        )
    }
}
