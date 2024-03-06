package com.cluster.pos

import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.extension.*
import com.cluster.pos.util.ISO87Packager
import org.jpos.iso.ISOMsg

class RefundActivity : CardTransactionActivity() {
    override var transactionType = TransactionType.Refund

    override fun onPosReady() {
        showReferencePage("Refund")
    }

    override fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String) {
        val request = generateRefund(isoMsg = previousMessage!!, cardData = cardData, stan = stan, rrn = rrn).apply {
            processingCode3 = processingCode("20")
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
        showAmountPage()
    }

    private fun generateRefund(isoMsg: ISOMsg, cardData: CardData, stan: String, rrn: String): ISOMsg {
        return ISOMsg().apply {
            packager = ISO87Packager()
            mti = "0200"
            processingCode3 = "000000"
            transactionAmount4 = isoMsg.transactionAmount4
            stan11 = stan
            localTransactionDate13 = isoMsg.localTransactionDate13
            localTransactionTime12 = isoMsg.localTransactionTime12
            retrievalReferenceNumber37 = rrn
            messageReasonCode56 = "4000"
            applyCardData(cardData)
        }
    }
}

