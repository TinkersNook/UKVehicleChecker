package tinkersnook.ukvehiclechecker.domain

import tinkersnook.ukvehiclechecker.data.local.MotDefectEntity
import tinkersnook.ukvehiclechecker.data.local.MotTestEntity

data class PatternOccurrence(val testDate: String, val type: String)

data class DefectPattern(
    val code: String,
    val category: String,
    val label: String,
    val occurrences: List<PatternOccurrence>,
) {
    /** Number of different tests the item appeared in. */
    val tests: Int get() = occurrences.map { it.testDate }.distinct().size
}

/**
 * Finds items that came up in more than one MOT test of the same car. Items are grouped by the testing-manual section
 * number DVSA puts at the end of the wording, for example "(5.2.3 (e))" for a tyre. Wording without a number is grouped by
 * its exact text. This is a pattern in one car's own history, not a known fault of the model, and not proof of anything.
 */
object HistoryPatterns {
    private val codeRegex = Regex("""\((\d+(?:\.\d+)*)(?:\s*\([a-z]+\))*\)\s*$""")

    /** The section names are my understanding of the MOT manual's main sections; other numbers are shown as Other. */
    fun categoryFor(code: String): String = when (code.substringBefore('.')) {
        "1" -> "Brakes"
        "2" -> "Steering"
        "3" -> "Visibility"
        "4" -> "Lamps and electrical"
        "5" -> "Wheels, tyres and suspension"
        "6" -> "Body and structure"
        else -> "Other"
    }

    private class Row(val key: String, val code: String, val label: String, val date: String, val type: String)

    fun find(tests: List<MotTestEntity>, defects: List<MotDefectEntity>): List<DefectPattern> {
        val dateById = tests.associate { it.id to it.testDate }
        val rows = defects.mapNotNull { d ->
            val date = dateById[d.motTestId] ?: return@mapNotNull null
            val text = d.text.trim()
            val match = codeRegex.find(text)
            val code = match?.groupValues?.get(1)
            val label = if (match != null) text.removeSuffix(match.value).trim() else text
            Row(key = code ?: ("text:" + text.lowercase()), code = code.orEmpty(), label = label, date = date, type = d.type)
        }
        return rows.groupBy { it.key }.values.map { group ->
            val latest = group.maxByOrNull { it.date }!!
            DefectPattern(
                code = latest.code,
                category = if (latest.code.isEmpty()) "Other" else categoryFor(latest.code),
                label = latest.label,
                occurrences = group.map { PatternOccurrence(it.date, it.type) }.sortedByDescending { it.testDate },
            )
        }.filter { it.tests >= 2 }
            .sortedWith(compareByDescending<DefectPattern> { it.tests }.thenByDescending { it.occurrences.first().testDate })
    }
}
