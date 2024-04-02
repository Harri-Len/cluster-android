package com.cluster.pos

import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.extension.processingCode3
import com.cluster.pos.extension.retrievalReferenceNumber37
import com.cluster.pos.extension.stan11
import com.cluster.pos.util.ISO87Packager
import org.jpos.iso.ISOMsg

class CashAdvanceActivity : CardTransactionActivity() {
    override var transactionType = TransactionType.CashAdvance

    override fun onPosReady() {
        requestCard()
    }

    override fun onInitiateTransaction(cardData: CardData, stan: String, rrn: String) {
        val request = ISOMsg().apply {
            packager = ISO87Packager()
            mti = "0200"
            processingCode3 = processingCode("01")
            applyCardData(cardData)
            stan11 = stan
            retrievalReferenceNumber37 = rrn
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
}

