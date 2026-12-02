package com.ningshingche.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorJavascriptResultTest {
    @Test fun unicodeEscapedHtmlIsRealHtml() {
        assertEquals("<b>বাংলা</b>", unescapeJsString("\"\\u003Cb>বাংলা\\u003C/b>\""))
    }
    @Test fun quotesNewlinesAndBackslashesArePreserved() {
        assertEquals("<p title=\"x\">a\\b\nline</p>",
            unescapeJsString("\"<p title=\\\"x\\\">a\\\\b\\nline</p>\""))
    }
    @Test fun invalidOrNonStringResultsDoNotReplaceTheDraft() {
        assertNull(unescapeJsString("null"))
        assertNull(unescapeJsString("123"))
        assertNull(unescapeJsString("\"unfinished"))
        assertEquals("", unescapeJsString("\"\""))
    }
}
