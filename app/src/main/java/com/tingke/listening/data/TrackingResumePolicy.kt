package com.tingke.listening.data

/** Recovery is allowed only for an already-enabled tracker with no persisted manual pause. */
object TrackingResumePolicy {
    fun canResume(state: PersistedState, notificationsVisible: Boolean, requireBootOptIn: Boolean = false): Boolean =
        notificationsVisible && state.trackingEnabled && !state.statsPaused &&
            (!requireBootOptIn || (state.onboardingSeen && state.autoResumeOnBoot))
}
