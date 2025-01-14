package com.cluster.pos.helpers

val CardPaymentAIDConverter = hashMapOf(
    "A0000000032020" to "VISA",
    "A0000000032010" to "VISA Debit",
    "A0000004540010" to "Etranzact Genesis Card",
    "A0000004540011" to "Etranzact Genesis Card",
    "A0000000042203" to "MasterCard US",
    "A0000000041010" to "MasterCard",
    "A0000000031010" to "VISA Debit",
    "A0000000044010" to "MasterCard",
    "A0000000041030" to "MasterCard",
    "A0000000046000" to "MasterCard Specific",
    "A0000000043060" to "MasterCard Specific",
    "A0000000042010" to "MasterCard Specific",
    "A0000000043010" to "MasterCard Specific",
    "A0000000045010" to "MasterCard Specific",
    "A0000003710001" to "InterSwitch Verve Card",
    "A000000891010101" to "AfrigoPay Debit",
    "A000000891010102" to "AfrigoPay Credit",
    "A000000891010103" to "AfrigoPay Prepaid",
    "A000000891010104" to "AfrigoPay Virtual"
)

val CardTransactionStatusCodeConverter = hashMapOf(
    "00" to "Successful",
    "06" to "Failed",
    "24" to "Pending",
    "25" to "Pending",
    "XX" to "Not Found"
)

val TransactionMessageStatusCodeConverter = hashMapOf(
    "00" to "Transaction Successful",
    "06" to "Transaction Failed",
    "24" to "Transaction Pending",
    "25" to "Transaction Pending",
    "XX" to "Not Found"
)

val EODReportStatusCodeConverter = hashMapOf(
    "00" to "APPROVED",
    "06" to "FAILED",
    "24" to "PENDING",
    "25" to "PENDING",
    "XX" to "PENDING"
)