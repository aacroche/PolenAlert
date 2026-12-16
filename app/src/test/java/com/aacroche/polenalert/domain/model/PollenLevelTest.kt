package com.aacroche.polenalert.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PollenLevelTest {

    @Test
    fun `HIGH reaches MEDIUM and HIGH`() {
        assertTrue(PollenLevel.HIGH.reaches(PollenLevel.MEDIUM))
        assertTrue(PollenLevel.HIGH.reaches(PollenLevel.HIGH))
    }

    @Test
    fun `MEDIUM does not reach HIGH`() {
        assertFalse(PollenLevel.MEDIUM.reaches(PollenLevel.HIGH))
    }

    @Test
    fun `NONE reaches nothing`() {
        assertFalse(PollenLevel.NONE.reaches(PollenLevel.NONE))
        assertFalse(PollenLevel.NONE.reaches(PollenLevel.LOW))
        assertFalse(PollenLevel.NONE.reaches(PollenLevel.MEDIUM))
        assertFalse(PollenLevel.NONE.reaches(PollenLevel.HIGH))
    }
}
