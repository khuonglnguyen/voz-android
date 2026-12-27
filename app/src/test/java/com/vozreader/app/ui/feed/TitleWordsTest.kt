package com.vozreader.app.ui.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class TitleWordsTest {
    @Test
    fun tachTuBoDauCauHaiDau() {
        assertEquals(
            listOf("Xe", "Bán", "RTX-4090", "giá", "10tr"),
            titleWords("[Xe] Bán  RTX-4090, giá 10tr - giá!!!"),
        )
        assertEquals(emptyList<String>(), titleWords(" ... "))
    }
}
