package com.tingke.listening.data

/**
 * v0.12.0: decisions for the optional Bluetooth-headset connection prompt.
 *
 * Only Bluetooth A2DP/HFP connection broadcasts are used (Android delivers them to manifest
 * receivers and exempts them from the implicit-broadcast restrictions). Wired headset
 * connection cannot be received while the app is not running on Android 8+; that case is
 * documented as a limitation rather than emulated by a permanent background listener.
 *
 * The receiver needs BLUETOOTH_CONNECT to read the broadcast; the app never stores a MAC
 * address. "Resume silently" is only used to recover a service that was already supposed to
 * be tracking (statsPaused == false); an explicit pause is never overridden — it gets a
 * prompt the user can decline.
 */
object HeadsetPromptPolicy {

    fun canSilentlyResume(
        state: PersistedState,
        notificationsVisible: Boolean,
        bluetoothPermissionGranted: Boolean,
    ): Boolean = state.trackingEnabled &&
        !state.statsPaused &&
        notificationsVisible &&
        bluetoothPermissionGranted

    fun shouldPrompt(
        state: PersistedState,
        notificationsVisible: Boolean,
        bluetoothPermissionGranted: Boolean,
        headsetConnected: Boolean,
    ): Boolean = headsetConnected &&
        state.trackingEnabled &&
        state.statsPaused &&
        state.headsetPromptEnabled &&
        notificationsVisible &&
        bluetoothPermissionGranted
}
