package tinkersnook.ukvehiclechecker

import tinkersnook.ukvehiclechecker.domain.PlateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlateParserTest {
    @Test fun readsACurrentStylePlateSplitIntoTwoGroups() {
        val best = PlateParser.candidates(listOf("AB12 CDE")).first()
        assertEquals("AB12CDE", best.text)
        assertEquals(5, best.score)
    }

    @Test fun ignoresTextAroundThePlate() =
        assertEquals("BJ74TZY", PlateParser.candidates(listOf("RENAULT", "BJ74 TZY", "CLIO")).first().text)

    @Test fun joinsGroupsOnOneLineWithOtherWords() =
        assertEquals("BJ74TZY", PlateParser.candidates(listOf("BJ74 TZY BMW")).first().text)

    @Test fun fixesADigitReadInsteadOfALetter() {
        val best = PlateParser.candidates(listOf("8J74 TZY")).first()
        assertEquals("BJ74TZY", best.text)
        assertTrue(best.corrected)
        assertEquals(3, best.score)
    }

    @Test fun fixesALetterReadInsteadOfADigit() =
        assertEquals("AB12CDE", PlateParser.candidates(listOf("AB1Z CDE")).first().text)

    @Test fun readsAnOlderSuffixStylePlate() = assertEquals("ABC123D", PlateParser.candidates(listOf("ABC 123D")).first().text)

    @Test fun readsAnOlderPrefixStylePlate() = assertEquals("A123BCD", PlateParser.candidates(listOf("A123 BCD")).first().text)

    @Test fun wordsAndShortBadgesAreNotPlates() {
        assertTrue(PlateParser.candidates(listOf("RENAULT CLIO", "X5")).isEmpty())
        assertFalse(PlateParser.candidates(listOf("GOLF")).any { it.score >= 3 })
    }

    @Test fun personalisedPlatesOnlyScoreLow() {
        val best = PlateParser.candidates(listOf("K1NG")).first()
        assertEquals("K1NG", best.text)
        assertEquals(1, best.score)
    }

    @Test fun nothingInNothingOut() = assertTrue(PlateParser.candidates(emptyList()).isEmpty())
}
