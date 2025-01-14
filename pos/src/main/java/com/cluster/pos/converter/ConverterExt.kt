package com.cluster.pos.converter

import com.cluster.pos.BuildConfig
import com.cluster.pos.RemoteConnectionInfo
import com.cluster.pos.converter.model.TransactionDebitResponse
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jpos.iso.ISOException
import org.jpos.iso.ISOMsg

fun convertToHttpPayload(request : ISOMsg) : JsonElement {
    return request.toJson()
}
fun isNibssRouted(remoteConnectionInfo: RemoteConnectionInfo) : Boolean {
    return remoteConnectionInfo.host == BuildConfig.NIBBS_IP
}
fun TransactionDebitResponse.toISOMsg(isoMsg : ISOMsg): ISOMsg {
    try {
        /* Field 39: Response Code */
        if (code != null) {
            isoMsg.set(39, code)
        }
        /* Field 122: Additional Response Data (Message) */
        if (message != null) {
            isoMsg.set(122, message)
        }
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
                fields["Field$i"] = JsonPrimitive(this.getString(i))
            }
        }
    } catch (e: ISOException) {
        e.printStackTrace()
    }

    return JsonObject(fields)
}



