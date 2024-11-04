package com.cluster.screen.preferences

import android.content.Context

sealed interface PreferenceAction {
    object OnNFCClick: PreferenceAction
    object OnEmailPreferenceClick: PreferenceAction
    object OnNotificationSoundClick: PreferenceAction
}