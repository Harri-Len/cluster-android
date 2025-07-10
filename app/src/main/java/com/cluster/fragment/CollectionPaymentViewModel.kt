package com.cluster.fragment

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import androidx.lifecycle.ViewModel
import com.cluster.core.data.model.*

class CollectionPaymentViewModel : ViewModel() {
    val retrievalReferenceNumber: MutableLiveData<String> = MutableLiveData()

    val billerList: MutableLiveData<List<CollectionCategory>> = MutableLiveData()
    val billers: MutableLiveData<CollectionCategory> = MutableLiveData()
    val billerName: MutableLiveData<String> = MutableLiveData()
    val billerId = billers.map {it.id}
    val paymentItemList: MutableLiveData<List<CollectionPaymentItem>> = MutableLiveData()
    val paymentItem: MutableLiveData<CollectionPaymentItem> = MutableLiveData()
    val paymentItemName: MutableLiveData<String> = MutableLiveData()
    val paymentItemAmount = MutableLiveData<String>()

    val validCustomerName = MutableLiveData<String>()
    val validCustomerEmail = MutableLiveData<String>()
    val customerPhoneNumber= MutableLiveData<String>()
    val customerValue = MutableLiveData<String>()

    val acceptPartPayment = MutableLiveData<Boolean>()
    val minimumAmount = MutableLiveData<String>()
    val maximumAmount = MutableLiveData<String>()
    val paymentReferece = MutableLiveData<String>()
    val feeAmount = MutableLiveData<Int>()
    val customerName = MutableLiveData<String>()
    val isFixedAmountCheck = MutableLiveData<Boolean>()
    val amountDue = MutableLiveData<Int>()

    val collectionService: MutableLiveData<String> = MutableLiveData()
}