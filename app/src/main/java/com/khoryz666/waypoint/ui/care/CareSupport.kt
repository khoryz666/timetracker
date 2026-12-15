package com.khoryz666.waypoint.ui.care

import android.content.res.Resources
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.domain.CareRegion

data class CrisisContact(val name: String, val number: String, val detail: String)

/** Fixed hard day copy and region-specific crisis resources (rule 8). */
object CareSupport {
    fun hardDayBody(aiEnabled: Boolean, res: Resources): String =
        res.getString(if (aiEnabled) R.string.k_hard_day_ai_body else R.string.k_hard_day_app_body)

    /** Malaysian numbers only in Malaysia; every other region points at findahelpline.com. */
    fun crisisContacts(region: CareRegion, res: Resources): List<CrisisContact> =
        if (region == CareRegion.MALAYSIA) {
            val number = res.getString(R.string.k_crisis_befrienders_kl_number)
            listOf(
                CrisisContact(
                    name = res.getString(R.string.k_crisis_befrienders_kl_name),
                    number = number,
                    detail = res.getString(R.string.k_crisis_befrienders_kl_detail, number),
                ),
            )
        } else {
            emptyList()
        }

    fun dangerLine(region: CareRegion, res: Resources): String =
        if (region == CareRegion.MALAYSIA) {
            res.getString(R.string.k_hard_day_danger_my, res.getString(R.string.k_crisis_emergency_number))
        } else {
            res.getString(R.string.k_hard_day_danger_other)
        }

    fun findAHelplineUrl(res: Resources): String = res.getString(R.string.k_crisis_findahelpline_url)

    fun lastChecked(res: Resources): String = res.getString(R.string.k_crisis_last_checked)
}
