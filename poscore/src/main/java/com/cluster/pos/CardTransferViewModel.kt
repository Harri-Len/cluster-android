package com.cluster.pos

import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.cluster.pos.card.AccountType
import com.cluster.pos.card.CardData
import com.cluster.pos.card.CardReaderEvent

class CardTransferViewModel : ViewModel() {
    val amountString = MutableLiveData("0")
    val transferLongAmount = MutableLiveData(0L)
    val transferAmount = MutableLiveData(0.00)
    val multiplicationConstant = MutableLiveData(0.00)
    val stanValue = MutableLiveData("")
    val rrnValue = MutableLiveData("")
    val transferAmountCurrencyFormat = MutableLiveData("NGN0.00")
    val transferAmountNumberFormat = MutableLiveData("0.00")
    val accountType = MutableLiveData<AccountType>()
    val cardReaderEvent = MutableLiveData<CardReaderEvent>()
    val cardData = MutableLiveData<CardData>()
    val reference = MutableLiveData("")

    private val nextOperation = MutableLiveData<Function0<Unit>?>()

    fun setNextOperation(block: Function0<Unit>) {
        nextOperation.value = block
    }

    fun next() {
        val function = nextOperation.value
        nextOperation.value = null
        function?.invoke()
    }

    fun clearAmount() {
        amountString.value = "0"
    }
}