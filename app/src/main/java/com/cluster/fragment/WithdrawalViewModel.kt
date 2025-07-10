package com.cluster.fragment

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.map
import androidx.lifecycle.ViewModel
import com.cluster.core.data.model.AccountInfo

class WithdrawalViewModel : ViewModel() {
    val accountNumber = MutableLiveData<String>()
    val phoneNumber = MutableLiveData<String>()
    val amountString = MutableLiveData<String>()
    val tokenSent = MutableLiveData<Boolean>()
    val hasExternalToken = MutableLiveData<Boolean>()
    val accountInfo: MutableLiveData<AccountInfo> = MutableLiveData()
    val accountName = accountInfo.map { it.accountName }
    val showPhoneNumberInput = MutableLiveData<Boolean>()
}