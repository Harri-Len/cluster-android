package com.cluster.screen.home

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cluster.ReportActivity
import com.cluster.Routes
import com.cluster.components.BottomNavScreens
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.api.AgentLoansService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_BALANCE_INQUIRY
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_LOAN
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.delegates.getArrayList
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.viewmodel.AppViewModel
import com.cluster.viewmodel.ProvideViewModelStoreOwner
import kotlinx.coroutines.coroutineScope


fun NavGraphBuilder.homeRoutes(
    institutionConfig: InstitutionConfig,
    homeNavController: NavHostController,
    composeNavController: NavHostController,
    fragment: CreditClubFragment,
    preferences: SharedPreferences,
    appViewModel: AppViewModel
) {
    val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)
    composable(BottomNavScreens.Home.route) {
        val agentODValue = appViewModel.agentLoanOverdraft.collectAsState()
        val localStorage : LocalStorage by rememberBean()
        val agentLoanService : AgentLoansService by rememberRetrofitService()
        val returnedODValues = agentODValue.value
        ProvideViewModelStoreOwner(
            viewModelStoreOwner = fragment.requireActivity(),
        ) {
            LaunchedEffect(key1 = 1){
                if(returnedList != null && returnedList.contains(AGENT_LOAN)){
                    coroutineScope {
                        appViewModel.getActiveOverdrafts(
                                viewModel = appViewModel,
                                localStorage = localStorage,
                                agentLoansService = agentLoanService
                        )
                        appViewModel.agentLoanOverdraft
                    }
                }
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if(returnedList != null) {
                    if(returnedList.contains(AGENT_BALANCE_INQUIRY)) {
                        BalanceCard()
                    }
                    if (returnedList.contains(AGENT_LOAN) && returnedODValues != null) {
                        AgentOverDraftDashboard(
                            onShowHistory = {
                                composeNavController.navigate(Routes.AgentLoanHistory)
                            }
                        )
                    }
                    else if(returnedList.contains(AGENT_LOAN) && returnedODValues == null) {
                        LoanOfferSection(
                            onRequestOverdraft = {
                                composeNavController.navigate(Routes.AgentLoanRequest)
                            },
                            onShowHistory = {
                                composeNavController.navigate(Routes.AgentLoanHistory)
                            },
                            onOverdraftQualify = {
                                composeNavController.navigate(Routes.OverdraftQualify)
                            }
                        )
                    }
                }

                HomeCategoryButtons(
                    homeNavController = homeNavController,
                    institutionConfig = institutionConfig,
                    preferences = preferences
                )
            }
        }
    }
    composable(BottomNavScreens.Transactions.route) {
        TransactionsScreen(
            fragment = fragment,
            institutionConfig = institutionConfig,
            composeNavController = composeNavController,
            preferences = preferences
        )
    }
    composable(BottomNavScreens.Loans.route) {
        LoansScreen(fragment = fragment)
    }
    composable(BottomNavScreens.Profile.route) {
        ProvideViewModelStoreOwner(
            viewModelStoreOwner = fragment.requireActivity(),
        ) {
            ProfileScreen(
                composeNavController = composeNavController,
                fragment = fragment,
                preferences = preferences
            )
        }
    }
    composable(BottomNavScreens.Reports.route) {
        ProvideViewModelStoreOwner(
            viewModelStoreOwner = fragment.requireActivity(),
        ) {
            val context = LocalContext.current
            val intent = Intent(context, ReportActivity::class.java)
            context.startActivity(intent)
        }
    }
}