package com.damarquez.putz.data.repository

/** Decides whether a completed ADD_BOOK_BATCH-style transfer's formats are in the library copy. */
internal object TransferFormatCheck {

    // CONTRACT: mislabeled-file relabel — the daemon adds a mislabeled item under its real format
    // and says so only in a response warning (CONTRACTS.md §6 "Mislabeled-file relabel"):
    //   '<fileName>' is really RTF, not DOC; it was added as RTF
    // The file name can itself contain apostrophes, hence the greedy match up to "' is really".
    private val RELABEL_WARNING = Regex("""^'(.*)' is really [^,]+, not [^;]+; it was added as (\S+)$""")

    /** True when every item's expected format (or one of its accepted substitutes) is present. */
    fun formatsPresent(items: List<CalibreBatchItem>, warnings: String?, libraryFormats: Set<String>): Boolean =
        expectedFormats(items, warnings).all { alternatives -> alternatives.any { it in libraryFormats } }

    /** One entry per format the batch must have produced; each entry lists the library formats
     *  that count as that one being present. */
    fun expectedFormats(items: List<CalibreBatchItem>, warnings: String?): Set<Set<String>> {
        val relabeledTo = relabels(warnings)
        return items.mapNotNull { item ->
            when (item.type) {
                "PACK" -> setOf("M4B")
                // Archives can produce any set of formats; just verify the book exists
                "ARCHIVE", "ARCHIVE_ENTRY" -> null
                else -> {
                    val ext = item.fileName.substringAfterLast('.', "").uppercase()
                    // Daemon converts PRC to EPUB; Calibre auto-zips HTML/HTM on import;
                    // the daemon packages a KFX-ZIP as KFX (CONTRACTS.md §6 "KFX books");
                    // the daemon repacks a RAR as ZIP, but keeps the RAR when the book already
                    // had a ZIP or the archive couldn't be extracted (CONTRACTS.md §6 "RAR
                    // auto-repack") — so either one counts.
                    val expected = when {
                        ext == "PRC" -> setOf("EPUB")
                        ext == "HTML" || ext == "HTM" -> setOf("ZIP")
                        ext == "KFX-ZIP" -> setOf("KFX")
                        ext == "RAR" -> setOf("RAR", "ZIP")
                        ext.isNotEmpty() && ext.length <= 5 && !ext.contains(' ') -> setOf(ext)
                        else -> null
                    }
                    val relabel = relabeledTo[item.fileName]
                    if (expected != null && relabel != null) expected + relabel else expected
                }
            }
        }.toSet()
    }

    /** File name → format it was actually stored as, from the daemon's relabel warnings. */
    private fun relabels(warnings: String?): Map<String, String> =
        warnings?.lineSequence()
            ?.mapNotNull { RELABEL_WARNING.find(it.trim()) }
            ?.associate { it.groupValues[1] to it.groupValues[2].uppercase() }
            .orEmpty()
}
