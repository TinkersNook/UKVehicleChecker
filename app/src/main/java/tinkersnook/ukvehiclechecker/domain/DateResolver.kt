package tinkersnook.ukvehiclechecker.domain

import tinkersnook.ukvehiclechecker.data.local.DateChoiceEntity
import tinkersnook.ukvehiclechecker.data.local.VehicleAttributeEntity
import tinkersnook.ukvehiclechecker.data.source.DvlaJson
import tinkersnook.ukvehiclechecker.data.source.DvsaJson
import java.time.LocalDate

enum class DateSource { SOURCE, USER, NONE }

data class ResolvedDate(
    val date: LocalDate?,
    val source: DateSource,
    val conflict: Boolean,
    val sourceDate: LocalDate?,
    val userDate: LocalDate?,
    /** "DVSA" or "DVLA" when a source supplied the date; null otherwise. */
    val sourceLabel: String? = null,
) {
    companion object {
        val NONE = ResolvedDate(null, DateSource.NONE, false, null, null)
    }
}

object DateResolver {
    /**
     * Never merges two different dates. When both exist and differ, the date is null (reminders pause)
     * until the user chooses. keptMineAgainst is the source date the user chose to overrule; a different
     * source date later reopens the conflict.
     */
    fun resolve(sourceDate: LocalDate?, userDate: LocalDate?, keptMineAgainst: LocalDate?): ResolvedDate = when {
        sourceDate == null && userDate == null -> ResolvedDate.NONE
        userDate == null -> ResolvedDate(sourceDate, DateSource.SOURCE, false, sourceDate, null)
        sourceDate == null -> ResolvedDate(userDate, DateSource.USER, false, null, userDate)
        sourceDate == userDate -> ResolvedDate(sourceDate, DateSource.SOURCE, false, sourceDate, userDate)
        keptMineAgainst == sourceDate -> ResolvedDate(userDate, DateSource.USER, false, sourceDate, userDate)
        else -> ResolvedDate(null, DateSource.NONE, true, sourceDate, userDate)
    }

    fun forType(type: DateType, attributes: List<VehicleAttributeEntity>, choices: List<DateChoiceEntity>): ResolvedDate {
        fun parse(provenance: String) = attributes
            .firstOrNull { it.field == type.field && it.provenance == provenance }
            ?.value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val kept = choices
            .firstOrNull { it.type == type.name && it.choice == "KEEP_MINE" }
            ?.sourceValue?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val label = attributes.firstOrNull { it.field == type.field && it.provenance == "SOURCE_VERIFIED" }?.sourceId?.let {
            when (it) {
                DvsaJson.SOURCE_ID -> "DVSA"
                DvlaJson.SOURCE_ID -> "DVLA"
                else -> null
            }
        }
        return resolve(parse("SOURCE_VERIFIED"), parse("USER_ENTERED"), kept).copy(sourceLabel = label)
    }
}
