package com.cluster.core.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AgentSettings(
    @SerialName("SettingId")
    val settingId: Int,

    @SerialName("AgentId")
    val agentId: Int? = null,

    @SerialName("Name")
    val name : String? = "",

    @SerialName("Value")
    val value : String? =  "",

    @SerialName("Code")
    val code : String? = ""
)
