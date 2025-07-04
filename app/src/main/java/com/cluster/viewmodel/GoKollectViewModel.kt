package com.cluster.viewmodel

import androidx.lifecycle.ViewModel
import com.cluster.core.data.model.PaymentInvoice
import kotlinx.coroutines.flow.MutableStateFlow

class GoKollectViewModel : ViewModel() {

    val isGoKollectPayment = MutableStateFlow(false)
    val paymentDetails = MutableStateFlow<PaymentInvoice?>(null)

}