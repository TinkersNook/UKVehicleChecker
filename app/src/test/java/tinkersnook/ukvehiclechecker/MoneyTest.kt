package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test fun parsesPoundsAndPence() = assertEquals(12_345L, Money.parseMinor("123.45"))
    @Test fun parsesWholePounds() = assertEquals(8_000L, Money.parseMinor("80"))
    @Test fun parsesOneDecimal() = assertEquals(1_250L, Money.parseMinor("12.5"))
    @Test fun acceptsPoundSignAndCommas() = assertEquals(123_456L, Money.parseMinor("£1,234.56"))
    @Test fun rejectsLetters() = assertNull(Money.parseMinor("abc"))
    @Test fun rejectsThreeDecimals() = assertNull(Money.parseMinor("1.234"))
    @Test fun rejectsNegative() = assertNull(Money.parseMinor("-5"))
    @Test fun formatsPounds() = assertEquals("£1,234.56", Money.format(123_456L))
}
