package com.mytube.app.ui.watch

import com.mytube.app.domain.model.StyleProgress
import com.mytube.app.domain.model.TranslationStyle
import com.mytube.app.ui.i18n.EnglishStrings
import com.mytube.app.ui.i18n.VietnameseStrings
import kotlin.test.Test
import kotlin.test.assertEquals

class TranslationMenuTest {

    @Test
    fun `the menu lists the four voices, the one in use ticked, a half done one with its share`() {
        val translation = DraftOnly.copy(
            style = TranslationStyle.Playful,
            styles = DraftOnly.styles.map {
                if (it.style == TranslationStyle.Playful) StyleProgress(it.style, 4, 10) else it
            },
        )
        val chosen = mutableListOf<TranslationStyle>()

        val rows = translationMenu(translation, VietnameseStrings, onChoose = { chosen += it })

        assertEquals(listOf("Nháp", "Chuẩn", "Lầy · 40%", "Bựa"), rows.map { it.label })
        assertEquals(listOf(false, false, true, false), rows.map { it.checked })
        rows[3].onClick()
        assertEquals(listOf(TranslationStyle.Crude), chosen)
    }

    @Test
    fun `each voice is named in the viewer's language`() {
        assertEquals(
            listOf("Draft", "Standard", "Playful", "Crude"),
            TranslationStyle.entries.map { styleName(it, EnglishStrings) },
        )
    }
}
