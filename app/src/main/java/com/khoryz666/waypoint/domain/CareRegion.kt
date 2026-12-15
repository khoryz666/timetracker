package com.khoryz666.waypoint.domain

/** Where the hard day screen shows local crisis numbers (rule 8). */
enum class CareRegion { MALAYSIA, OTHER }

object CareRegionDetector {
    /**
     * Malaysia when either the device locale or the phone's network country is MY. Telephony
     * country comes from TelephonyManager.getNetworkCountryIso, which needs no permission.
     */
    fun detect(localeCountry: String?, networkCountry: String?): CareRegion =
        if (localeCountry.equals("MY", ignoreCase = true) || networkCountry.equals("MY", ignoreCase = true)) {
            CareRegion.MALAYSIA
        } else {
            CareRegion.OTHER
        }
}
