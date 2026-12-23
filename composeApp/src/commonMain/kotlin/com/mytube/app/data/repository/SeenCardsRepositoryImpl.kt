package com.mytube.app.data.repository

import com.mytube.app.data.local.SettingsDataSource
import com.mytube.app.data.local.SettingsKeys
import com.mytube.app.domain.model.SeenCards
import com.mytube.app.domain.repository.SeenCardsRepository

class SeenCardsRepositoryImpl(private val settings: SettingsDataSource) : SeenCardsRepository {

    override suspend fun seenCards(profileId: String): SeenCards =
        decodeSeenCards(settings.get(SettingsKeys.TV_SEEN + profileId).orEmpty())

    override suspend fun setSeenCards(profileId: String, cards: SeenCards) =
        settings.set(SettingsKeys.TV_SEEN + profileId, encodeSeenCards(cards))
}

/** One `id<TAB>millis` per line: an id is a YouTube id or a catalogue id, never with a tab in it. */
internal fun encodeSeenCards(cards: SeenCards): String =
    cards.shownAt.entries.joinToString("\n") { (id, at) -> "$id\t$at" }

/** What [encodeSeenCards] wrote; a line it could not have written is skipped, not a failure. */
internal fun decodeSeenCards(raw: String): SeenCards = SeenCards(
    raw.lineSequence().mapNotNull { line ->
        val parts = line.split('\t')
        val at = parts.getOrNull(1)?.toLongOrNull()
        if (parts.size != 2 || parts[0].isEmpty() || at == null) null else parts[0] to at
    }.toMap(),
)
