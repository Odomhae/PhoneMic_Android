package com.odom.phoneMicc.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeSearchTest {

    @Test
    fun appendsKaraokeKeyword() {
        assertEquals("밤양갱 노래방", karaokeQuery("밤양갱"))
    }

    @Test
    fun trimsAndCollapsesSpaces() {
        assertEquals("아이유 좋은날 노래방", karaokeQuery("  아이유   좋은날  "))
    }

    @Test
    fun doesNotDuplicateKeyword() {
        assertEquals("좋은날 노래방 TJ", karaokeQuery("좋은날 노래방 TJ"))
        assertEquals("좋은날 karaoke", karaokeQuery("좋은날 karaoke"))
    }

    @Test
    fun blank_searchesKaraokeOnly() {
        assertEquals("노래방", karaokeQuery("   "))
    }

    @Test
    fun limitsLength() {
        val long = "가".repeat(500)
        assertEquals(100 + " 노래방".length, karaokeQuery(long).length)
    }
}
