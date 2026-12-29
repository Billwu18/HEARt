package com.tingke.listening.service

/**
 * Owns one Android callback registration for a service instance.
 * Registration may be retried after failure; unregister is safe to call repeatedly.
 */
internal class IdempotentCallbackRegistration(
    private val registerAction: () -> Unit,
    private val unregisterAction: () -> Unit,
) {
    var isRegistered: Boolean = false
        private set

    fun register(): Boolean {
        if (isRegistered) return true
        return try {
            registerAction()
            isRegistered = true
            true
        } catch (_: Exception) {
            false
        }
    }

    fun unregister() {
        if (!isRegistered) return
        try {
            unregisterAction()
        } catch (_: Exception) {
            // Clear local ownership even if the platform has already dropped the callback.
        } finally {
            isRegistered = false
        }
    }
}
