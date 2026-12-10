package tinkersnook.ukvehiclechecker.domain

object DvlaKey {
    /** Only a sanity check: not empty, no spaces or line breaks, a believable length. DVLA decides whether the key works. */
    fun isPlausible(text: String): Boolean {
        val key = text.trim()
        return key.length in 16..200 && key.none { it.isWhitespace() }
    }
}
