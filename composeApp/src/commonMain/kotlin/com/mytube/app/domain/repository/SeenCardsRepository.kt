package com.mytube.app.domain.repository

import com.mytube.app.domain.model.SeenCards

/** What each profile was shown at the head of the television's Home, kept on this device. */
interface SeenCardsRepository {
    suspend fun seenCards(profileId: String): SeenCards
    suspend fun setSeenCards(profileId: String, cards: SeenCards)
}
