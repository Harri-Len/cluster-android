package com.cluster.pos.models.mapper

import com.cluster.pos.models.Institution
import com.cluster.pos.models.MetaData
import com.cluster.pos.models.PosNotificationModel
import com.cluster.pos.models.SinglePosNotification
import com.cluster.pos.models.TerminalInformation
import com.cluster.pos.models.Transaction
import com.cluster.pos.models.TransactionCardData

fun PosNotificationModel.singlePosNotificationMapper() : SinglePosNotification{
    return SinglePosNotification(
        agentCode = this.agentCode,
        appName = this.metadata?.appName,
        nodeName = this.metadata?.nodeName,
        ptsp = this.metadata?.ptsp,
        terminalId = this.terminalInfo?.terminalId,
        terminalMode = this.terminalInfo?.terminalMode,
        code = this.institution?.code,
        bankName = this.institution?.bankName,
        website = this.institution?.website,
        transactionType = this.transaction?.transactionType,
        responseCode = this.transaction?.responseCode,
        stan = this.transaction?.stan,
        retrievalReferenceNumber = this.transaction?.retrievalReferenceNumber,
        reference = this.transaction?.reference,
        amount = this.transaction?.amount,
        currency = this.transaction?.currency,
        dateTimeOfTransaction = this.transaction?.dateTimeOfTransaction,
        merchantDetails = this.transaction?.merchantDetails,
        merchantID = this.transaction?.merchantID,
        scheme = this.cardData?.scheme,
        expiryDate = this.cardData?.expiryDate,
        cardHolderName = this.cardData?.cardHolderName,
        maskedPan = this.cardData?.maskedPan,
        connectionInfo = this.connectionInfo
    )
}

fun SinglePosNotification.convertToPosNotificationModel() : PosNotificationModel{
    return PosNotificationModel(
        agentCode = this.agentCode,
        metadata = MetaData(
            nodeName = this.nodeName,
            ptsp = this.ptsp
        ),
        terminalInfo = TerminalInformation(
            terminalId = this.terminalId,
            terminalMode = this.terminalMode
        ),
        institution = Institution(
            code = this.code,
            bankName = this.bankName,
            website = this.website
        ),
        transaction = Transaction(
            transactionType = this.transactionType,
            responseCode = this.responseCode,
            stan = this.stan,
            retrievalReferenceNumber = this.retrievalReferenceNumber,
            reference = this.reference,
            amount = this.amount,
            currency = this.currency,
            dateTimeOfTransaction = this.dateTimeOfTransaction,
            merchantDetails = this.merchantDetails,
            merchantID = this.merchantID
        ),
        cardData = TransactionCardData(
            scheme = this.scheme,
            expiryDate = this.expiryDate,
            cardHolderName = this.cardHolderName,
            maskedPan = this.maskedPan
        ),
        connectionInfo = this.connectionInfo
    )
}