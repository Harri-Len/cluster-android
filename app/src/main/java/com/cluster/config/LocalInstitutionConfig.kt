package com.cluster.config

import android.content.Context
import androidx.compose.ui.text.toLowerCase
import com.cluster.BuildConfig
import com.cluster.R
import com.cluster.core.config.*
import com.cluster.core.data.prefs.LocalStorage.Companion.AIRTIME_TOPUP
import com.cluster.core.data.prefs.LocalStorage.Companion.BILLS_PAYMENT
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.COLLECTION
import com.cluster.core.data.prefs.LocalStorage.Companion.CROSS_BANK_TOKEN_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.DEPOSIT
import com.cluster.core.data.prefs.LocalStorage.Companion.FUNDS_TRANSFER_COMMERCIAL_BANK
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.LOCAL_FUNDS_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.NOTHING
import com.cluster.core.data.prefs.LocalStorage.Companion.OTHER_BANK_CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.PAY_WITH_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.REGISTRATION
import com.cluster.core.data.prefs.LocalStorage.Companion.SAME_BANK_CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.TOKEN_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.type.TransactionType
import com.cluster.core.type.toTransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toReportUserTypeName
import com.cluster.core.util.delegates.toUserTypeName
import com.cluster.core.util.localStorage

/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 17/10/2019.
 * Appzone Ltd
 */
class LocalInstitutionConfig private constructor(
    override var name: String,
    override var hasOnlineFunctions: Boolean,
    override var hasHlaTagging: Boolean,
    override var transactionTypes: List<TransactionType>,
    override val flows: FlowConfig,
    override var categories: CategoryConfig,
    override val bankAccountNumberLength: Int,
) : InstitutionConfig, CreditClubActivity() {
    companion object {
        fun create(context: Context): LocalInstitutionConfig {
            val preferences by lazy { context.getSharedPreferences("JSON_STORAGE", 0) }
            val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = preferences, prefKey = USER_TYPE)
            var transactionTypes = ""
            if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
                val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
                transactionTypes = userType.toReportUserTypeName()
            }

            val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)
            val reportTransactionList : MutableList<String> = ArrayList()
            if(returnedList.isNullOrEmpty()){
                reportTransactionList.add(NOTHING)
            } else {
                val currentFeatureList = arrayListOf (
                    PAY_WITH_TRANSFER,
                    CARD_TRANSFER,
                    DEPOSIT,
                    TOKEN_WITHDRAWAL,
                    CARD_WITHDRAWAL,
                    AIRTIME_TOPUP,
                    BILLS_PAYMENT,
                    FUNDS_TRANSFER_COMMERCIAL_BANK,
                    LOCAL_FUNDS_TRANSFER,
                    COLLECTION,
                    CROSS_BANK_TOKEN_WITHDRAWAL,
                    REGISTRATION
                )
                if(returnedList.contains(SAME_BANK_CARD_TRANSFER) || returnedList.contains(OTHER_BANK_CARD_TRANSFER)){
                    returnedList.add(CARD_TRANSFER)
                }
                currentFeatureList.forEach { currentList ->
                    if(returnedList.contains(currentList)){
                        currentList.let {
                            if(it == CARD_WITHDRAWAL) {
                                TransactionType.POSCashOut.label = transactionTypes
                            }
                            reportTransactionList.add(it.toTransactionType())
                        }
                    }
                }
            }
            val resources = context.resources
            val config = LocalInstitutionConfig(
                hasOnlineFunctions = true,
                hasHlaTagging = resources.getBoolean(R.bool.hla_enabled),
                name = resources.getString(R.string.institution_name),
                categories = CategoryConfig(
                    loans = resources.getBoolean(R.bool.category_loan),
                    customers = resources.getBoolean(R.bool.category_customer),
                    subscriptions = true,
                ),
                transactionTypes = reportTransactionList.let{ reportTypeList ->
                    reportTypeList.run {
                        map {
                            TransactionType.valueOf(it)
                        }
                    }
                },
                bankAccountNumberLength = 10,
                flows = FlowConfig(),
            )

            config.flows.run {
                if (resources.getBoolean(R.bool.flow_token_withdrawal)) {
                    tokenWithdrawal = TokenWithdrawalConfig(
                        customerPin = resources.getBoolean(R.bool.token_withdrawal_customer_pin),
                        externalToken = resources.getBoolean(R.bool.token_withdrawal_external_token),
                    )
                }

                if (resources.getBoolean(R.bool.flow_token_withdrawal)) {
                    accountOpening = AccountOpeningConfig(
                        products = resources.getBoolean(R.bool.account_opening_products),
                    )
                }

                if (resources.getBoolean(R.bool.flow_bvn_update)) {
                    bvnUpdate = Any()
                }

                if (resources.getBoolean(R.bool.flow_customer_pin_change)) {
                    customerPinChange = Any()
                }

                if (resources.getBoolean(R.bool.flow_wallet_opening)) {
                    walletOpening = AccountOpeningConfig()
                }

                if (resources.getBoolean(R.bool.flow_customer_balance)) {
                    customerBalance = Any()
                }

                if (resources.getBoolean(R.bool.flow_airtime)) {
                    airtime = Any()
                }

                if (resources.getBoolean(R.bool.collections_enabled)) {
                    collectionPayment = Any()
                }

                if (resources.getBoolean(R.bool.bill_payment_enabled)) {
                    billPayment = Any()
                }

                if (resources.getBoolean(R.bool.flow_ussd_withdrawal)) {
                    ussdWithdrawal = Any()
                }

                if (resources.getBoolean(R.bool.flow_get_a_loan)) {
                    getALoan = Any()
                }
            }

            // Manual overrides for creditclub variant
            if (BuildConfig.FLAVOR == "creditclub") {
                val institutionCode = context.localStorage.institutionCode
                val isTcfBank = institutionCode == "100568" || institutionCode == "100309"
                val isSterlingBank = institutionCode == "100567"

                config.name = when (institutionCode) {
                    "100567" -> "Sterling Bank"
                    "100568", "100309" -> "TCF MFB"
                    else -> "My Bank"
                }

                if (isTcfBank) {
                    config.categories = config.categories.copy(loans = false)
                    config.hasHlaTagging = false
                    config.hasOnlineFunctions = false
                    config.flows.bvnUpdate = null
                }

                if (isSterlingBank) {
                    config.flows.billPayment = null
                }
            }

            return config
        }
    }

}