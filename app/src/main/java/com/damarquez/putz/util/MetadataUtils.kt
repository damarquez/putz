package com.damarquez.putz.util

// CONTRACT: stub convention, Putz file state — all isX(fileName) callers must pass file.displayName, not file.name
object MetadataUtils {
    private val EBOOK_EXTENSIONS = setOf("epub", "mobi", "pdf", "azw3", "azw", "fb2", "cbz", "cbr", "rar", "zip", "7z", "prc", "rtf", "doc", "docx", "odt", "txt", "htm", "html", "djvu", "chm", "kfx", "kfx-zip")
    private val ARCHIVE_EXTENSIONS = setOf("rar", "zip", "7z")
    private val AUDIO_EXTENSIONS = setOf("mp3", "m4b", "m4a", "flac")
    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "tiff", "tif", "heic", "heif")
    private val MULTI_TRACK_AUDIO_EXTENSIONS = setOf("mp3", "m4a", "m4b", "flac")
    private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "avi", "mov", "wmv", "m4v", "ts", "webm", "flv", "mpg", "mpeg", "divx")
    private val PLEXAMP_AUDIO_EXTENSIONS = setOf("mp3", "m4a", "m4b", "flac", "aac", "wav", "ogg", "opus", "wma", "ape", "alac", "aiff", "dsf")
    // CONTRACT: CONVERT_FORMAT / ADD_BOOK_BATCH "to PDF" — mirrors calibreAnywhere's
    // ConversionRules.kt "-> PDF" source formats. Keep the two lists in sync.
    private val PDF_CONVERTIBLE_EXTENSIONS = setOf("epub", "mobi", "azw3", "cbz", "cbr", "txt", "txtz", "html", "htm", "htmlz", "docx", "rtf", "odt", "zip", "chm", "pdb", "lit")
    // CONTRACT: TEXT_PDF_PACK — the "text document" subset of PDF_CONVERTIBLE_EXTENSIONS (excludes
    // epub/mobi/azw3/cbz/cbr/zip, which are ebook/comic containers with their own Join family).
    private val JOINABLE_TEXT_EXTENSIONS = setOf("rtf", "txt", "txtz", "html", "htm", "htmlz", "docx", "odt")

    /** Extra single-word junk tags (beyond format/extension names) to strip from parsed titles. Extend as needed. */
    private val JUNK_PAREN_WORDS = setOf("retail")

    /** Minor words kept lowercase in title-casing, unless they're the first or last word. */
    private val TITLE_CASE_MINOR_WORDS = setOf(
        "a", "an", "the", "and", "but", "or", "nor", "for", "on", "in", "to",
        "of", "at", "with", "without", "either",
    )

    private fun cleanStubSuffix(fileName: String): String {
        return fileName.removeSuffix(".sk_synced").removeSuffix(".sk_sync")
    }

    /** Strips parenthetical groups that are just a format/extension tag (e.g. "(epub)") or a known
     * junk word (e.g. "(retail)"). Shared by the automatic title parser and the manual "fix title" button. */
    private fun stripJunkParens(title: String): String {
        val junkTokens = EBOOK_EXTENSIONS + PLEXAMP_AUDIO_EXTENSIONS + JUNK_PAREN_WORDS
        return Regex("""\(\s*([A-Za-z0-9]+)\s*\)""").replace(title) { match ->
            if (match.groupValues[1].lowercase() in junkTokens) "" else match.value
        }
    }

    /** Cleans one side of a dash-split filename (either the title or author half — see
     * extractMetadata): strips junk parens, inserts a " - " after a closing bracket tag when
     * one isn't already there and real content follows it (e.g. "[Series NN] Title" ->
     * "[Series NN] - Title", but "[Series NN]" alone stays "[Series NN]"), removes the brackets
     * themselves, collapses whitespace, and trims stray leading/trailing dashes a split can leave
     * behind. */
    private fun cleanParsedPart(raw: String): String {
        val junkStripped = stripJunkParens(raw)
        val withSeparators = Regex("""]\s*""").replace(junkStripped) { match ->
            val rest = junkStripped.substring(match.range.last + 1)
            if (rest.isBlank() || rest.trimStart().startsWith("-")) match.value else "] - "
        }
        return withSeparators
            .replace("[", "")
            .replace("]", "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replace(Regex("^-+\\s*"), "")
            .replace(Regex("\\s*-+$"), "")
            .trim()
    }

    /** Strips `.sk_synced[.id]` / `.sk_sync` suffixes from a raw file name for display. */
    fun stripStubExtension(fileName: String): String =
        if (".sk_synced" in fileName) fileName.substringBefore(".sk_synced")
        else fileName.removeSuffix(".sk_sync")

    fun <T> sortByName(files: List<T>, caseSensitive: Boolean, name: (T) -> String): List<T> =
        if (caseSensitive) files.sortedBy(name) else files.sortedBy { name(it).lowercase() }

    /**
     * Collapses the leading portion of [name] shared with [previousName] into "..." when that
     * shared prefix is longer than 5 characters, so long near-duplicate filenames in a reordered
     * list stay legible. Returns [name] unchanged when there's no previous item or the shared
     * prefix is too short to bother collapsing.
     */
    fun collapsePrefix(name: String, previousName: String?): String {
        if (previousName == null) return name
        val sharedLength = name.commonPrefixWith(previousName).length
        return if (sharedLength > 5) "..." + name.substring(sharedLength) else name
    }

    /**
     * Length of the leading portion of [name] that will be collapsed to "..." on [nextName]
     * (the row below it), or 0 if [nextName] won't collapse against [name]. Used to underline
     * the part of an uncollapsed name that the next row's "..." stands in for.
     */
    fun collapsedPrefixLength(name: String, nextName: String?): Int {
        if (nextName == null) return 0
        val sharedLength = name.commonPrefixWith(nextName).length
        return if (sharedLength > 5) sharedLength else 0
    }

    fun isImage(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in IMAGE_EXTENSIONS
    }

    fun isArchive(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in ARCHIVE_EXTENSIONS
    }

    /** True for CBR/CBZ comic archives that can be unpacked into a chaptered PDF/CBZ. */
    fun isComicArchive(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "cbr" || ext == "cbz"
    }

    fun isEbook(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in EBOOK_EXTENSIONS || ext in AUDIO_EXTENSIONS
    }

    /** True for formats that can be combined into an M4B pack. */
    fun isMultiTrackAudio(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in MULTI_TRACK_AUDIO_EXTENSIONS
    }

    /** True for PDF files that can be joined into a single PDF. */
    fun isPdf(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "pdf"
    }

    /** True for EPUB files that can be joined into a single EPUB. */
    fun isEpub(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "epub"
    }

    fun isMobi(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "mobi"
    }

    fun isTxt(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "txt" || ext == "json" || ext == "opf"
    }

    /** True for source formats the daemon's ebook-convert wrapper can turn into a PDF
     *  (see ADD_BOOK_BATCH "convert_to_pdf" handling in _process_single_item). */
    fun canConvertToPdf(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in PDF_CONVERTIBLE_EXTENSIONS
    }

    fun isHtml(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "htm" || ext == "html"
    }

    /** AZW3 (Kindle KF8) — same PalmDB/PalmDOC text records as legacy MOBI, just with a KF8 layout system on top. */
    fun isAzw3(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "azw3"
    }

    /** AZW — pre-KF8 Kindle format; identical Mobipocket PalmDB container to .mobi, just renamed by Amazon. */
    fun isAzw(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "azw"
    }

    fun isRtf(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "rtf"
    }

    /** True for text-document formats (RTF/TXT/HTML/DOCX/ODT) that can be mixed together and
     * joined into a single PDF (see TEXT_PDF_PACK in the merge framework). */
    fun isJoinableText(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in JOINABLE_TEXT_EXTENSIONS
    }

    fun isDocx(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "docx"
    }

    fun isDoc(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext == "doc"
    }

    fun isVideo(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in VIDEO_EXTENSIONS
    }

    fun isAudio(fileName: String): Boolean {
        val ext = cleanStubSuffix(fileName).substringAfterLast('.', "").lowercase()
        return ext in PLEXAMP_AUDIO_EXTENSIONS
    }

    /** Parse movie title and year from a video filename (e.g. "The.Matrix.1999.mkv" → "The Matrix", "1999"). */
    fun parseMovieTitleAndYear(fileName: String): Pair<String, String> {
        val nameWithoutExt = cleanStubSuffix(fileName).substringBeforeLast('.')
        val cleaned = nameWithoutExt.replace('.', ' ').replace('_', ' ').trim()
        val yearMatch = Regex("""\b(19|20)\d{2}\b""").find(cleaned)
        return if (yearMatch != null) {
            val title = cleaned.substring(0, yearMatch.range.first).trim()
            Pair(title.ifBlank { cleaned }, yearMatch.value)
        } else {
            Pair(cleaned, "")
        }
    }

    // CONTRACT: ASIN-named books (sidekick CONTRACTS.md §6 "KFX books") — mirrors the daemon's
    // _ASIN_STEM_RE / _title_is_asin_placeholder: a file named <ASIN>_EBOK.<ext> whose title is
    // still just that ASIN gets its real title/author from the file itself, daemon-side.
    private val ASIN_STEM_REGEX = Regex("^(B[0-9A-Z]{9})(?:_[A-Z]{4})?$", RegexOption.IGNORE_CASE)

    /** The Amazon ASIN a Kindle-archive file is named after (B0GQ6VJ43X_EBOK.kfx-zip), or null. */
    fun kindleAsin(fileName: String): String? =
        ASIN_STEM_REGEX.matchEntire(cleanStubSuffix(fileName).substringBeforeLast('.'))?.groupValues?.get(1)

    /** True for Amazon's free-sample archive (<ASIN>_EBSP.*), which the daemon refuses
     *  (mirrors its _KINDLE_SAMPLE_RE). */
    fun isKindleSample(fileName: String): Boolean =
        kindleAsin(fileName) != null &&
            cleanStubSuffix(fileName).substringBeforeLast('.').endsWith("_EBSP", ignoreCase = true)

    /** True when [title] carries nothing beyond [asin] — the daemon then reads the file's own title. */
    fun titleIsAsinPlaceholder(title: String, asin: String): Boolean {
        val letters = title.uppercase().replace(Regex("[^0-9A-Z]"), "")
        return letters.replace(asin.uppercase(), "") in setOf("", "EBOK")
    }

    /** Why a parsed title/author needs the user's attention on the send-to-Calibre sheets. */
    enum class ParseIssue(val message: String) {
        /** No pattern matched — the author is left blank and the entry can't be sent until filled in. */
        NO_AUTHOR("Author not found in the file name"),
        /** Split at a dash with a space missing on one or both sides — could be a hyphenated word. */
        UNSPACED_DASH("Split at a dash without spaces — check title and author"),
        /** Author taken from "Title by Author" — "by" can be part of the title. */
        BY_AUTHOR("Author taken from \"by …\" — check it"),
        /** Author taken from trailing parentheses — they often hold a series or edition instead. */
        PAREN_AUTHOR("Author taken from the parentheses — check it"),
        /** Author has periods ("A. B. Name") — the library usually spells them without. */
        AUTHOR_PERIODS("Author has periods — the library usually omits them, check it"),
        /** Author has characters a name shouldn't ("Name (", digits, symbols) — likely a bad split. */
        AUTHOR_ODD_CHARS("Author has unusual characters — probably parsed wrong, check it"),
    }

    /**
     * A title/author split plus how much to trust it. Destructures as `(title, author)`.
     * [asin] is set for Kindle-archive file names, whose author may stay blank (the daemon reads
     * title and author from the book itself while the title is still the ASIN placeholder).
     */
    data class ParsedName(
        val title: String,
        val author: String,
        val issue: ParseIssue? = null,
        val asin: String? = null,
    ) {
        /** True when [author] is blank and must be filled in before sending. */
        fun authorMissing(title: String, author: String): Boolean =
            author.isBlank() && !(asin != null && titleIsAsinPlaceholder(title, asin))

        /** The review flag still standing for these field values — gone once either field is edited
         *  away from what the parser produced. NO_AUTHOR is reported by [authorMissing] instead. */
        fun pendingReview(title: String, author: String): ParseIssue? =
            issue?.takeIf { it != ParseIssue.NO_AUTHOR && title == this.title && author == this.author }
    }

    /**
     * [authorLast] flips the dash rules for "Title - Author" naming: the author is taken from
     * after the LAST dash instead of before the first (see [parseName]).
     */
    fun extractMetadata(fileName: String, authorLast: Boolean = false): ParsedName {
        val stem = cleanStubSuffix(fileName).substringBeforeLast('.')
        val asin = kindleAsin(fileName)
        val parsed = parseName(stem, authorLast)
        // An ASIN-named Kindle file never has an author in its name; the daemon reads it from the book.
        return if (asin != null && parsed.issue == ParseIssue.NO_AUTHOR) parsed.copy(issue = null, asin = asin)
        else parsed.copy(asin = asin)
    }

    /**
     * Re-runs the [extractMetadata] title/author split on text typed into a Title field — the
     * "re-derive" buttons on the send-to-Calibre sheets. Unlike [extractMetadata] it doesn't treat
     * the text as a file name: no extension or stub suffix is stripped, so a period inside the text
     * ("Tolkien, J.R.R. - The Hobbit", "Dune Vol. 2") survives. Returns null when no title/author
     * pattern matches, so callers leave both fields as they are instead of blanking the author.
     */
    fun extractMetadataFromTitleText(text: String, authorLast: Boolean = false): ParsedName? =
        parseName(text.trim(), authorLast).takeIf { it.issue != ParseIssue.NO_AUTHOR }

    /** Some release naming conventions mix dash characters (e.g. an en-dash after the author but
     * a plain hyphen before the title) or slip in a non-breaking/unicode space next to just one
     * separator. Normalize both to plain "-" and " " first, or splitting on literal " - " only
     * catches some separators and misparses author/title (author swallows the series tag, title
     * loses it). */
    private fun normalizeSeparators(name: String): String = name
        .replace(Regex("[‐-―−]"), "-")
        .replace(Regex("[\\u00A0\\u2000-\\u200A\\u202F\\u205F\\u3000]"), " ")

    /** "X -Y" / "X- Y": a dash with a space on one side only. */
    private val ONE_SIDED_DASH = Regex("""(?<=\S) -(?=\S)|(?<=\S)- (?=\S)""")
    /** "X-Y": a dash with no space on either side (also matches every hyphenated word). */
    private val BARE_DASH = Regex("""(?<=\S)-(?=\S)""")
    /** Parens holding a digit are a series number, year or edition, never an author. */
    private val TRAILING_PARENS = Regex("""^(.*?)\s*\(([^()\d]+)\)$""")

    /**
     * The title/author patterns shared by [extractMetadata] and [extractMetadataFromTitleText],
     * tried in order:
     *  1. "Author - Title" — the only split trusted without review.
     *  2. A dash missing a space ("Author -Title", "Author-Title"), only when there's no " - " at
     *     all. Prefers a one-sided dash; a fully bare one only when it's the name's only hyphen,
     *     since "Jean-Paul Sartre-Nausea" can't be told apart from a separator.
     *  3. "Title by Author".
     *  4. "Title (Author)", when the parens hold no digits.
     *  5. Nothing matched: whole name as title, blank author, flagged [ParseIssue.NO_AUTHOR].
     * Format/junk tags like "(epub)" are removed first, so they can never be taken as the author —
     * a name whose only parens are "(epub)" falls through to the dash rules or to NO_AUTHOR.
     *
     * [authorLast] mirrors rules 1 and 2 for "Title - Author" naming: the author is what follows
     * the LAST " - " (or the last one-sided dash), and everything before it is the title, e.g.
     * "My Book - Series 1 - John Doe (epub)" → title "My Book - Series 1", author "John Doe".
     * Rules 3–5 already read the author from the end, so they're unchanged.
     */
    private fun parseName(rawName: String, authorLast: Boolean = false): ParsedName =
        flagSuspiciousAuthor(splitName(rawName, authorLast))

    /** Letters (incl. accents), spaces, and the punctuation real names use: hyphen, apostrophes,
     *  and the "," / "&" multi-author separators. Anything else in an author is suspicious. */
    private val PLAUSIBLE_AUTHOR_CHARS = Regex("""[\p{L}\p{M}\s\-'’,&]*""")

    /**
     * Flags an author that a pattern produced but that doesn't look like a clean name: periods
     * (initials — the library mostly stores them without) or anything outside
     * [PLAUSIBLE_AUTHOR_CHARS], like the stray "(" a bad split leaves behind. Applies to every
     * pattern, including the otherwise-trusted " - " split; a parse already flagged keeps its
     * own issue (it's on review either way).
     */
    private fun flagSuspiciousAuthor(parsed: ParsedName): ParsedName {
        val author = parsed.author
        if (parsed.issue != null || author.isBlank()) return parsed
        val issue = when {
            PLAUSIBLE_AUTHOR_CHARS.matches(author) -> return parsed
            PLAUSIBLE_AUTHOR_CHARS.matches(author.replace(".", "")) -> ParseIssue.AUTHOR_PERIODS
            else -> ParseIssue.AUTHOR_ODD_CHARS
        }
        return parsed.copy(issue = issue)
    }

    private fun splitName(rawName: String, authorLast: Boolean): ParsedName {
        val name =stripJunkParens(normalizeSeparators(rawName)).replace(Regex("\\s+"), " ").trim()

        // Pattern: Author - Title (either side may itself contain " - " separated parts or a
        // "[Series NN]" tag — title and author are frequently flipped between release naming
        // conventions, so both sides get the same junk-paren/bracket/dash cleanup rather than
        // only the half currently guessed to be the title).
        val dashParts = name.split(" - ")
        if (dashParts.size >= 2) {
            return if (authorLast) {
                val rawTitle = dashParts.dropLast(1).joinToString(" - ") { it.trim() }
                ParsedName(cleanParsedPart(rawTitle), cleanParsedPart(dashParts.last()))
            } else {
                val rawTitle = dashParts.drop(1).joinToString(" - ") { it.trim() }
                ParsedName(cleanParsedPart(rawTitle), cleanParsedPart(dashParts[0]))
            }
        }

        val unspacedDash = (if (authorLast) ONE_SIDED_DASH.findAll(name).lastOrNull() else ONE_SIDED_DASH.find(name))
            ?: BARE_DASH.findAll(name).toList().singleOrNull()
        if (unspacedDash != null) {
            val before = cleanParsedPart(name.substring(0, unspacedDash.range.first))
            val after = cleanParsedPart(name.substring(unspacedDash.range.last + 1))
            val author = if (authorLast) after else before
            val title = if (authorLast) before else after
            if (title.isNotEmpty() && author.isNotEmpty()) {
                return ParsedName(title, author, ParseIssue.UNSPACED_DASH)
            }
        }

        val byIndex = name.lastIndexOf(" by ", ignoreCase = true)
        if (byIndex != -1) {
            val title = cleanParsedPart(name.substring(0, byIndex))
            val author = cleanParsedPart(name.substring(byIndex + 4))
            if (title.isNotEmpty() && author.isNotEmpty()) {
                return ParsedName(title, author, ParseIssue.BY_AUTHOR)
            }
        }

        val parens = TRAILING_PARENS.find(name)
        if (parens != null) {
            val title = cleanParsedPart(parens.groupValues[1])
            val author = cleanParsedPart(parens.groupValues[2])
            if (title.isNotEmpty() && author.isNotEmpty()) {
                return ParsedName(title, author, ParseIssue.PAREN_AUTHOR)
            }
        }

        return ParsedName(cleanParsedPart(name).ifEmpty { name }, "", ParseIssue.NO_AUTHOR)
    }

    /**
     * Cleans up a parsed title: strips parenthetical groups that are just a format/extension tag
     * (e.g. "(epub)") or a known junk word (e.g. "(retail)"), then normalizes underscores/whitespace
     * and title-cases each word. Shared by the single-file and batch send-to-Calibre "fix" buttons.
     *
     * Words starting with punctuation (e.g. an opening paren) are capitalized on their first letter,
     * not their first character, since `replaceFirstChar` on "(special)" would only touch the "(".
     * Minor words (a, the, and, ...) stay lowercase unless they're the first or last word of the title,
     * or they immediately follow a "-" standing alone between spaces (treated like a clause break).
     *
     * Words with deliberate casing — an uppercase letter after their first letter, e.g. "NASA",
     * "WWII", "II", "McCarthy", "iPhone", "O'Brien" — are kept exactly as typed. The exception is a
     * title with no lowercase letters at all ("THE HOBBIT"): that's shouting, not acronyms, so
     * every word is re-cased.
     */
    fun fixTitleCapitalization(title: String): String {
        val words = stripJunkParens(title)
            .replace('_', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .split(" ")
            .filter { it.isNotEmpty() }
        val allCaps = words.none { word -> word.any { it.isLowerCase() } }

        return words.mapIndexed { index, word ->
            val lower = word.lowercase()
            val letterIndex = word.indexOfFirst { it.isLetter() }
            val hasDeliberateCasing = letterIndex >= 0 &&
                word.substring(letterIndex + 1).any { it.isUpperCase() }
            if (!allCaps && hasDeliberateCasing) return@mapIndexed word
            val bareWord = if (letterIndex >= 0) lower.substring(letterIndex) else lower
            val afterDash = index > 0 && words[index - 1] == "-"
            val isMinorWord = index != 0 && index != words.lastIndex && !afterDash && bareWord in TITLE_CASE_MINOR_WORDS
            if (isMinorWord || letterIndex < 0) {
                lower
            } else {
                lower.substring(0, letterIndex) + lower[letterIndex].uppercase() + lower.substring(letterIndex + 1)
            }
        }.joinToString(" ")
    }

    /**
     * Normalize a file/folder displayName for use as a web search query.
     * Removes the file extension (if it looks like one: 2-6 ASCII letters), then replaces every
     * run of non-alphanumeric characters with a single space and trims the result.
     *
     * Examples:
     *   "my.file/#2.by.this_author1,author2.epub" → "my file 2 by this author1 author2"
     *   "The.Matrix.1999"                         → "The Matrix 1999"
     *   "My Folder"                               → "My Folder"
     */
    fun webSearchQuery(displayName: String): String {
        val ext = displayName.substringAfterLast('.', "")
        val withoutExt = if (ext.isNotEmpty() && ext.length in 2..6 && ext.all { it.isLetter() }) {
            displayName.substringBeforeLast('.')
        } else {
            displayName
        }
        return withoutExt.replace(Regex("[^A-Za-z0-9]+"), " ").trim()
    }

    fun sanitizeHtml(text: String, htmlText: String? = null): String {
        val source = htmlText ?: text
        val trimmed = source.trim()
        if (trimmed.isEmpty()) return ""
        
        return try {
            // Use fromHtml to strip unwanted tags and styles
            val spanned = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                android.text.Html.fromHtml(trimmed, android.text.Html.FROM_HTML_MODE_LEGACY)
            } else {
                @Suppress("DEPRECATION")
                android.text.Html.fromHtml(trimmed)
            }

            // Convert back to HTML to get the "clean" version
            val cleanHtml = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                android.text.Html.toHtml(spanned, android.text.Html.TO_HTML_PARAGRAPH_LINES_CONSECUTIVE)
            } else {
                @Suppress("DEPRECATION")
                android.text.Html.toHtml(spanned)
            }

            // Cleanup some of the junk toHtml adds (like <html><body>...</body></html>)
            var result = cleanHtml
                .replace("<html>", "")
                .replace("</html>", "")
                .replace("<body>", "")
                .replace("</body>", "")
                .replace("<p dir=\"ltr\">", "<p>")
                .replace(" dir=\"ltr\"", "") // Remove any remaining dir attributes
                .trim()

            // Html.toHtml() encodes non-ASCII characters as numeric entities (e.g. ü → &#252;).
            // Decode them back to their Unicode characters so the text stays readable.
            result = result.replace(Regex("&#(\\d+);")) { mr ->
                mr.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: mr.value
            }

            result
        } catch (e: Exception) {
            // Fallback for non-Android environments or errors
            if (!trimmed.contains("<") || !trimmed.contains(">")) {
                trimmed.replace("\n", "<br/>")
            } else {
                trimmed
            }
        }
    }
}
