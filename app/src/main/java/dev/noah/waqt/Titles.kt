package dev.noah.waqt

/**
 * Chapter titles as they arrive from the source texts are raw data: "CHAPTER II.
 * The Mail", "Book the First--Recalled to Life". The book screen already shows a
 * number in its own column, so the title itself should read as a name, not as a
 * database row.
 *
 * The rules: drop a leading "Chapter N" (the number is already there), turn a
 * double hyphen into a colon, and stop shouting when the source has no lowercase
 * letters at all. If nothing is left, fall back to the number.
 */
object Titles {

    private val chapterPrefix =
        Regex("(?i)^chapter\\s+([ivxlcdm]+|\\d+)\\s*[.:)\\-—]*\\s*")
    private val bookPrefix =
        Regex("(?i)^book\\s+the\\s+(\\w+)\\s*[:.\\-—]*\\s*")
    private val dashes = Regex("\\s*-{2,}\\s*")
    private val spaces = Regex("\\s+")

    fun clean(raw: String, n: Int): String {
        var t = raw.trim().replace(dashes, ": ").replace(spaces, " ").trim()
        t = t.replace(chapterPrefix, "").trim()
        t = t.replace(bookPrefix) { m ->
            "Book the " + m.groupValues[1].lowercase().replaceFirstChar { it.uppercase() } + ": "
        }
        t = t.trim().trimEnd(':', '-', '—', '.', ',').trim()
        if (t.isEmpty()) return "Chapter $n"
        if (t.none { it.isLowerCase() }) {
            t = t.lowercase().split(" ").joinToString(" ") { w ->
                if (w.isEmpty()) w else w.replaceFirstChar { it.uppercase() }
            }
        }
        return t
    }
}
