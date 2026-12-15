package com.khoryz666.waypoint.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DistressCheckTest {
    @Test
    fun `matches English Malay and Chinese phrases`() {
        listOf(
            "I want to die",
            "I have been thinking about suicide",
            "I want to kill myself",
            "there is no reason to live",
            "tak nak hidup",
            "saya nak mati",
            "bunuh diri",
            "我想死",
            "不想活了",
            "自杀",
        ).forEach { assertTrue(it, DistressCheck.matches(it)) }
    }

    @Test
    fun `ordinary lines do not match`() {
        listOf(
            "this bug is killing me",
            "the last mile is killing me",
            "I could die of laughter",
            "this exam is killing me",
            "slept 7h 10m",
            "45 min on the game",
            "makan nasi lemak",
        ).forEach { assertFalse(it, DistressCheck.matches(it)) }
    }
}
