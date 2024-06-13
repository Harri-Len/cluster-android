package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AgentSettings(
    @SerialName("SettingID")
    val settingId: Int,

    @SerialName("AgentID")
    val agentId: Int? = null,

    @SerialName("Name")
    val name : String? = "",

    @SerialName("Value")
    val value : String? =  "",

    @SerialName("Code")
    val code : String? = ""
) {
    operator fun get(s: String): Any {
        return when (s) {
            "SettingID" -> settingId
            "AgentID" -> agentId ?: -1
            "Name" -> name ?: ""
            "Value" -> value ?: ""
            "Code" -> code ?: ""
            else -> throw IllegalArgumentException("Property not found: $s")
        }
    }
}

@Serializable
data class AdditionalInformation (
    @SerialName("Payload")
    val payload : String? = null
)

@Serializable
data class AgentSettingsRequests(
    @SerialName("Type")
    val type : String?,
    @SerialName("Value")
    val value : String?,
    @SerialName("AdditionalInformation")
    val additionalInformation : AdditionalInformation? = null
)

@Serializable
data class TwoFASettings(
    @SerialName("TwoFactorEnabled")
    val twoFactorEnabled : Boolean
)

@Serializable
data class ValidateAgentPin(
    @SerialName("Pin")
    val pin : String = ""
)

@Serializable
data class ResetTransactionPin(
    @SerialName("NewPin")
    val newPin : String = "",
    @SerialName("ConfirmNewPin")
    val confirmNewPin : String = ""
)

