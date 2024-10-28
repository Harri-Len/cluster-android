package com.cluster.screen.preferences

sealed interface PreferenceAction {
    object OnNFCClick: PreferenceAction
    object OnEmailPreferenceClick: PreferenceAction
    object OnNotificationSoundClick: PreferenceAction
}