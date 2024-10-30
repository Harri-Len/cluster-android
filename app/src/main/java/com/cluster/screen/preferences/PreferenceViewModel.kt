package com.cluster.screen.preferences

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cluster.core.data.prefs.LocalStorage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

class PreferenceViewModel(
    private val localStorage: LocalStorage
): ViewModel() {
    var state by mutableStateOf(PreferenceState())
        private set

    private val eventChannel = Channel<PreferenceEvents>()
    val events = eventChannel.receiveAsFlow()

    init {
        state = state.copy(
            isApiLoading = false,
            isEmailPreferenceState = localStorage.isEmailPreferenceEnabledOrDisabled
        )
    }

    fun onAction(action: PreferenceAction) {
        when(action) {
            PreferenceAction.OnEmailPreferenceClick -> { setEmailPreference() }
            PreferenceAction.OnNFCClick -> TODO()
            PreferenceAction.OnNotificationSoundClick -> TODO()
        }
    }

    private fun setEmailPreference() {
        viewModelScope.launch {
            state = state.copy(
                isApiLoading = true
            )
            delay(1000L)
            localStorage.isEmailPreferenceEnabledOrDisabled = false
            state = state.copy(
                isEmailPreferenceState = false,
                isApiLoading = false
            )
            eventChannel.send(
                PreferenceEvents.Error(error = "This feature is not available as of now. Please try again later.")
            )
        }
    }
}

