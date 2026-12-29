package com.tingke.listening.service

import org.junit.Assert.*
import org.junit.Test

class IdempotentCallbackRegistrationTest {
    @Test fun repeatedRegistrationAndUnregistrationAreIdempotent() {
        var registrations = 0
        var unregistrations = 0
        val owner = IdempotentCallbackRegistration(
            registerAction = { registrations++ },
            unregisterAction = { unregistrations++ },
        )
        assertTrue(owner.register())
        assertTrue(owner.register())
        assertEquals(1, registrations)
        owner.unregister()
        owner.unregister()
        assertEquals(1, unregistrations)
        assertFalse(owner.isRegistered)
    }

    @Test fun failedRegistrationCanBeRetried() {
        var attempts = 0
        val owner = IdempotentCallbackRegistration(
            registerAction = { attempts++; if (attempts == 1) error("transient") },
            unregisterAction = {},
        )
        assertFalse(owner.register())
        assertFalse(owner.isRegistered)
        assertTrue(owner.register())
        assertTrue(owner.isRegistered)
        assertEquals(2, attempts)
    }

    @Test fun unregisterFailureStillReleasesLocalOwnership() {
        val owner = IdempotentCallbackRegistration(
            registerAction = {},
            unregisterAction = { error("already removed by platform") },
        )
        assertTrue(owner.register())
        owner.unregister()
        assertFalse(owner.isRegistered)
    }
}
