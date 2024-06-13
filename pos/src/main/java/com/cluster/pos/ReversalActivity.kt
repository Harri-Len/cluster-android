package com.cluster.pos

import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.card.generateReversal
import com.cluster.pos.extension.messageReasonCode56
import com.cluster.pos.extension.processingCode3
import org.jpos.iso.ISOMsg

class ReversalActivity : CardTransactionActivity() {
    override var transactionType = TransactionType.Reversal

    override fun onPosReady() {
        showReferencePage("Reversal")
    }

    override fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String) {
        previousMessage ?: return showError("Transaction not found")

        val request = previousMessage!!.generateReversal(cardData).apply {
            processingCode3 = processingCode("00")
            messageReasonCode56 = "4000"
        }
        makeRequest(request)
    }

    override fun onReadCard(cardData: CardData) {
        val initiateRequest = ISOMsg().apply {
            applyCardData(cardData)
        }
        initiateTransaction(initiateRequest)
    }

    override fun onSelectAccountType() {
        readCard()
    }
}

