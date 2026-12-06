package com.ningshingche.app.portal

import com.ningshingche.app.data.portal.SearchQuery
import org.junit.Assert.*
import org.junit.Test

class MusicSearchQueryTest {
    @Test fun `song search uses song fields and Bengali terms`() {
        val filter = SearchQuery.music("বাংলা গান")!!
        assertEquals("and", filter.parameter)
        assertTrue(filter.value.contains("title.ilike."))
        assertTrue(filter.value.contains("artist.ilike."))
        assertTrue(filter.value.contains("lyrics.ilike."))
        assertFalse(filter.value.contains("author_name"))
        assertTrue(filter.value.contains("বাংলা"))
        assertTrue(filter.value.contains("গান"))
        assertNull(SearchQuery.music("  "))
    }

    @Test fun `fallback does not reference missing lyrics column`() {
        val filter = SearchQuery.music("song", includeLyrics = false)!!
        assertEquals("or", filter.parameter)
        assertFalse(filter.value.contains("lyrics"))
    }

    @Test fun `quoted punctuation cannot add filter conditions`() {
        val filter = SearchQuery.music("x\"),artist.eq.secret")!!
        assertTrue(filter.value.contains("\\\""))
        assertTrue(SearchQuery.encode(filter.value).contains("%22"))
    }
}
