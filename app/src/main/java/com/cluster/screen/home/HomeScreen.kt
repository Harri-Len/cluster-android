package com.cluster.screen.home

import android.annotation.SuppressLint
import android.app.Activity
import android.content.SharedPreferences
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.authentication.AuthViewModel
import com.cluster.authentication.AuthenticationServiceRepository
import com.cluster.components.BottomNavScreens
import com.cluster.components.HomeAppBar
import com.cluster.components.SubMenuBottomNavigation
import com.cluster.components.currentRoute
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.api.AgentLoansService
import com.cluster.core.data.api.AuthenticationService
import com.cluster.core.data.api.SubscriptionService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.FUNDS_TRANSFER_COMMERCIAL_BANK
import com.cluster.core.data.prefs.LocalStorage.Companion.LOCAL_FUNDS_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.REPORT_CODE
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.delegates.getArrayList
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.cluster.ui.rememberRetrofitService
import com.cluster.utility.openPageById
import com.cluster.viewmodel.AppViewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.*

@SuppressLint("UnusedMaterialScaffoldPaddingParameter")
@Composable
fun  HomeScreen(
    mainNavController: NavController,
    composeNavController: NavHostController,
    fragment: CreditClubFragment,
    preferences: SharedPreferences,
    viewModel: AppViewModel
) {
    val context = LocalContext.current
    var backPressedOnce by remember { mutableStateOf(false)}
    val scope = rememberCoroutineScope()
    val returnedList = getArrayList("institution_features", preferences)
    val returnedODValues = viewModel.agentLoanOverdraft.collectAsState()
    val frequentlyUsedView = returnedODValues.value
    val scrollState = rememberScrollState()
    val composableRouteFunctionIds = remember {
        mapOf(
            R.id.reset_transaction_pin to Routes.Security,
            R.id.agent_change_pin_button to Routes.PinChange,
            R.id.change_password_button to Routes.ChangePassword,
            R.id.funds_transfer_button to Routes.FundsTransfer,
            R.id.fn_support to Routes.SupportCases,
            R.id.ussd_withdrawal_button to Routes.UssdWithdrawal,
            R.id.fn_pending_transactions to Routes.PendingTransactions,
            R.id.fn_subscription to Routes.Subscription,
            R.id.card_transfer_button to Routes.CardsTransfer,
            R.id.gokollect_button to Routes.GoKollect,
            R.id.pay_with_transfer_button to Routes.PayWithTransfer
        )
    }
    val localStorage: LocalStorage by rememberBean()
    val subscriptionService: SubscriptionService by rememberRetrofitService()
    val agentLoansService : AgentLoansService by rememberRetrofitService()
    val institutionConfig: InstitutionConfig by rememberBean()
    val authenticationService : AuthenticationService by rememberRetrofitService()
    val authRepo = AuthenticationServiceRepository(authenticationService)
    val authViewModel : AuthViewModel = viewModel()
    val dialogProvider by rememberDialogProvider()
    val homeNavController = rememberNavController()
    val scaffoldState = rememberScaffoldState()
    val bottomNavigationItems = remember {
        buildList {
            add(BottomNavScreens.Home)
            if (returnedList != null) {
                if(returnedList.contains(REPORT_CODE)){ add(BottomNavScreens.Reports) }
            }
            add(BottomNavScreens.Transactions)
            if (institutionConfig.categories.loans) {
                add(BottomNavScreens.Loans)
            }
            add(BottomNavScreens.Profile)
        }
    }
    val currentRoute = currentRoute(homeNavController)
    val greetingMessage = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..11 -> "Good Morning"
            in 12..15 -> "Good Afternoon"
            in 16..23 -> "Good Evening"
            else -> "Good Day"
        }
    }
    val title = when (currentRoute) {
        BottomNavScreens.Transactions.route -> stringResource(BottomNavScreens.Transactions.stringRes)
        BottomNavScreens.Loans.route -> stringResource(BottomNavScreens.Loans.stringRes)
        BottomNavScreens.Reports.route -> stringResource(id = BottomNavScreens.Reports.stringRes)
        BottomNavScreens.Profile.route -> ""
        else -> greetingMessage
    }

    LaunchedEffect(key1 = 2) {
        if(returnedList != null && returnedList.contains("AGL")){
            coroutineScope {
                viewModel.getActiveOverdrafts(
                    viewModel = viewModel,
                    localStorage = localStorage,
                    agentLoansService = agentLoansService
                )
            }
        }
        if (institutionConfig.categories.subscriptions) {
            coroutineScope {
                viewModel.loadSubscriptionData(
                    subscriptionService = subscriptionService,
                    localStorage = localStorage,
                )
            }
        }
    }

    LaunchedEffect(Unit){
        if(returnedList != null && (returnedList.contains(LOCAL_FUNDS_TRANSFER) || returnedList.contains(FUNDS_TRANSFER_COMMERCIAL_BANK))) {
            if (localStorage.fTTransactionSettings == null) {
                authViewModel.getFTTwoFAStatus(
                    localStorage, authRepo, dialogProvider
                )
            }
        }
    }

    BackHandler {
        if (backPressedOnce) {
            (context as Activity).finish()
        } else {
            backPressedOnce = true
            Toast.makeText(
                context,
                "Press back again to exit",
                Toast.LENGTH_SHORT
            ).show()
            scope.launch {
                delay(2_000)
                backPressedOnce = false
            }
        }
    }

    Scaffold(
        scaffoldState = scaffoldState,
        topBar = {
            HomeAppBar(
                mainNavController = mainNavController,
                title = title,
                navigationIcon = {
                    if (currentRoute != BottomNavScreens.Profile.route) {
                        IconButton(onClick = {
                            homeNavController.navigate(BottomNavScreens.Profile.route) {
                                launchSingleTop = true
                                popUpTo(BottomNavScreens.Home.route) {
                                    inclusive = false
                                }
                            }
                        }) {
                            Icon(
                                Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colors.primary.copy(0.52f)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = { SubMenuBottomNavigation(homeNavController, bottomNavigationItems) },
        backgroundColor = colorResource(R.color.menuBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .weight(1f),
            ) {
                NavHost(
                    homeNavController,
                    startDestination = BottomNavScreens.Home.route
                ) {
                    homeRoutes(
                        institutionConfig = institutionConfig,
                        homeNavController = homeNavController,
                        composeNavController = composeNavController,
                        fragment = fragment,
                        preferences = preferences,
                        appViewModel = viewModel
                    )
                }
            }

            if (currentRoute == BottomNavScreens.Home.route && frequentlyUsedView == null) {
                FrequentlyUsed(onItemClick = {
                    if (composableRouteFunctionIds.containsKey(it)) {
                        composeNavController.navigate(composableRouteFunctionIds[it]!!)
                    } else {
                        fragment.openPageById(it)
                    }
                })
            }

            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            )
        }
    }
}
