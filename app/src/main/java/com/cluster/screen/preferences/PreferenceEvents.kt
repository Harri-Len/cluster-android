package com.cluster.screen.preferences

sealed interface PreferenceEvents {
    data class Error(val error: String): PreferenceEvents
    object EmailResponse: PreferenceEvents
}