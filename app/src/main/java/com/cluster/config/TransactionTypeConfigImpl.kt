package com.cluster.config

import android.content.Context
import android.content.SharedPreferences
import com.cluster.core.config.TransactionTypeConfig
import com.cluster.core.data.prefs.LocalStorage.Companion.AIRTIME_TOPUP
import com.cluster.core.data.prefs.LocalStorage.Companion.BILLS_PAYMENT
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.COLLECTION
import com.cluster.core.data.prefs.LocalStorage.Companion.CROSS_BANK_TOKEN_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.DEPOSIT
import com.cluster.core.data.prefs.LocalStorage.Companion.FUNDS_TRANSFER_COMMERCIAL_BANK
import com.cluster.core.data.prefs.LocalStorage.Companion.GOKOLLECT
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
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.delegates.retrieveHashMap
import com.cluster.core.util.delegates.toReportUserTypeName

class TransactionTypeConfigImpl(
    context: Context,
    private val preference: SharedPreferences = context.getSharedPreferences("JSON_STORAGE", 0),
) : TransactionTypeConfig {
    override fun getTransactionType(): List<TransactionType> {
        val retrievedFeatureCodeAndUserType = retrieveHashMap(pref = preference, prefKey = USER_TYPE)
        var transactionTypes = ""
        if(retrievedFeatureCodeAndUserType.containsKey(CARD_WITHDRAWAL)) {
            val userType = retrievedFeatureCodeAndUserType[CARD_WITHDRAWAL]
            transactionTypes = userType.toReportUserTypeName()
        }
        val returnedTransactionList = getArrayList("institution_features", prefs = preference )
        val reportTransactionList : MutableList<String> = ArrayList()
        if(returnedTransactionList.isNullOrEmpty()){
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
                REGISTRATION,
                GOKOLLECT
            )
            if(returnedTransactionList.contains(SAME_BANK_CARD_TRANSFER) || returnedTransactionList.contains(
                    OTHER_BANK_CARD_TRANSFER
                )){
                returnedTransactionList.add(CARD_TRANSFER)
            }
            currentFeatureList.forEach { currentList ->
                if(returnedTransactionList.contains(currentList)){
                    currentList.let {
                        if(it == CARD_WITHDRAWAL) {
                            TransactionType.POSCashOut.label = transactionTypes
                        }
                        reportTransactionList.add(it.toTransactionType())
                    }
                }
            }
        }
        return reportTransactionList.let { reportTypeList ->
            reportTypeList.run {
                map {
                    TransactionType.valueOf(it)
                }
            }
        }
    }

}