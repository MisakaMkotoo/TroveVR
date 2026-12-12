package com.exodidio.tune.ui.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveGridColumnsTest {

    @Test
    fun `narrow widths clamp to minimum two columns`() {
        assertEquals(2, adaptiveGridColumns(availableWidth = 360.dp))
        assertEquals(2, adaptiveGridColumns(availableWidth = 400.dp))
    }

    @Test
    fun `wider containers scale columns dynamically with container width`() {
        val medium = adaptiveGridColumns(availableWidth = 720.dp)
        val wide = adaptiveGridColumns(availableWidth = 1000.dp)
        val vrDefault = adaptiveGridColumns(availableWidth = 1200.dp)

        assertEquals(3, medium)
        assertEquals(5, wide)
        assertEquals(6, vrDefault)
        assertTrue(medium < wide)
        assertTrue(wide <= vrDefault)
    }

    @Test
    fun `ultra wide widths clamp to maxColumns`() {
        assertEquals(6, adaptiveGridColumns(availableWidth = 2000.dp))
    }
}
