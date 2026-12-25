package com.tingke.listening.data

/**
 * Pure decision used by the BOOT_COMPLETED / MY_PACKAGE_REPLACED receiver.
 * A reboot must never override an explicit user pause or an onboarding that was not finished.
 * Auto-resume only happens when the ongoing notification can actually be shown.
 */
object AutoStartPolicy {
    fun shouldAutoStart(state: PersistedState, notificationsVisible: Boolean): Boolean =
        notificationsVisible &&
            state.onboardingSeen &&
            state.trackingEnabled &&
            !state.statsPaused &&
            state.autoResumeOnBoot
}
