package com.cluster.pos.helpers

val CardPaymentAIDConverter = hashMapOf<String, String>(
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

val CardTypeAIDConverter = hashMapOf<String, String>(
    "A0000000032020" to "VISA",
    "A0000000032010" to "VISA",
    "A0000004540010" to "ETRANZACT",
    "A0000004540011" to "ETRANZACT",
    "A0000000042203" to "MASTERCARD",
    "A0000000041010" to "MASTERCARD",
    "A0000000031010" to "VISA",
    "A0000000044010" to "MASTERCARD",
    "A0000000041030" to "MASTERCARD",
    "A0000000046000" to "MASTERCARD",
    "A0000000043060" to "MASTERCARD",
    "A0000000042010" to "MASTERCARD",
    "A0000000043010" to "MASTERCARD",
    "A0000000045010" to "MASTERCARD",
    "A0000003710001" to "VERVE",
    "A000000891010101" to "AFRIGOPAY",
    "A000000891010102" to "AFRIGOPAY",
    "A000000891010103" to "AFRIGOPAY",
    "A000000891010104" to "AFRIGOPAY"
)