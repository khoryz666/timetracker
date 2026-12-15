package com.khoryz666.waypoint.domain

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.khoryz666.waypoint.R
import com.khoryz666.waypoint.ui.care.CareSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CareRegionTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val res = context.resources

    @Test
    fun `region prefers Malaysia from locale or network country`() {
        assertEquals(CareRegion.MALAYSIA, CareRegionDetector.detect("MY", null))
        assertEquals(CareRegion.MALAYSIA, CareRegionDetector.detect("my", null))
        assertEquals(CareRegion.MALAYSIA, CareRegionDetector.detect("US", "MY"))
        assertEquals(CareRegion.OTHER, CareRegionDetector.detect("US", "US"))
        assertEquals(CareRegion.OTHER, CareRegionDetector.detect(null, null))
        assertEquals(CareRegion.OTHER, CareRegionDetector.detect("SG", ""))
    }

    @Test
    fun `Malaysia shows its crisis numbers and other regions never do`() {
        val my = CareSupport.crisisContacts(CareRegion.MALAYSIA, res)
        assertEquals(1, my.size)
        assertEquals("03-7627 2929", my.single().number)
        assertEquals("Befrienders KL", my.single().name)
        assertTrue(my.single().detail.contains("03-7627 2929"))

        val other = CareSupport.crisisContacts(CareRegion.OTHER, res)
        assertTrue(other.isEmpty())
        val url = CareSupport.findAHelplineUrl(res)
        assertEquals("https://findahelpline.com", url)

        val myDanger = CareSupport.dangerLine(CareRegion.MALAYSIA, res)
        assertTrue(myDanger.contains("999"))
        val otherDanger = CareSupport.dangerLine(CareRegion.OTHER, res)
        assertTrue(otherDanger.contains("call your local emergency number"))
        assertFalse(otherDanger.contains("999"))
        assertFalse(otherDanger.contains("03-7627"))

        assertTrue(CareSupport.lastChecked(res).matches(Regex("""\d{4}-\d{2}-\d{2}""")))
        assertEquals("999", res.getString(R.string.k_crisis_emergency_number))
    }

    @Test
    fun `hard day copy switches between AI and app`() {
        val off = CareSupport.hardDayBody(aiEnabled = false, res)
        assertTrue(off.contains("I am an app."))
        assertFalse(off.contains("I am an AI."))
        val on = CareSupport.hardDayBody(aiEnabled = true, res)
        assertTrue(on.contains("I am an AI."))
        assertTrue(on.contains("Who could you tell?"))
    }
}
