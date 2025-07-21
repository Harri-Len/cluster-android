package com.appzone.morefun.utils

import com.morefun.yapi.emv.EmvAidPara
import com.morefun.yapi.emv.EmvCapk


fun tlv(tag: String, value: ByteArray): String {
    val length = value.size
    val lengthHex = length.toString(16).padStart(2, '0')
    return tag + lengthHex + value.joinToString("") { "%02X".format(it) }
}

fun ByteArray.toHexString(): String =
    joinToString("") { "%02X".format(it) }

fun Int.toHexLength(): String =
    "%02X".format(this)

val String.hexBytes: ByteArray
    get() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()


fun EmvCapk.toCapkHexString(): String = buildString {
    append("9F06") // RID
    append(rid.size.toHexLength())
    append(rid.toHexString())

    append("9F22") // PK Index
    append(1.toHexLength())
    append(byteArrayOf(cA_PKIndex).toHexString())

    append("DF05") // Expiration Date
    append(capkExpDate.size.toHexLength())
    append(capkExpDate.toHexString())

    append("DF06") // Hash Algorithm Indicator
    append(1.toHexLength())
    append(byteArrayOf(cA_HashAlgoIndicator).toHexString())

    append("DF07") // PK Algorithm Indicator
    append(1.toHexLength())
    append(byteArrayOf(cA_PKAlgoIndicator).toHexString())

    append("DF02") // Modulus
    append(capkModulus.size.toHexLength())
    append(capkModulus.toHexString())

    append("DF04") // Exponent
    append(capkExponent.size.toHexLength())
    append(capkExponent.toHexString())

    append("DF03") // Checksum Hash
    append(checksumHash.size.toHexLength())
    append(checksumHash.toHexString())
}




fun EmvAidPara.toAidHexString(): String = buildString {
    append("9F06") // AID
    append(aid.size.toHexLength())
    append(aid.toHexString())

    append("9F09") // Application Version
    append(termAppVer.size.toHexLength())
    append(termAppVer.toHexString())

    append("DF11") // TAC Default
    append(taC_Default.size.toHexLength())
    append(taC_Default.toHexString())

    append("DF12") // TAC Denial
    append(taC_Denial.size.toHexLength())
    append(taC_Denial.toHexString())

    append("DF13") // TAC Online
    append(taC_Online.size.toHexLength())
    append(taC_Online.toHexString())

    append("9F1B") // Floor Limit
    append(tfL_Domestic.size.toHexLength())
    append(tfL_Domestic.toHexString())

    append("DF15") // Max Target %
    append(1.toHexLength())
    append(byteArrayOf(maxTargetPercentageInt).toHexString())

    append("9F1D") // Risk Mgmt Data
    append(riskManagement9F1D.size.toHexLength())
    append(riskManagement9F1D.toHexString())

    append("DF16") // Target %
    append(1.toHexLength())
    append(byteArrayOf(targetPercentageInt).toHexString())

    append("DF17") // DDOL
    append(ddol.size.toHexLength())
    append(ddol.toHexString())

    append("DF14") // Random unpredictable number format
    append("039F3704") // constant for 9F37 4-byte unpredictable number

    append("DF18") // Terminal floor limit exponent
    append("0131") // e.g. 0x31 = 49

    append("9F7B") // CVM required limit
    append("06")
    append("000000002000")

    append("DF19") // RFCVM limit
    append(rfcvmLimit.size.toHexLength())
    append(rfcvmLimit.toHexString())

    append("DF20") // Offline threshold
    append(thresholdValueDomestic.size.toHexLength())
    append(thresholdValueDomestic.toHexString())

    append("DF21") // Contactless floor limit
    append("06")
    append("000000100000")
}

