package com.mytube.app.ui.search

import com.mytube.app.ui.home.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchRowTest {

    /**
     * "vị trí của search + chiều cao phải bằng với bottom bar": the field takes
     * the tab bar's place, the bar's height on the bar's [Size.miniGap]. It sat
     * on 16dp, 12dp above where the bar's circle had been.
     */
    @Test
    fun theSearchRowStandsWhereTheTabBarDoes() {
        assertEquals(Size.topBar + Size.miniGap, SEARCH_FIELD_ROW)
    }
}
