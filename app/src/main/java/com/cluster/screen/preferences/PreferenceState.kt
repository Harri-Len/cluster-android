package com.cluster.screen.preferences

data class PreferenceState(
    val isApiLoading: Boolean = false,
    val notificationSoundState: Boolean = false,
    val isNfcFeatureState: Boolean = false,
    val isEmailPreferenceState: Boolean = false
)
