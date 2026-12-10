package tinkersnook.ukvehiclechecker.domain

import java.net.URI

object ProviderInput {
    /** Adds https:// when missing and accepts only an address with a dotted host. Returns null for anything else. */
    fun normaliseUrl(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val withScheme = if (text.startsWith("http://", true) || text.startsWith("https://", true)) text else "https://$text"
        val host = runCatching { URI(withScheme).host }.getOrNull() ?: return null
        return if (host.contains('.') && !host.startsWith('.') && !host.endsWith('.')) withScheme else null
    }
}
