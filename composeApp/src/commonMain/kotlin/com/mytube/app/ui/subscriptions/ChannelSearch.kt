package com.mytube.app.ui.subscriptions

import com.mytube.app.domain.model.Channel

/**
 * The subscriptions as the list shows them: the channels whose name matches
 * [query], the largest audience first, ties by name. The web's Subscriptions
 * page orders and searches them the same way.
 */
fun channelsForList(channels: List<Channel>, query: String): List<Channel> {
    val wanted = foldForSearch(query)
    return channels
        .filter { wanted.isEmpty() || foldForSearch(it.name).contains(wanted) }
        .sortedWith(
            compareByDescending<Channel> { it.subscriberCount }.thenBy { foldForSearch(it.name) },
        )
}

/**
 * [text] without case or Vietnamese diacritics, so "truc nhan" finds "Trúc
 * Nhân". By table, because common Kotlin has no Unicode normaliser; the tone
 * marks and the letters' own marks (ă â ê ô ơ ư đ) all fold to the bare letter.
 */
internal fun foldForSearch(text: String): String = buildString {
    for (c in text.trim().lowercase()) {
        // A name stored decomposed carries its marks as combining characters.
        if (c in '\u0300'..'\u036F') continue
        append(BARE[c] ?: c)
    }
}

private val BARE: Map<Char, Char> = mapOf(
    'a' to "áàảãạăắằẳẵặâấầẩẫậ",
    'e' to "éèẻẽẹêếềểễệ",
    'i' to "íìỉĩị",
    'o' to "óòỏõọôốồổỗộơớờởỡợ",
    'u' to "úùủũụưứừửữự",
    'y' to "ýỳỷỹỵ",
    'd' to "đ",
).flatMap { (bare, marked) -> marked.map { it to bare } }.toMap()
