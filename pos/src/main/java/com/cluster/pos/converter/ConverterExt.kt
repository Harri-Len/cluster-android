package com.cluster.pos.converter

import com.cluster.pos.RemoteConnectionInfo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jpos.iso.ISOException
import org.jpos.iso.ISOMsg

fun convertToHttpPayload(request : ISOMsg) : JsonElement {
    return request.toJson()
}
fun isNibbsRouted(remoteConnectionInfo: RemoteConnectionInfo) : Boolean {
    return remoteConnectionInfo.host == "196.6.103.18"
}

@Serializable
data class TransactionDebitResponse(
    @SerialName("Code")
    val code : String?,
    @SerialName("Message")
    val message : String?,
    @SerialName("IsSuccessful")
    val isSuccessful : Boolean
)


fun TransactionDebitResponse.toISOMsg(): ISOMsg {
    val isoMsg = ISOMsg()
    try {
        // Assuming that the MTI for a debit transaction response is "0210"
        isoMsg.mti = "0210"

        // Field 39: Response Code
        if (code != null) {
            isoMsg.set(39, code)
        }

        // Field 122: Additional Response Data (Message)
        if (message != null) {
            isoMsg.set(122, message)
        }

        // Field 48: Additional Data (IsSuccessful)
        isoMsg.set(48, if (isSuccessful) "Y" else "N")
    } catch (e: ISOException) {
        e.printStackTrace()
    }
    return isoMsg
}


fun ISOMsg.toJson(): JsonElement {
    val fields = mutableMapOf<String, JsonPrimitive>()

    try {
        fields["MTI"] = JsonPrimitive(this.mti ?: "")
        for (i in 1..this.maxField) {
            if (this.hasField(i)) {
                fields[i.toString()] = JsonPrimitive(this.getString(i))
            }
        }
    } catch (e: ISOException) {
        e.printStackTrace()
    }

    return JsonObject(fields)
}


