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
import org.koin.androidx.viewmodel.dsl.viewModel
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

class PreferenceViewModel: ViewModel() {
    var state by mutableStateOf(PreferenceState())
        private set
    val localStorage = GlobalContext.get().get<LocalStorage>()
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
            delay(5000L)
            localStorage.isEmailPreferenceEnabledOrDisabled = true
            state = state.copy(
                isEmailPreferenceState = localStorage.isEmailPreferenceEnabledOrDisabled,
                isApiLoading = false
            )
        }
    }
}

val preferenceModule = module {
    viewModel { PreferenceViewModel() }
}