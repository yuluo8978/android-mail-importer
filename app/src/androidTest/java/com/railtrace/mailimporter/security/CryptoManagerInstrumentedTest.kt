package com.railtrace.mailimporter.security

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CryptoManagerInstrumentedTest {
    @Test
    fun encryptsAndDecryptsLocally() {
        val crypto = CryptoManager()
        val encrypted = crypto.encrypt("local-secret")

        assertNotEquals("local-secret", encrypted)
        assertEquals("local-secret", crypto.decrypt(encrypted))
    }
}

