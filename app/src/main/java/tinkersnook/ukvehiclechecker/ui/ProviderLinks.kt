package tinkersnook.ukvehiclechecker.ui

import java.net.URLEncoder

class Provider(val name: String, val url: String, val note: String)

/**
 * Links only. The notes repeat what each provider advertised in October 2026 and were not checked again, so they are
 * shown as unconfirmed. The app buys nothing and sends no registration to these sites.
 */
object ProviderLinks {
    val providers = listOf(
        Provider("Carwow", "https://www.carwow.co.uk/car-tools/car-check", "Broad history check."),
        Provider("DealerPricing", "https://www.dealerpricing.co.uk/car-history-check-prices", "History check that includes finance."),
        Provider("CarCostCheck", "https://www.carcostcheck.co.uk/pricing", "Free report with MOT analysis and running costs; a fuller check costs extra."),
        Provider("Auto Trader", "https://www.autotrader.co.uk/cars/vehicle-check", "Vehicle check advertising a guarantee."),
        Provider("MotorCheck", "https://www.motorcheck.co.uk/pricing/", "Broad check; single and multi-check bundles."),
        Provider("The AA", "https://www.theaa.com/car-check", "HPI-backed check."),
        Provider("RAC", "https://www.rac.co.uk/buying-a-car/car-data-check", "HPI-backed check."),
        Provider("HPI Check", "https://www.hpi.co.uk/", "The original HPI check."),
    )

    const val TAX_CHECK_URL = "https://www.gov.uk/check-vehicle-tax"
    const val RECALL_CHECK_URL = "https://www.gov.uk/check-vehicle-recall"
    const val MOT_HISTORY_URL = "https://www.gov.uk/check-mot-history"

    fun webSearch(query: String) = "https://duckduckgo.com/?q=" + URLEncoder.encode(query, "UTF-8")
}
