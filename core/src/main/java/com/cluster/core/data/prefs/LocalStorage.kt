package com.cluster.core.data.prefs

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.cluster.core.data.model.AgentInfo
import com.cluster.core.data.model.AgentLoanEligibility
import com.cluster.core.data.model.AuthResponse
import com.cluster.core.data.model.NetworkMeasurement
import com.cluster.core.data.model.PendingTransaction
import com.cluster.core.util.delegates.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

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
    var agentCurrentAddress : String? by valueStore(AGENT_CURRENT_ADDRESS, "")
    var authorizationToken: String? by valueStore(AUTH_TOKEN)
    var lastLogin : String? by valueStore(LAST_LOGIN)
    var institutionName: String? by valueStore(INSTITUTION_NAME)
    var institutionLogo: String? by valueStore(INSTITUTION_LOGO)
    var agentAccountNumber: String? by valueStore(AGENT_ACCOUNT_NUMBER)
    var agentBankName: String? by valueStore("AGENT_GK_BANK_NAME")
    var agentGKAccountNumber: String? by valueStore("AGENT_GK_ACCOUNT_NUMBER")
    var agentGKBankName: String? by valueStore(AGENT_BANK_NAME)
    var fTTransactionSettings : String? by valueStore(FT_TRANSACTION_SETTING)
    val authResponse: AuthResponse? by jsonStore(KEY_AUTH, AuthResponse.serializer(), defaultJson)
    var isSubAgent : String? by valueStore(IS_SUB_AGENT)
    var agent: AgentInfo? by jsonStore(AGENT_INFO, AgentInfo.serializer(), defaultJson)
    var transactionSequenceNumber: Long by longStore("transaction_sequence_number", 1)
    var deviceNumber: Int by intStore("device_number", 0)
    var agentLoanEligibility: AgentLoanEligibility? by jsonStore(
        "loan",
        AgentLoanEligibility.serializer(),
        defaultJson
    )
    var networkMeasurement by jsonMutableListStore<NetworkMeasurement>(
        "MOBILE_TRACKER",
        defaultJson
    )

    var pendingTransaction by jsonMutableListStore<PendingTransaction>(
        "pending_transaction",
        defaultJson
    )

    var isNfcEnabledOrDisabled: Boolean by booleanStore("enable_nfc", false)
    var isNotificationSoundEnabledOrDisabled: Boolean by booleanStore("notification_sound", false)
    var isEmailPreferenceEnabledOrDisabled: Boolean by booleanStore("new_email_preference_5", false)
    var surveyTitle : String by valueStore("Survey_Title", "")
    var allowCancellation : Boolean by booleanStore("allowCancellation", false)
    var isLoginWithPasswordEnabled : Boolean by booleanStore("login_with_password", true)

    fun getString(key: String): String? = getString(key, null)

    fun putString(key: String, value: String?) = edit { putString(key, value) }

    companion object {
        private const val KEY_AUTH = "CACHE_AUTH_KEY"
        const val INSTITUTION_CODE = "INSTITUTION_CODE"
        const val AGENT_PHONE = "AGENT_PHONE"
        const val AGENT_INFO = "AGENT_INFO"
        const val SESSION_ID = "SESSION_ID"
        const val USSD_CHANNEL = "USSD"
        const val MOBILE_CHANNEL = "MOBILE"
        const val AUTH_TOKEN = "AUTH_TOKEN"
        const val LAST_LOGIN = "LAST_LOGIN"
        const val INSTITUTION_NAME = "INSTITUTION NAME"
        const val INSTITUTION_LOGO = "INSTITUTION LOGO"
        const val AGENT_ACCOUNT_NUMBER = "AGENT ACCOUNT NUMBER"
        const val AGENT_BANK_NAME = "AGENT BANK NAME"
        const val FT_TRANSACTION_SETTING = "FT_TRANSACTION_SETTING"
        const val JSON_STORAGE = "JSON_STORAGE"
        const val AGENT_CURRENT_ADDRESS = "AGENT_CURRENT_ADDRESS"

        const val SuccessCount = "SUCCESS_COUNT"
        const val NoInternetCount = "NO_INTERNET_COUNT"
        const val NoResponseCount = "NO_RESPONSE_COUNT"
        const val ErrorResponseCount = "ERROR_RESPONSE_COUNT"
        const val RequestCount = "REQUEST_COUNT"
        const val IS_SUB_AGENT = "IS_SUB_AGENT"

        //CODES FOR RESPECTIVE TRANSACTION TYPES
        const val CHARGE_BACK = "CHB"
        const val CARD_WITHDRAWAL = "CWT"
        const val PAY_WITH_TRANSFER = "PWT"
        const val CARD_TRANSFER = "CTR"
        const val OTHER_BANK_CARD_TRANSFER = "OBCT"
        const val SAME_BANK_CARD_TRANSFER = "SBCT"
        const val DEPOSIT = "DPS"
        const val TOKEN_WITHDRAWAL = "TWT"
        const val AIRTIME_TOPUP = "ATP"
        const val BILLS_PAYMENT = "BPM"
        const val FUNDS_TRANSFER_COMMERCIAL_BANK = "IFT"
        const val LOCAL_FUNDS_TRANSFER = "LFT"
        const val COLLECTION = "COL"
        const val GOKOLLECT = "GOK"
        const val CROSS_BANK_TOKEN_WITHDRAWAL = "IBTW"
        const val REGISTRATION = "ACC"
        const val CARD_BALANCE_INQUIRY = "CBL"
        const val AGENT_LOAN = "AGL"
        const val AGENT_SUBSCRIPTION = "SUB"
        const val AGENT_BALANCE_INQUIRY = "BEQ"
        const val AGENT_MINI_STATEMENT = "MST"
        const val CHECK_HLA_TAGGING = "HLT"
        const val REPORT_CODE = "RPT"
        const val CUSTOMER_BALANCE_INQUIRY = "CBE"
        const val NFC = "T2P"
        const val LWP = "LWP"
        const val TC = "T&C"
        const val NOTHING = "Nothing"
        const val INSTITUTION_FEATURES = "institution_features"
        const val USER_TYPE = "user_type"
    }
}

private fun LocalStorage.newTransactionSequenceNumber(): String {
    return "${transactionSequenceNumber++}".padStart(8, '0')
}

fun LocalStorage.newTransactionReference(): String {
    return "${agent!!.agentCode}${newTransactionSequenceNumber()}"
}