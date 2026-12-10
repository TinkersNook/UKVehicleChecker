package tinkersnook.ukvehiclechecker.domain

object Staleness {
    /** 30 days is my assumption, not from a source. The spec says stale means older than the refresh policy. */
    const val STALE_AFTER_DAYS = 30L

    fun isStale(retrievedAt: Long, now: Long): Boolean = now - retrievedAt > STALE_AFTER_DAYS * 86_400_000L
}
