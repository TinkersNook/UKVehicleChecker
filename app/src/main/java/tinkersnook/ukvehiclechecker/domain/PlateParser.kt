package tinkersnook.ukvehiclechecker.domain

data class PlateCandidate(val text: String, val score: Int, val corrected: Boolean)

/**
 * Picks likely UK registrations out of text read from a photo. Scores: 5 current style (AB12 CDE), 4 older prefix or suffix
 * style, 3 a current-style plate after fixing look-alike characters by position (8 for B, 0 for O, and so on), 2 a short
 * dateless style, 1 anything else with letters and digits. Low scores are often model badges or other text. Personalised
 * plates usually only reach 1. The look-alike table is my own choice, not from a source.
 */
object PlateParser {
    private val current = Regex("^[A-Z]{2}[0-9]{2}[A-Z]{3}$")
    private val prefix = Regex("^[A-Z][0-9]{1,3}[A-Z]{3}$")
    private val suffix = Regex("^[A-Z]{3}[0-9]{1,3}[A-Z]$")
    private val datelessLettersFirst = Regex("^[A-Z]{1,3}[0-9]{1,4}$")
    private val datelessDigitsFirst = Regex("^[0-9]{1,4}[A-Z]{1,3}$")
    private val separators = Regex("[^A-Z0-9]+")

    private val toLetter = mapOf('0' to 'O', '1' to 'I', '2' to 'Z', '5' to 'S', '6' to 'G', '8' to 'B')
    private val toDigit = mapOf('O' to '0', 'Q' to '0', 'D' to '0', 'I' to '1', 'L' to '1', 'Z' to '2', 'S' to '5', 'G' to '6', 'B' to '8')

    /** Best first. Plates are often read as two groups, so up to three neighbouring tokens are joined. */
    fun candidates(lines: List<String>): List<PlateCandidate> {
        val found = LinkedHashMap<String, PlateCandidate>()
        for (line in lines) {
            val tokens = line.uppercase().split(separators).filter { it.isNotEmpty() }
            for (start in tokens.indices) {
                var joined = ""
                for (end in start until minOf(tokens.size, start + 3)) {
                    joined += tokens[end]
                    if (joined.length > 8) break
                    score(joined)?.let { c ->
                        val old = found[c.text]
                        if (old == null || c.score > old.score) found[c.text] = c
                    }
                }
            }
        }
        return found.values.sortedWith(compareByDescending<PlateCandidate> { it.score }.thenByDescending { it.text.length })
    }

    private fun score(s: String): PlateCandidate? {
        if (s.length < 4 || s.none { it.isDigit() } || s.none { it.isLetter() }) return null
        if (current.matches(s)) return PlateCandidate(s, 5, false)
        if (prefix.matches(s) || suffix.matches(s)) return PlateCandidate(s, 4, false)
        if (s.length == 7) corrected(s)?.let { return PlateCandidate(it, 3, true) }
        if (datelessLettersFirst.matches(s) || datelessDigitsFirst.matches(s)) return PlateCandidate(s, 2, false)
        return PlateCandidate(s, 1, false)
    }

    /** Current style is two letters, two digits, three letters. Returns the fixed text, or null if it cannot be made to fit. */
    private fun corrected(s: String): String? {
        val out = StringBuilder()
        s.forEachIndexed { i, c ->
            val wantLetter = i < 2 || i >= 4
            val fixed = when {
                wantLetter && c.isDigit() -> toLetter[c] ?: return null
                !wantLetter && c.isLetter() -> toDigit[c] ?: return null
                else -> c
            }
            out.append(fixed)
        }
        val result = out.toString()
        return if (result != s && current.matches(result)) result else null
    }
}
