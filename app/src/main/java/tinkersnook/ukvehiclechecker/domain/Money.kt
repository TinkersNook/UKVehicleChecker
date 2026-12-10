package tinkersnook.ukvehiclechecker.domain

import java.math.BigDecimal
import java.util.Locale

object Money {
    private val amount = Regex("^\\d{1,9}(\\.\\d{1,2})?$")

    /** Pounds typed by the user to pence, or null if it is not a plain amount. */
    fun parseMinor(text: String): Long? {
        val t = text.trim().removePrefix("£").replace(",", "").trim()
        if (!amount.matches(t)) return null
        return BigDecimal(t).movePointRight(2).toLong()
    }

    fun format(minor: Long): String = String.format(Locale.UK, "£%,.2f", minor / 100.0)
}
