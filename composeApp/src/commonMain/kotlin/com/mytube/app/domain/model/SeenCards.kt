package com.mytube.app.domain.model

/**
 * The cards one profile was shown at the head of a mixed shelf on the
 * television's Home, and when: what "not seen yet" is measured against.
 *
 * A mark lasts [SEEN_FOR_MILLIS]; an older one counts as never shown, so a
 * card left unopened comes back to the front after three days.
 */
data class SeenCards(val shownAt: Map<String, Long>) {

    fun seenRecently(id: String, nowMillis: Long): Boolean {
        val at = shownAt[id] ?: return false
        return nowMillis - at < SEEN_FOR_MILLIS
    }

    /** [ids] marked as shown at [atMillis], and every mark past its three days dropped. */
    fun withShown(ids: Collection<String>, atMillis: Long): SeenCards =
        SeenCards(shownAt.filterValues { atMillis - it < SEEN_FOR_MILLIS } + ids.associateWith { atMillis })

    companion object {
        val None = SeenCards(emptyMap())
    }
}

const val SEEN_FOR_MILLIS: Long = 3 * 24 * 60 * 60 * 1000L
