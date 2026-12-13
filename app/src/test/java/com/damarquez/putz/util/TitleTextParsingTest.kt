package com.damarquez.putz.util

import com.damarquez.putz.util.MetadataUtils.ParseIssue
import com.damarquez.putz.util.MetadataUtils.ParsedName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The send-to-Calibre file-name parser, "re-derive title/author" and "fix title" buttons. */
class TitleTextParsingTest {
    private fun parse(fileName: String) = MetadataUtils.extractMetadata(fileName)

    // --- file-name parsing --------------------------------------------------------------------

    @Test
    fun `spaced dash is trusted without review`() {
        assertEquals(ParsedName("The Stand", "Stephen King"), parse("Stephen King - The Stand (epub).epub"))
        // A hyphen elsewhere doesn't matter once there's a real " - " separator.
        assertEquals(ParsedName("Spider-Man Tales", "Stan Lee"), parse("Stan Lee - Spider-Man Tales (epub).epub"))
    }

    @Test
    fun `format tag in parens is never taken as the author`() {
        // The recurring bug: "(epub)" ended up as the author whenever the dash had no spaces.
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parse("Stephen King-The Stand (epub).epub"))
        assertEquals(ParsedName("The Stand", "", ParseIssue.NO_AUTHOR), parse("The Stand (epub).epub"))
        assertEquals(ParsedName("The Stand", "", ParseIssue.NO_AUTHOR), parse("The Stand (retail) (EPUB).epub"))
    }

    @Test
    fun `dash with a space on one side splits but needs review`() {
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parse("Stephen King -The Stand (epub).epub"))
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parse("Stephen King- The Stand (epub).epub"))
        // en-dash without spaces is normalized to a plain hyphen first
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parse("Stephen King–The Stand.epub"))
    }

    @Test
    fun `several bare hyphens are too ambiguous to split`() {
        assertEquals(
            ParsedName("Jean-Paul Sartre-Nausea", "", ParseIssue.NO_AUTHOR),
            parse("Jean-Paul Sartre-Nausea (epub).epub"),
        )
        // ...but a one-sided dash still wins over hyphenated words.
        assertEquals(
            ParsedName("Nausea", "Jean-Paul Sartre", ParseIssue.UNSPACED_DASH),
            parse("Jean-Paul Sartre -Nausea (epub).epub"),
        )
    }

    @Test
    fun `by and parens authors need review`() {
        assertEquals(ParsedName("Some Title", "Someone", ParseIssue.BY_AUTHOR), parse("Some Title by Someone (epub).epub"))
        assertEquals(ParsedName("The Hobbit", "J.R.R. Tolkien", ParseIssue.PAREN_AUTHOR), parse("The Hobbit (J.R.R. Tolkien) (epub).epub"))
    }

    @Test
    fun `parens with digits are a series or edition, not an author`() {
        assertEquals(ParsedName("Dune (Book 1)", "", ParseIssue.NO_AUTHOR), parse("Dune (Book 1) (epub).epub"))
        assertEquals(ParsedName("Dune (1965)", "", ParseIssue.NO_AUTHOR), parse("Dune (1965).epub"))
    }

    @Test
    fun `broken or dotted authors need review even after a spaced dash`() {
        assertEquals(ParsedName("Some Title", "Name (", ParseIssue.AUTHOR_ODD_CHARS), parse("Name ( - Some Title.epub"))
        assertEquals(ParsedName("Some Title", "Name 2019", ParseIssue.AUTHOR_ODD_CHARS), parse("Name 2019 - Some Title.epub"))
        assertEquals(ParsedName("Some Title", "A. B. Author", ParseIssue.AUTHOR_PERIODS), parse("A. B. Author - Some Title.epub"))
        assertEquals(ParsedName("Some Title", "A. B. Author", ParseIssue.AUTHOR_PERIODS), parseAuthorLast("Some Title - A. B. Author.epub"))
        // Real-name punctuation stays clean.
        assertEquals(ParsedName("Some Title", "Jean-Paul O'Brien & Zoë Smith"), parse("Jean-Paul O'Brien & Zoë Smith - Some Title.epub"))
        assertEquals(ParsedName("Some Title", "Ann Lee, Bob Ray"), parse("Ann Lee, Bob Ray - Some Title.epub"))
        // A pattern's own flag wins; the entry is on review either way.
        assertEquals(ParseIssue.UNSPACED_DASH, parse("A. Author-Some Title.epub").issue)
    }

    @Test
    fun `flagged authors sort to the top with the other flagged rows`() {
        val parsed = parse("A. B. Author - Some Title.epub")
        assertEquals(ParseIssue.AUTHOR_PERIODS, parsed.pendingReview(parsed.title, parsed.author))
        assertNull(parsed.pendingReview(parsed.title, "A B Author"))
    }

    @Test
    fun `kindle asin names may leave the author blank`() {
        val parsed = parse("B0GQ6VJ43X_EBOK.kfx-zip")
        assertNull(parsed.issue)
        assertEquals("", parsed.author)
        assertFalse(parsed.authorMissing(parsed.title, parsed.author))
        // ...until a real title is typed: then the author is needed too.
        assertTrue(parsed.authorMissing("Os imortais", ""))
    }

    @Test
    fun `flags clear once either field is edited`() {
        val parsed = parse("Stephen King-The Stand.epub")
        assertEquals(ParseIssue.UNSPACED_DASH, parsed.pendingReview(parsed.title, parsed.author))
        assertNull(parsed.pendingReview("The Stand", "Stephen  King"))
        assertNull(parsed.pendingReview("The Stand: Uncut", parsed.author))

        val noAuthor = parse("The Stand (epub).epub")
        assertTrue(noAuthor.authorMissing(noAuthor.title, ""))
        assertFalse(noAuthor.authorMissing(noAuthor.title, "Stephen King"))
        assertNull(noAuthor.pendingReview(noAuthor.title, "")) // reported via authorMissing instead
    }

    // --- author after the last dash ("Title - Author" naming) ---------------------------------

    private fun parseAuthorLast(fileName: String) = MetadataUtils.extractMetadata(fileName, authorLast = true)

    @Test
    fun `author last takes the author from after the last spaced dash`() {
        assertEquals(
            ParsedName("My Bookname - Book Series 1", "John Doe"),
            parseAuthorLast("My Bookname - Book Series 1 - John Doe (epub).epub"),
        )
        assertEquals(ParsedName("The Stand", "Stephen King"), parseAuthorLast("The Stand - Stephen King.epub"))
        assertEquals(ParsedName("Spider-Man Tales", "Stan Lee"), parseAuthorLast("Spider-Man Tales - Stan Lee (epub).epub"))
    }

    @Test
    fun `author last applies the same review rules to unspaced dashes`() {
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parseAuthorLast("The Stand-Stephen King (epub).epub"))
        assertEquals(ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH), parseAuthorLast("The Stand -Stephen King.epub"))
        // Last one-sided dash wins.
        assertEquals(
            ParsedName("Dune- Book 1", "Frank Herbert", ParseIssue.UNSPACED_DASH),
            parseAuthorLast("Dune- Book 1 -Frank Herbert.epub"),
        )
        assertEquals(ParsedName("Jean-Paul-Nausea", "", ParseIssue.NO_AUTHOR), parseAuthorLast("Jean-Paul-Nausea.epub"))
    }

    @Test
    fun `author last leaves by, parens and no-author rules unchanged`() {
        assertEquals(ParsedName("Some Title", "Someone", ParseIssue.BY_AUTHOR), parseAuthorLast("Some Title by Someone (epub).epub"))
        assertEquals(ParsedName("The Hobbit", "J.R.R. Tolkien", ParseIssue.PAREN_AUTHOR), parseAuthorLast("The Hobbit (J.R.R. Tolkien).epub"))
        assertEquals(ParsedName("The Stand", "", ParseIssue.NO_AUTHOR), parseAuthorLast("The Stand (epub).epub"))
        assertEquals(
            ParsedName("Dune Vol. 2", "Frank Herbert"),
            MetadataUtils.extractMetadataFromTitleText("Dune Vol. 2 - Frank Herbert", authorLast = true),
        )
    }

    // --- re-derive from the Title field -------------------------------------------------------

    @Test
    fun `re-derive keeps periods that a file name parse would treat as an extension`() {
        assertEquals(
            ParsedName("The Hobbit", "Tolkien, J.R.R.", ParseIssue.AUTHOR_PERIODS),
            MetadataUtils.extractMetadataFromTitleText("Tolkien, J.R.R. - The Hobbit"),
        )
        assertEquals(ParsedName("Dune Vol. 2", "Frank Herbert"), MetadataUtils.extractMetadataFromTitleText("Frank Herbert - Dune Vol. 2"))
    }

    @Test
    fun `re-derive applies the same rules as the file name parse`() {
        val fromFile = parse("Author Name – [Series 01] Some Title (retail).epub")
        assertEquals(fromFile, MetadataUtils.extractMetadataFromTitleText("Author Name – [Series 01] Some Title (retail)"))
        assertEquals(ParsedName("Series 01 - Some Title", "Author Name"), fromFile)
        assertEquals(
            ParsedName("The Stand", "Stephen King", ParseIssue.UNSPACED_DASH),
            MetadataUtils.extractMetadataFromTitleText("Stephen King -The Stand (epub)"),
        )
    }

    @Test
    fun `re-derive returns null when nothing splits, so fields stay untouched`() {
        assertNull(MetadataUtils.extractMetadataFromTitleText("The Hobbit"))
        assertNull(MetadataUtils.extractMetadataFromTitleText("Dune Vol. 2"))
        assertNull(MetadataUtils.extractMetadataFromTitleText("The Stand (epub)"))
    }

    // --- fix title ----------------------------------------------------------------------------

    @Test
    fun `fix title keeps deliberate casing`() {
        assertEquals("NASA and the WWII Program", MetadataUtils.fixTitleCapitalization("NASA and the WWII program"))
        assertEquals("Rocky II", MetadataUtils.fixTitleCapitalization("rocky II"))
        assertEquals("The McCarthy Era", MetadataUtils.fixTitleCapitalization("the McCarthy era"))
        assertEquals("My iPhone Book", MetadataUtils.fixTitleCapitalization("my iPhone book"))
        assertEquals("The O'Brien File", MetadataUtils.fixTitleCapitalization("the O'Brien file"))
    }

    @Test
    fun `fix title still re-cases ordinary words`() {
        assertEquals("The Lord of the Rings", MetadataUtils.fixTitleCapitalization("The Lord Of The Rings"))
        assertEquals("The Lord of the Rings", MetadataUtils.fixTitleCapitalization("the_lord_of_the_rings (epub)"))
        // A minor word right after a standalone "-" starts a clause, so it's capitalised.
        assertEquals("A Tale - Of Two Cities", MetadataUtils.fixTitleCapitalization("a tale - of two cities"))
    }

    @Test
    fun `fix title re-cases an all-caps title`() {
        assertEquals("The Hobbit", MetadataUtils.fixTitleCapitalization("THE HOBBIT"))
        assertEquals("War and Peace", MetadataUtils.fixTitleCapitalization("WAR AND PEACE"))
    }
}
