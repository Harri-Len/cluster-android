package com.cluster.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class SharedViewModel: ViewModel() {
    var name by mutableStateOf("")
    var description by mutableStateOf("")
    var amount by mutableStateOf("")
    var options by mutableStateOf("")

    fun UpdateName(newName: String) {
        name = newName
    }
    fun UpdateDescription(ud: String) {
        description = ud
    }
    fun UpdateOptions(option: String) {
        options = option
    }
    fun UpdateAmount(am: String) {
        amount = am
    }
}