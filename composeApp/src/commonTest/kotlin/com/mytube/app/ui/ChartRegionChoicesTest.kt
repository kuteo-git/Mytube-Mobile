package com.mytube.app.ui

import com.mytube.app.domain.model.ChartRegion
import com.mytube.app.ui.more.regionChoices
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the region pill's menu offers: every other country, in the order the page knows them. */
class ChartRegionChoicesTest {

    @Test
    fun `the menu offers every region but the one on screen`() {
        assertEquals(listOf(ChartRegion.Global, ChartRegion.UnitedStates), regionChoices(ChartRegion.Vietnam))
        assertEquals(listOf(ChartRegion.Vietnam, ChartRegion.Global), regionChoices(ChartRegion.UnitedStates))
    }
}
