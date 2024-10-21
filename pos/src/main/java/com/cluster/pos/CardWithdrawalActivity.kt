package com.cluster.pos

import android.os.Bundle
import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.extension.processingCode3
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.stan11
import com.cluster.pos.util.ISO87Packager
import com.google.firebase.ktx.Firebase
import com.google.firebase.perf.ktx.performance
import org.jpos.iso.ISOMsg

class CardWithdrawalActivity : CardTransactionActivity() {
    override var transactionType = TransactionType.Purchase
    private val transactionTrace = Firebase.performance.newTrace("card_withdrawal_time_to_value")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        transactionTrace.start()
    }
    override fun onPosReady() {
        showAmountPage()
    }

    override fun onReadCard(cardData: CardData) {
        val initiateRequest = ISOMsg().apply {
            processingCode3 = processingCode("00")
            applyCardData(cardData)
        }
        initiateTransaction(initiateRequest)
    }

    override fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String) {
        val request = ISOMsg().apply {
            packager = ISO87Packager()
            mti = "0200"
            processingCode3 = processingCode("00")
            applyCardData(cardData)
            stan11 = stan
            retrievalReferenceNumber37 = rrn
        }

        makeRequest(request)
        transactionTrace.stop()
    }

    override fun onSelectAccountType() {
        readCard()
    }
}

