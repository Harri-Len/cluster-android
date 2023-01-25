package com.cluster.pos

import android.util.Log
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.api.retrofitService
import com.cluster.pos.card.CardData
import com.cluster.pos.card.TransactionType
import com.cluster.pos.card.applyCardData
import com.cluster.pos.extension.processingCode3
import com.cluster.pos.util.ISO87Packager
import kotlinx.coroutines.launch
import org.jpos.iso.ISOMsg

class CardTransferActivity : CTTransactionActivity() {
    override var transactionType: TransactionType = TransactionType.CardTransfer

    override fun onPosReady() {
        requestCard()
    }

    override fun onSelectAccountType() {
        readCard()
    }

    override fun onReadCard(cardData: CardData) {
        val initiateRequest = ISOMsg().apply {
            applyCardData(cardData)
        }
        initiateTransaction(initiateRequest)
    }

    override fun onInitiateTransaction(cardData: CardData) {
        val request = ISOMsg().apply {
            packager = ISO87Packager()
            mti = "0200"
            processingCode3 = processingCode("00")
            applyCardData(cardData)
        }
        makeRequest(request)
    }
}