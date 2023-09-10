package com.cluster.core.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cluster.core.data.model.AgentInfo
import com.cluster.core.data.model.AgentLoanEligibility
import com.cluster.core.data.model.AgentSettings
import com.cluster.core.data.model.AuthResponse
import com.cluster.core.util.delegates.*
import kotlinx.serialization.json.JsonNull.serializer

/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 8/5/2019.
 * Appzone Ltd
 */
class LocalStorage(
    context: Context,
    pref: SharedPreferences = context.getEncryptedSharedPreferences("agent_0"),
) : SharedPreferences by pref {
    var cacheAuth: String? by valueStore(KEY_AUTH)
    var institutionCode: String? by valueStore(INSTITUTION_CODE)
    var agentPhone: String? by valueStore(AGENT_PHONE)
    var sessionID: String? by valueStore(SESSION_ID)
    var lastKnownLocation: String by valueStore("LAST_KNOWN_LOCATION", "0.00;0.00")
    var authorizationToken: String? by valueStore(AUTH_TOKEN)
    var lastLogin : String? by valueStore(LAST_LOGIN)
    var institutionName: String? by valueStore(INSTITUTION_NAME)
    var institutionLogo: String? by valueStore(INSTITUTION_LOGO)
    var agentAccountNumber: String? by valueStore(AGENT_ACCOUNT_NUMBER)
    var agentBankName: String? by valueStore(AGENT_BANK_NAME)
    var fTTransactionSettings : String? by valueStore(FT_TRANSACTION_SETTING)
    val authResponse: AuthResponse? by jsonStore(KEY_AUTH, AuthResponse.serializer(), defaultJson)
    var agent: AgentInfo? by jsonStore(AGENT_INFO, AgentInfo.serializer(), defaultJson)
    var agentLFTSettings : AgentSettings? by jsonStore(AGENT_LFT_SETTINGS, AgentSettings.serializer(), defaultJson)
    var agentIFTSettings : AgentSettings? by jsonStore(AGENT_IFT_SETTINGS, AgentSettings.serializer(), defaultJson)
    var transactionSequenceNumber: Long by longStore("transaction_sequence_number", 1)
    var deviceNumber: Int by intStore("device_number", 0)
    var agentLoanEligibility: AgentLoanEligibility? by jsonStore(
        "loan",
        AgentLoanEligibility.serializer(),
        defaultJson
    )
    fun getString(key: String): String? = getString(key, null)

    fun putString(key: String, value: String?) = edit { putString(key, value) }

    companion object {
        private const val KEY_AUTH = "CACHE_AUTH_KEY"
        const val INSTITUTION_CODE = "INSTITUTION_CODE"
        const val AGENT_PHONE = "AGENT_PHONE"
        const val AGENT_INFO = "AGENT_INFO"
        const val AGENT_LFT_SETTINGS = "AGENT_LFT_SETTINGS"
        const val AGENT_IFT_SETTINGS = "AGENT_IFT_SETTINGS"
        const val SESSION_ID = "SESSION_ID"
        const val FEATURE_CODE = "FEATURE_CODE"
        const val USSD_CHANNEL = "USSD"
        const val MOBILE_CHANNEL = "MOBILE"
        const val AUTH_TOKEN = "AUTH_TOKEN"
        const val LAST_LOGIN = "LAST_LOGIN"
        const val INSTITUTION_NAME = "INSTITUTION NAME"
        const val INSTITUTION_LOGO = "INSTITUTION LOGO"
        const val AGENT_ACCOUNT_NUMBER = "AGENT ACCOUNT NUMBER"
        const val AGENT_BANK_NAME = "AGENT BANK NAME"
        const val FT_TRANSACTION_SETTING = "FT_TRANSACTION_SETTING"
        const val SuccessCount = "SUCCESS_COUNT"
        const val NoInternetCount = "NO_INTERNET_COUNT"
        const val NoResponseCount = "NO_RESPONSE_COUNT"
        const val ErrorResponseCount = "ERROR_RESPONSE_COUNT"
        const val RequestCount = "REQUEST_COUNT"
    }
}

private fun LocalStorage.newTransactionSequenceNumber(): String {
    return "${transactionSequenceNumber++}".padStart(8, '0')
}

fun LocalStorage.newTransactionReference(): String {
    return "${agent!!.agentCode}${newTransactionSequenceNumber()}"
}