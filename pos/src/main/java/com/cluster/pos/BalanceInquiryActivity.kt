package com.cluster.pos

import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.extension.init
import com.cluster.pos.extension.processingCode3
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.stan11
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.jpos.iso.ISOMsg

class BalanceInquiryActivity : CardTransactionActivity() {
    override var transactionType = TransactionType.Balance

    override fun onPosReady() {
        requestCard()
    }

    override fun onReadCard(cardData: CardData) {
        val initiateRequest = ISOMsg().apply {
            applyCardData(cardData)
        }
        initiateTransaction(initiateRequest)
    }

    override fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String) {
        mainScope.launch(Dispatchers.Main) {
            dialogProvider.showProgressBar("Receiving...")

            val request = ISOMsg().apply {
                init()
                mti = "0100"
                processingCode3 = processingCode("31")
                applyCardData(cardData)
                stan11 = stan
                retrievalReferenceNumber37 = rrn
            }

            makeRequest(request)
        }
    }

    override fun onSelectAccountType() = readCard()
}

