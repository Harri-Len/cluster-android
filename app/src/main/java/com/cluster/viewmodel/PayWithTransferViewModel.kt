package com.cluster.viewmodel

import androidx.lifecycle.ViewModel
import com.cluster.core.data.model.GenerateAccountResponse
import kotlinx.coroutines.flow.MutableStateFlow

class PayWithTransferViewModel : ViewModel() {
    val getPosAccountList = MutableStateFlow<List<GenerateAccountResponse>>(emptyList())
}