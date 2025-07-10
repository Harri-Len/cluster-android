package com.cluster

object Routes {
    const val Home = "home"
    const val FundsTransfer = "transactions/funds-transfer"
    const val CardlessWithdrawal = "transactions/cardless-withdrawal"
    const val TransactionSummary = "transactions/summary"
    const val PinChange = "agent/pin-change"
    const val ResetTransactionPin = "agent/reset-transaction-pin"
    const val ChangePassword = "auth/password/change"
    const val Security = "auth/security"
    const val Receipt = "transactions/receipt"
    const val SupportCases = "support/cases"
    const val SupportConversation = "support/cases/{reference}/{title}/thread"
    const val LogCase = "support/cases/new"
    const val UssdWithdrawal = "transactions/ussd/new"
    const val PendingTransactions = "transactions/ussd/new"
    const val Subscription = "subscription"
    const val NewSubscription = "subscription/new"
    const val UpgradeSubscription = "subscription/upgrade"
    const val ChangeSubscription = "subscription/change"
    const val ExtendSubscription = "subscription/extend"
    const val USSDTokenWithdrawal = "cardlessWithdrawal/ussdtokenwithdrawal"
    const val PayWithTransfer = "transactions/paywithtransfer"
    const val PayWithTransferVirtualAccount = "transactions/paywithtransfervirtualaccount"
    const val EditPayWithTransferAccount = "transactions/editpaywithtransferaccount/{accountName}/{accountNumber}"
    const val CreatePayWithTransferAccount = "transactions/createpaywithtransferaccount"
    const val CardsTransfer = "transactions/cardsTransfer"
    const val GoKollect = "transactions/gokollect"
    const val CTGoKollect = "transactions/gokollect/cardTransfer"
    const val PWTGokollect = "transactions/gokollect/paywithtransfer"
    const val SubscriptionHistory = "subscription/history"
    const val AgentLoanRequest = "agent/loan/request"
    const val AgentLoanHistory = "agent/loan/history"
    const val OverdraftQualify = "agent/loan/overdraftQualify"
    const val Preferences = "home/notificationSettings"

    fun supportConversation(reference: String, title: String) =
        "support/cases/${reference}/${title}/thread"

    fun editPayWithTransferAccount(accountName : String?, accountNumber : String?) =
        "transactions/editpaywithtransferaccount/${accountName}/${accountNumber}"
}