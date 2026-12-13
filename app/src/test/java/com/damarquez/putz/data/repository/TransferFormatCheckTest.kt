package com.damarquez.putz.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferFormatCheckTest {
    private fun single(fileName: String) = CalibreBatchItem(type = "SINGLE", putio_file_id = 1, fileName = fileName)
    private fun present(fileName: String, library: Set<String>, warnings: String? = null) =
        TransferFormatCheck.formatsPresent(listOf(single(fileName)), warnings, library)

    @Test
    fun `rar is satisfied by the zip the daemon repacked it as`() {
        assertTrue(present("Anne Perry - Ashworth Hall (html).rar", setOf("EPUB", "MOBI", "ZIP")))
        // kept as-is when the book already had a ZIP or extraction failed
        assertTrue(present("Anne Perry - Ashworth Hall (html).rar", setOf("RAR")))
        assertFalse(present("Anne Perry - Ashworth Hall (html).rar", setOf("EPUB")))
    }

    @Test
    fun `relabeled item is satisfied by the format it was stored as`() {
        val name = "Ann M Martin - Karen's Plane Trip (doc).doc"
        val warning = "'$name' is really RTF, not DOC; it was added as RTF"
        assertTrue(present(name, setOf("RTF"), warning))
        assertFalse(present(name, setOf("RTF")))
        // a warning about a different file doesn't count
        assertFalse(present(name, setOf("RTF"), "'Other.doc' is really RTF, not DOC; it was added as RTF"))
        // among other warnings
        assertTrue(present(name, setOf("RTF"), "Cover not found\n$warning"))
    }

    @Test
    fun `plain formats still require the exact format`() {
        assertTrue(present("Book.epub", setOf("EPUB")))
        assertFalse(present("Book.epub", setOf("MOBI")))
        assertTrue(present("Book.htm", setOf("ZIP")))
    }
}
