package tinkersnook.ukvehiclechecker.domain

data class ChecklistItem(val key: String, val text: String, val section: String)

/** "Yes" and "No" are both definite answers from DVSA. "Unknown", "Unavailable" and a missing status are not. */
fun recallStatusUnclear(attributes: Map<String, String>): Boolean {
    val status = attributes["outstandingRecallStatus"]?.lowercase()
    return status != "yes" && status != "no"
}

/**
 * General used-car buying checks, plus items worked out from this car's own MOT history. The wording is general
 * guidance, not advice about a particular car.
 */
object ChecklistBuilder {
    const val DOCUMENTS = "Documents to ask for"
    const val QUESTIONS = "Questions to ask the seller"
    const val LOOK = "Look over the car"
    const val DRIVE = "Test drive"
    const val HISTORY = "From this car's history"
    const val BUYING = "Buying it"
    val sections = listOf(DOCUMENTS, QUESTIONS, HISTORY, LOOK, DRIVE, BUYING)

    val staticItems: List<ChecklistItem> = listOf(
        ChecklistItem("docs.v5c", "V5C logbook: the seller's name and address match it, and the VIN matches the car", DOCUMENTS),
        ChecklistItem("docs.mot", "The current MOT certificate, and older ones if the seller has them", DOCUMENTS),
        ChecklistItem("docs.service", "Service history: stamped book or invoices", DOCUMENTS),
        ChecklistItem("docs.receipts", "Receipts for major work such as a cambelt, clutch or brakes", DOCUMENTS),
        ChecklistItem("docs.keys", "Both keys, and any locking wheel nut key", DOCUMENTS),
        ChecklistItem("q.owners", "How many owners has it had, and for how long?", QUESTIONS),
        ChecklistItem("q.why", "Why are they selling?", QUESTIONS),
        ChecklistItem("q.accident", "Has it been in an accident or had any warning lights?", QUESTIONS),
        ChecklistItem("q.work", "What work has been done recently?", QUESTIONS),
        ChecklistItem("look.body", "Panels line up, with no rust or mismatched paint", LOOK),
        ChecklistItem("look.tyres", "Tyres match, have legal tread and show no cracks", LOOK),
        ChecklistItem("look.glass", "Windscreen has no chips or cracks", LOOK),
        ChecklistItem("look.lights", "All lights and indicators work", LOOK),
        ChecklistItem("look.leaks", "No oil, coolant or other leaks underneath", LOOK),
        ChecklistItem("look.interior", "Interior wear fits the mileage", LOOK),
        ChecklistItem("look.vin", "The VIN on the car matches the V5C", LOOK),
        ChecklistItem("drive.start", "Starts easily and idles smoothly, and no warning light stays on", DRIVE),
        ChecklistItem("drive.steer", "Steers straight, with no pulling or knocking", DRIVE),
        ChecklistItem("drive.brake", "Brakes pull up straight with no judder", DRIVE),
        ChecklistItem("drive.gears", "Gearbox and clutch feel smooth", DRIVE),
        ChecklistItem("drive.noise", "No unusual noises", DRIVE),
        ChecklistItem("drive.electrics", "Heating, air conditioning and electrics work", DRIVE),
        ChecklistItem("buy.price", "Agree the price and what is included, such as keys, service book and spare wheel", BUYING),
        ChecklistItem("buy.advert", "Keep a screenshot of the advert as evidence if the car is not as described", BUYING),
        ChecklistItem("buy.pay", "Pay by bank transfer rather than a large cash sum, and only when you hold the keys and the V5C paperwork", BUYING),
        ChecklistItem("buy.receipt", "Get a signed receipt with the date, price, registration, VIN and both names and addresses", BUYING),
        ChecklistItem("buy.slip", "Get the green new keeper slip (V5C/2) from the seller", BUYING),
        ChecklistItem("buy.tax", "Tax the car in your own name, or declare it off the road with a SORN: tax is not transferred to you", BUYING),
        ChecklistItem("buy.insure", "Have insurance in place before you move the car", BUYING),
        ChecklistItem("buy.takeall", "Take every key and all the paperwork with you", BUYING),
        ChecklistItem("buy.dvla", "Check the seller has told DVLA you are the new keeper: they post the V5C or do it online", BUYING),
        ChecklistItem("buy.v5c", "Chase DVLA if your new V5C has not arrived", BUYING),
        ChecklistItem("buy.dates", "Enter the MOT and tax dates in this app, and note the mileage at purchase under Ownership", BUYING),
    )

    fun build(patterns: List<DefectPattern>, mileageFlags: List<MileageFlag>, recallUnclear: Boolean): List<ChecklistItem> {
        val history = buildList {
            mileageFlags.forEach {
                add(ChecklistItem("hist.mileage.${it.testDate}", "Ask about the mileage: it was lower at the test on ${it.testDate} than at the one before", HISTORY))
            }
            patterns.take(5).forEach {
                add(ChecklistItem("hist.pattern.${it.code.ifEmpty { it.label }}", "Ask whether \"${it.label}\" has been dealt with: it came up in ${it.tests} MOT tests", HISTORY))
            }
            add(ChecklistItem("hist.paid", "Run a paid history check yourself for finance, theft and write-offs (see Paid checks)", HISTORY))
            if (recallUnclear) add(ChecklistItem("hist.recall", "Check recalls with the manufacturer or on GOV.UK: DVSA could not say whether it has an outstanding recall", HISTORY))
        }
        return staticItems + history
    }
}
