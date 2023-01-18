package com.cluster.screen.home

import android.content.SharedPreferences
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.cluster.Routes
import com.cluster.components.BottomNavScreens
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.delegates.getArrayList
import com.cluster.viewmodel.AppViewModel
import com.cluster.viewmodel.ProvideViewModelStoreOwner


fun NavGraphBuilder.homeRoutes(
    institutionConfig: InstitutionConfig,
    homeNavController: NavHostController,
    composeNavController: NavHostController,
    fragment: CreditClubFragment,
    preferences: SharedPreferences,
    appViewModel: AppViewModel
) {
    val returnedList = getArrayList("institution_features", preferences)
    composable(BottomNavScreens.Home.route) {
        val agentODValue = appViewModel.agentLoanOverdraft.collectAsState()
        val returnedODValues = agentODValue.value
        ProvideViewModelStoreOwner(
            viewModelStoreOwner = fragment.requireActivity(),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                BalanceCard()
                if(returnedList != null) {
                    if (returnedList.contains("AGL") && returnedODValues != null) {
                        AgentOverDraftDashboard(
                            onShowHistory = {
                                composeNavController.navigate(Routes.AgentLoanHistory)
                            }
                        )
                    }
                    else if(returnedList.contains("AGL") && returnedODValues == null) {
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
    composable(BottomNavScreens.Customer.route) {
        CustomerScreen(
            fragment = fragment,
            institutionConfig = institutionConfig,
            preferences = preferences
        )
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
}