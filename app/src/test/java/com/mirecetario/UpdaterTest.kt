package com.mirecetario

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun comparaVersiones() {
        assertTrue(isNewer("1.0.1", "1.0.0"))
        assertTrue(isNewer("1.10.0", "1.9.5"))
        assertTrue(isNewer("2.0.0", "1.9.9"))
        assertFalse(isNewer("1.0.0", "1.0.0"))
        assertFalse(isNewer("1.9.0", "1.10.0"))
    }
}
