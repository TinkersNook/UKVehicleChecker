package tinkersnook.ukvehiclechecker.domain

object RegistrationNormaliser {
    private val allowed = Regex("^[A-Za-z0-9 \\-]+$")
    private val modern = Regex("^[A-Z]{2}[0-9]{2}[A-Z]{3}$")

    /**
     * Trims, upper-cases and strips spaces and hyphens. Returns null for blank input, other characters,
     * or more than 8 characters. The 8-character limit is an assumption, not taken from a source.
     * Historic and personalised formats are not rejected for failing a modern pattern.
     */
    fun normalise(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty() || !allowed.matches(trimmed)) return null
        val cleaned = trimmed.uppercase().filter { it.isLetterOrDigit() }
        return cleaned.takeIf { it.length in 1..8 }
    }

    /** Display only: inserts the usual space in current-style plates, leaves anything else alone. */
    fun format(normalised: String): String =
        if (modern.matches(normalised)) normalised.substring(0, 4) + " " + normalised.substring(4) else normalised
}
