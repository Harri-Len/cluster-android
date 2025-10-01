package com.cluster.screen.home

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.cluster.*
import com.cluster.R
import com.cluster.activity.UpdateActivity
import com.cluster.components.NavigationRow
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.api.AgentLoansService
import com.cluster.core.data.api.SubscriptionService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_BALANCE_INQUIRY
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_LOAN
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_MINI_STATEMENT
import com.cluster.core.data.prefs.LocalStorage.Companion.AGENT_SUBSCRIPTION
import com.cluster.core.data.prefs.LocalStorage.Companion.CHECK_HLA_TAGGING
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.PAY_WITH_TRANSFER
import com.cluster.core.data.prefs.LocalStorage.Companion.REPORT_CODE
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.debugOnly
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.packageInfo
import com.cluster.pos.Platform
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.utility.logout
import com.cluster.utility.logoutWithSettings
import com.cluster.utility.openPageById
import com.cluster.utility.showToast
import com.cluster.viewmodel.AppViewModel
import kotlinx.coroutines.coroutineScope
import java.util.*

@Composable
fun ProfileScreen(
    composeNavController: NavHostController,
    fragment: CreditClubFragment,
    preferences: SharedPreferences
) {
    val viewModel: AppViewModel = viewModel()
    val localStorage: LocalStorage by rememberBean()
    val institutionConfig: InstitutionConfig by rememberBean()
    val agent = localStorage.agent
    val context = LocalContext.current
    val subscriptionService: SubscriptionService by rememberRetrofitService()
    val agentLoanService: AgentLoansService by rememberRetrofitService()
    val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)

    LaunchedEffect(key1 = 1) {
        if(returnedList != null && returnedList.contains(AGENT_LOAN)){
            coroutineScope {
                viewModel.getActiveOverdrafts(
                    viewModel = viewModel,
                    localStorage = localStorage,
                    agentLoansService = agentLoanService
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

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        item {
            Text(
                text = agent?.agentName.orEmpty(),
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp)
                    .fillMaxSize(),
                softWrap = true,
                style = MaterialTheme.typography.h6,
                color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
            )
        }

        item {
            Text(
                text = agent?.phoneNumber.orEmpty(),
                modifier = Modifier
                    .padding(bottom = 5.dp)
                    .fillMaxSize(),
                style = MaterialTheme.typography.body1,
                color = MaterialTheme.colors.onSurface.copy(0.5f),
                textAlign = TextAlign.Center,
            )
        }

        item {
            localStorage.institutionName?.let {
                Text(
                    text = it,
                    modifier = Modifier
                        .padding(bottom = 5.dp)
                        .fillMaxSize(),
                    style = MaterialTheme.typography.body1,
                    color = MaterialTheme.colors.primary,
                    textAlign = TextAlign.Center,
                    softWrap = true
                )
            }
        }

        returnedList?.let { featureFlaggingList ->
            if(featureFlaggingList.contains(AGENT_MINI_STATEMENT)) {
                item {
                    NavigationRow(
                        title = stringResource(R.string.title_activity_basic_mini_statement),
                        titleDescription = "Stay updated with your account inflows and outflows",
                        painter = painterResource(id = R.drawable.receipt),
                        onClick = {
                            fragment.openPageById(R.id.agent_mini_statement_button)
                        }
                    )
                }
            }

            if(featureFlaggingList.contains(CHECK_HLA_TAGGING)) {
                item {
                    NavigationRow(
                        title = stringResource(R.string.online_functions),
                        titleDescription = "Tag and monitor your merchant locations",
                        painter = painterResource(id = R.drawable.account_balance),
                        onClick = {
                            context.startActivity(Intent(context, OnlineActivity::class.java))
                        }
                    )
                }
            }

            if(featureFlaggingList.contains(PAY_WITH_TRANSFER)){
                item {
                    NavigationRow(
                        title = stringResource(R.string.pay_with_transfer),
                        titleDescription = "View all pay with transfer accounts here",
                        painter = painterResource(id = R.drawable.pay_with_transfer),
                        onClick = {
                            composeNavController.navigate(Routes.PayWithTransferVirtualAccount)
                        }
                    )
                }
            }
        }

        item {
            NavigationRow(
                title = stringResource(R.string.commission),
                titleDescription = "Monitor your commission earnings",
                painter = painterResource(id = R.drawable.commision_icon),
                onClick = {
                    context.startActivity(Intent(context, CommissionsActivity::class.java))
                }
            )
        }

        item {
            NavigationRow(
                title = stringResource(R.string.pending_transactions),
                titleDescription = "Check your pending transaction status",
                painter = painterResource(id = R.drawable.pending_transactions_icon),
                onClick = {
                    composeNavController.navigate(Routes.PendingTransactions)
                }
            )
        }

        item {
            NavigationRow(
                title = stringResource(R.string.support),
                titleDescription = "Escalate support issues experienced",
                painter = painterResource(id = R.drawable.support_icon),
                onClick = {
                    composeNavController.navigate(Routes.SupportCases)
                }
            )
        }

        item {
            NavigationRow(
                title = stringResource(R.string.title_activity_faq),
                titleDescription = "Find answers to frequently asked questions",
                painter = painterResource(id = R.drawable.help),
                onClick = {
                    context.startActivity(Intent(context, FaqActivity::class.java))
                }
            )
        }

        item {
            NavigationRow(
                title = stringResource(R.string.security),
                titleDescription = "Manage your login, transaction pin and 2FA settings",
                painter = painterResource(id = R.drawable.security_icon),
                onClick = {
                    composeNavController.navigate(Routes.Security)
                }
            )
        }


        if (Platform.isPOS && Platform.deviceType != 2) {
            item {
                NavigationRow(
                    title = stringResource(R.string.update),
                    titleDescription = "Get latest app version",
                    painter = painterResource(id = R.drawable.account_balance),
                    onClick = {
                        context.startActivity(Intent(context, UpdateActivity::class.java))
                    }
                )
            }
        }

        item {
            NavigationRow(
                title = stringResource(R.string.preferences),
                titleDescription = stringResource(id = R.string.customize_your_experience_and_settings),
                painter = painterResource(id = R.drawable.preferences),
                onClick = {
                    composeNavController.navigate(Routes.Preferences)
                }
            )
        }
        item {
            NavigationRow(
                title = stringResource(id = R.string.payment_links),
                titleDescription = stringResource(id = R.string.manage_your_payment_links),
                painter = painterResource(id = R.drawable.payment_links),
                onClick = {
                    composeNavController.navigate(Routes.PaymentLinks)
                }
            )
        }

        item {
            Spacer(modifier = Modifier.height(20.dp))
        }

        debugOnly {
            item {
                Text(
                    text = "For testing purposes only",
                    modifier = Modifier.padding(start = 16.dp, bottom = 5.dp),
                    style = MaterialTheme.typography.caption,
                    color = MaterialTheme.colors.onSurface.copy(0.5f),
                )
            }
        }

        item {
            Text(
                text = "v${context.packageInfo?.versionName}. Powered by Cluster",
                modifier = Modifier.padding(start = 16.dp),
                style = MaterialTheme.typography.body1,
                color = MaterialTheme.colors.onSurface.copy(0.5f),
            )
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if(!localStorage.isLoginWithPasswordEnabled){
                            context.showToast("Logging out would redirect you to the login page but your login preference is still intact..")
                            (context as Activity).logoutWithSettings(preferences)
                        }
                        else {
                            (context as Activity).logout(preferences)
                            localStorage.fTTransactionSettings = null
                            localStorage.isSubAgent = null
                        }
                    },
            ) {
                Text(
                    stringResource(R.string.logout),
                    style = MaterialTheme.typography.h5,
                    color = MaterialTheme.colors.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun ChipButton(label: String, icon: Painter, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        modifier = Modifier
            .widthIn(max = 300.dp, min = 80.dp)
            .padding(end = 10.dp)
            .border(
                BorderStroke(
                    1.dp,
                    MaterialTheme.colors.onSurface.copy(alpha = 0.12f)
                ),
                RoundedCornerShape(15.dp),
            )
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label.uppercase(Locale.ROOT),
            color = colorResource(R.color.menuButtonTextColor),
            style = MaterialTheme.typography.caption,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}