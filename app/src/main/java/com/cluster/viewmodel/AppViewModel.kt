package com.cluster.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.core.data.api.AgentLoansService
import com.cluster.core.data.api.SubscriptionService
import com.cluster.core.data.model.*
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.safeRunIO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant

class AppViewModel : ViewModel() {
    val notificationList = MutableStateFlow<List<Notification>>(emptyList())
    val notificationCount = notificationList.map { it.size }
    val caseDetails = mutableStateOf<List<CaseDetail>>(emptyList())
    val fcmToken = mutableStateOf("")
    val sessionTimedOut = MutableLiveData(false)

    // Subscriptions
    val validityPeriodCheck = MutableStateFlow(0)
    val daysToExpiry = MutableStateFlow(0)
    val isSubActive = MutableStateFlow(false)
    val activeSubscription = MutableStateFlow<Subscription?>(null)
    val subscriptionMilestones = MutableStateFlow<List<SubscriptionMilestone>>(emptyList())
    val subscriptionHistory = MutableStateFlow<List<Subscription>>(emptyList())
    val subscriptionPlans = MutableStateFlow<List<SubscriptionPlan>>(emptyList())
    val planDaysToExpire: Flow<Long?> = activeSubscription.map {
        if (it == null) {
            return@map null
        }
        Duration.between(Instant.now(), it.expiryDate).toDays()
    }

    private suspend fun loadActiveSubscription(
        subscriptionService: SubscriptionService,
        localStorage: LocalStorage,
    ) {
        val (subscription) = safeRunIO {
            subscriptionService.getActiveSubscription(
                institutionCode = localStorage.institutionCode,
                agentPhoneNumber = localStorage.agentPhone,
            )
        }
        if (subscription?.data != null) {
            activeSubscription.value = subscription.data!!
        }
    }

    private suspend fun loadMilestones(
        subscriptionService: SubscriptionService,
        subscriptionId: Long,
    ) {
        val result = safeRunIO {
            subscriptionService.getMilestonesBySubscriptionId(
                subscriptionId = subscriptionId,
            )
        }
        if (result.data?.data != null) {
            subscriptionMilestones.value = result.data!!.data!!
        }
    }

    suspend fun loadSubscriptionData(
        subscriptionService: SubscriptionService,
        localStorage: LocalStorage,
    ) {
        loadActiveSubscription(
            subscriptionService = subscriptionService,
            localStorage = localStorage,
        )
        val subscriptionId = activeSubscription.value?.id
        if (subscriptionId != null) {
            loadMilestones(
                subscriptionService = subscriptionService,
                subscriptionId = subscriptionId.toLong(),
            )
        }
    }

    suspend fun getActiveOverdrafts(
        viewModel: AppViewModel,
        localStorage: LocalStorage,
        agentLoansService: AgentLoansService
    ){
        val(agentLoanOverdraft) = safeRunIO {
            agentLoansService.getActiveOverdraft(
                institutionCode = localStorage.institutionCode!!,
                phoneNumber = localStorage.agentPhone!!
            )
        }
        if (agentLoanOverdraft?.data != null){
            viewModel.agentLoanOverdraft.value = agentLoanOverdraft.data!!
        }
    }

    suspend fun getFTTwoFAStatus(
        localStorage: LocalStorage,
        authRepo : AuthenticationServiceRepository,
        dialogProvider: DialogProvider
    ) : Boolean {
        val (response, error) =  authRepo.getAgentSettings(
            agentCode = localStorage.agent?.agentCode!!,
            authorization =  "Bearer ${localStorage.authorizationToken}",
        )

        if (error != null){
            dialogProvider.showError("Could not retrieve agent settings")
        }
        if (response?.isUssdSuccess() == true){
            val value = response.data?.find { it["Code"] == "LFT"}?.value.toString().split(",")
            if (value.isNotEmpty() && value.size == 2){
                localStorage.fTTransactionSettings =  "true"
            }
            if (value.isNotEmpty() && value.size == 1){
                localStorage.fTTransactionSettings =  "false"
            }

        }
        return localStorage.fTTransactionSettings.toBoolean()
    }
    // Agent loan
    val agentLoan = MutableStateFlow<AgentLoanEligibility?>(null)
    val agentLoanHistory = MutableStateFlow<List<AgentLoanRecord>>(emptyList())
    val agentLoanOverdraft = MutableStateFlow<AgentLoanActiveOverdraftResponse?>(null)
}