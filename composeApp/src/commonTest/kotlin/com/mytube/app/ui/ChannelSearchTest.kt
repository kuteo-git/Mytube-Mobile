package com.mytube.app.ui

import com.mytube.app.domain.model.Channel
import com.mytube.app.ui.subscriptions.channelsForList
import kotlin.test.Test
import kotlin.test.assertEquals

class ChannelSearchTest {

    private fun channel(name: String, subscribers: Long) = Channel(
        id = name,
        name = name,
        handle = "@$name",
        avatarPath = "",
        subscribed = true,
        subscriberCount = subscribers,
    )

    private val household = listOf(
        channel("relab", 0),
        channel("Trúc Nhân", 2_000_000),
        channel("PewDiePie", 109_000_000),
        channel("Đen Vâu", 5_000_000),
        channel("Mark Rober", 88_000_000),
        channel("alpha", 2_000_000),
    )

    private fun names(query: String) = channelsForList(household, query).map { it.name }

    @Test
    fun theLargestAudienceLeadsAndTiesGoByName() {
        assertEquals(
            listOf("PewDiePie", "Mark Rober", "Đen Vâu", "alpha", "Trúc Nhân", "relab"),
            names(""),
        )
    }

    @Test
    fun aSearchTypedWithoutDiacriticsFindsTheChannelThatHasThem() {
        assertEquals(listOf("Trúc Nhân"), names("truc nhan"))
        assertEquals(listOf("Đen Vâu"), names("den vau"))
    }

    @Test
    fun aSearchIgnoresCaseAndSurroundingSpaces() {
        assertEquals(listOf("PewDiePie"), names("  pewdie "))
    }

    @Test
    fun aSearchTypedWithDiacriticsStillMatches() {
        assertEquals(listOf("Trúc Nhân"), names("Trúc"))
    }

    @Test
    fun aNameStoredDecomposedIsFoundToo() {
        val decomposed = channel("Tru\u0301c Nha\u0302n", 1)
        assertEquals(listOf(decomposed), channelsForList(listOf(decomposed), "truc nhan"))
    }

    @Test
    fun aSearchThatMatchesNothingIsAnEmptyList() {
        assertEquals(emptyList(), names("zzz"))
    }
}
