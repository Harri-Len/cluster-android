package com.cluster.fragment

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.fragment.findNavController
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.bumptech.glide.Glide
import com.cluster.R
import com.cluster.Routes
import com.cluster.activity.UpdateActivity
import com.cluster.clusterNavigation
import com.cluster.conversation.LocalBackPressedDispatcher
import com.cluster.core.data.api.*
import com.cluster.core.data.model.NotificationRequest
import com.cluster.core.data.prefs.AppDataStorage
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.PAY_WITH_TRANSFER
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.ui.widget.DialogConfirmParams
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.debug
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.delegates.storeBitMap
import com.cluster.core.util.packageInfo
import com.cluster.core.util.safeRunIO
import com.cluster.pos.Platform
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosPreferences
import com.cluster.screen.home.HomeScreen
import com.cluster.subscriptionNavigation
import com.cluster.ui.theme.CreditClubTheme
import com.cluster.utility.extensions.registerPWTPeriodicWorker
import com.cluster.viewmodel.AppViewModel
import com.cluster.viewmodel.ProvideViewModelStoreOwner
import com.cluster.work.PWTNotificationWorker
import com.google.accompanist.insets.ExperimentalAnimatedInsets
import com.google.accompanist.insets.ProvideWindowInsets
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.inject
import java.io.File
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

class HomeFragment : CreditClubFragment() {
    private val notificationViewModel: NotificationViewModel by activityViewModels()
    private val appViewModel: AppViewModel by activityViewModels()
    private val notificationService: NotificationService by retrofitService()
    private val subscriptionService: SubscriptionService by retrofitService()
    private val agentLoanService: AgentLoansService by retrofitService()
    private val payWithTransferService : PayWithTransferService by retrofitService()
    private val posApiService : PosApiService by retrofitService()
    private val posPreferences : PosPreferences by inject()
    private val preferences by lazy { context?.getSharedPreferences("JSON_STORAGE", 0) }
    private val appDataStorage: AppDataStorage by inject()
    private val expectedValidityPeriod = 5
    private var validityPeriod = 0
    private var daysToExpiry = 0
    private var isCurrentActive = false
    private var isAlreadyDisplayed = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val getInstitutionFeatures = getArrayList("institution_features", preferences!!)
        getInstitutionFeatures?.let {
            if(getInstitutionFeatures.contains(PAY_WITH_TRANSFER)){
                viewLifecycleOwner.lifecycleScope.launchWhenStarted {
                    handlePWTWorker()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            coroutineScope {
                updateCardBinRoute()
                checkRequirements()
            }

            coroutineScope {
                getNotifications(
                    notificationService = notificationService,
                    notificationViewModel = notificationViewModel,
                    appViewModel = appViewModel,
                    localStorage = localStorage,
                )
            }
            coroutineScope {
                appViewModel.getActiveOverdrafts(
                    viewModel = appViewModel,
                    localStorage = localStorage,
                    agentLoansService = agentLoanService
                )
            }
            if (institutionConfig.categories.subscriptions) {
                coroutineScope {
                    appViewModel.loadSubscriptionData(
                        subscriptionService = subscriptionService,
                        localStorage = localStorage,
                    )
                }
            }
            if (localStorage.institutionLogo != null) {
                coroutineScope {
                    try {
                        val institutionBitMap =
                            withContext(Dispatchers.IO) {
                                localStorage.institutionLogo.let {
                                    Glide.with(requireContext()).asBitmap()
                                        .load(it)
                                        .submit(250, 250)
                                        .get()
                                }
                            }
                        preferences?.storeBitMap(institutionBitMap, "INSTITUTION_LOGO_BITMAP")
                    } catch(e : ExecutionException){
                        debug(e.message ?: "Glide execution exception")
                        return@coroutineScope
                    }
                }
            }

            getInstitutionFeatures?.let {
                if(getInstitutionFeatures.contains(PAY_WITH_TRANSFER)){
                    coroutineScope {
                        val(response, error) = safeRunIO {
                            localStorage.authorizationToken.let {
                                payWithTransferService.getAccount(
                                    authorization = "Bearer $it"
                                )
                            }
                        }

                        if(response == null || error != null){
                            return@coroutineScope
                        }

                        if(!response.isUssdSuccess()){
                            localStorage.agentAccountNumber = null
                            localStorage.agentBankName = null
                        }

                        if(response.isUssdSuccess()){
                            localStorage.agentAccountNumber = response.data?.agentAccount
                            localStorage.agentBankName = response.data?.agentBank
                        }
                    }
                }
            }

            appViewModel.agentLoan.value = localStorage.agentLoanEligibility
        }

        viewLifecycleOwner.lifecycleScope.launch {
            getValidityPeriod(appViewModel, localStorage, subscriptionService)
            validityPeriod = appViewModel.validityPeriodCheck.value
            daysToExpiry = appViewModel.daysToExpiry.value
            isCurrentActive = appViewModel.isSubActive.value
            if(!isAlreadyDisplayed) {
                if (isCurrentActive) {
                    if (daysToExpiry <= expectedValidityPeriod) {
                        isAlreadyDisplayed = true
                        return@launch dialogProvider.showInfo("You have $daysToExpiry days remaining as your Plan validity period.")
                    }
                }
            }
            else
                return@launch
        }

        val hasPosUpdateManager = Platform.isPOS && Platform.deviceType != 2

        if (hasPosUpdateManager) {
            checkForUpdate(
                activity = requireActivity(),
                context = requireContext(),
                dialogProvider = dialogProvider,
                appDataStorage = appDataStorage,
                appConfig = appConfig,
            )
        }

        loadFcmToken(appViewModel.fcmToken)
    }

    private fun handlePWTWorker(){
        val workManager = WorkManager.getInstance(requireContext())
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        workManager.registerPWTPeriodicWorker<PWTNotificationWorker>(
            constraints = constraints,
            uniqueWorkName = "PAY_WITH_TRANSFER_NOTIFICATION"
        )
    }

    private suspend fun updateCardBinRoute(){
        try {
            localStorage.authorizationToken?.let {
                posPreferences.clearCardRoutes()
                val (response, error) = safeRunIO {
                    posApiService.getCardRoutes(
                        authorization = "Bearer $it"
                    )
                }

                if (response == null || error != null) {
                    return
                }

                if (response.isSuccessful()) {
                    posPreferences.binCardRoutes = response.data
                }

                firebaseAnalytics.logEvent("BinRouteDownload", Bundle().apply {
                    putString("agent_code", localStorage.agent?.agentCode)
                    putString("download_response", response.toString())
                    putString("phone_number", localStorage.agentPhone)
                })
            }
        } catch (e : Exception){
            firebaseAnalytics.logEvent("BinRouteDownloadException", Bundle().apply {
                putString("agent_code", localStorage.agent?.agentCode)
                putString("download_exception", e.message)
            })
        }

    }

    private fun checkRequirements() {
        if (!posPreferences.hasCardRoutes) {
            return dialogProvider.confirm(
                "We couldn't download some settings",
                "Do you want to retry?"
            ) {
                onSubmit {
                    if (it) {
                        mainScope.launch {
                            updateCardBinRoute()
                            checkRequirements()
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalAnimatedInsets::class)
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val fragmentNavController = findNavController()
        return ComposeView(inflater.context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            val viewModelStoreOwner: ViewModelStoreOwner = requireActivity()

            setContent {
                val composeNavController = rememberNavController()
                CreditClubTheme {
                    ProvideWindowInsets {
                        CompositionLocalProvider(
                            LocalBackPressedDispatcher provides requireActivity().onBackPressedDispatcher,
                        ) {
                            NavHost(
                                navController = composeNavController,
                                startDestination = Routes.Home,
                            ) {
                                composable(Routes.Home) {
                                    ProvideViewModelStoreOwner(
                                        viewModelStoreOwner = viewModelStoreOwner,
                                    ) {
                                        HomeScreen(
                                            mainNavController = fragmentNavController,
                                            composeNavController = composeNavController,
                                            fragment = this@HomeFragment,
                                            preferences = preferences!!,
                                            viewModel = appViewModel
                                        )
                                    }
                                }
                                clusterNavigation(
                                    navController = composeNavController,
                                    dialogProvider = dialogProvider,
                                    appViewModel = appViewModel,
                                    viewModelStoreOwner = viewModelStoreOwner,
                                    context = context,
                                    fragment = this@HomeFragment,
                                    preferences = preferences!!
                                )
                                if (institutionConfig.categories.subscriptions) {
                                    subscriptionNavigation(
                                        navController = composeNavController,
                                        viewModelStoreOwner = viewModelStoreOwner,
                                        context = context
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

    private suspend fun getValidityPeriod(
        viewModel: AppViewModel,
        localStorage: LocalStorage,
        subscriptionService: SubscriptionService
    ) {
        val (subscription) = safeRunIO {
            subscriptionService.getActiveSubscription(
                institutionCode = localStorage.institutionCode,
                agentPhoneNumber = localStorage.agentPhone,
            )
        }
        if (subscription?.data != null) {
            viewModel.validityPeriodCheck.value = subscription.data!!.plan.validityPeriod
            viewModel.isSubActive.value = subscription.data!!.plan.isActive
            viewModel.daysToExpiry.value = subscription.data!!.daysToExpiry
        }
    }

    private suspend fun getNotifications(
        notificationService: NotificationService,
        notificationViewModel: NotificationViewModel,
        appViewModel: AppViewModel,
        localStorage: LocalStorage
    ) {
        val (response) = safeRunIO {
            notificationService.getNotifications(
                NotificationRequest(
                    localStorage.agentPhone,
                    localStorage.institutionCode,
                    20,
                    0
                )
            )
        }
        if (response?.response != null) {
            notificationViewModel.notificationList.value = response.response!!
            notificationViewModel.totalNotification.value = response.total!!
            appViewModel.notificationList.value = response.response!!
        }
    }

    private fun Fragment.checkForUpdate(
        activity: Activity,
        dialogProvider: DialogProvider,
        appDataStorage: AppDataStorage,
        context: Context,
        appConfig: AppConfig,
    ) {
        val latestVersion = appDataStorage.latestVersion ?: return
        val currentVersion = context.packageInfo!!.versionName
        if (!latestVersion.isNewerThan(currentVersion)) {
            return
        }
        val canUpdate = latestVersion.updateIsRequired(currentVersion)
        val mustUpdate = canUpdate && latestVersion.daysOfGraceLeft() < 1
        val message = "A new version (v${latestVersion.version}) is available."
        val subtitle = when {
            canUpdate && mustUpdate -> "You need to update now"
            canUpdate -> "Kindly update within ${latestVersion.daysOfGraceLeft()} days"
            else -> "Kindly update"
        }

        val latestApkFile = appDataStorage.latestApkFile
        if (latestApkFile?.exists() == true) {
            dialogProvider.confirm(DialogConfirmParams(message, subtitle)) {
                onSubmit {
                    if (it) {
                        openApk(context, latestApkFile, appConfig)
                        if (mustUpdate) {
                            activity.finish()
                        }
                    } else if (mustUpdate) {
                        activity.finish()
                    }
                }

                onClose {
                    if (mustUpdate) {
                        activity.finish()
                    }
                }
            }
            return
        }

        dialogProvider.confirm(DialogConfirmParams(message, subtitle)) {
            onSubmit {
                if (it) {
                    val intent = Intent(context, UpdateActivity::class.java)
                    startActivity(intent)
                    if (mustUpdate) {
                        activity.finish()
                    }
                } else if (mustUpdate) {
                    activity.finish()
                }
            }

            onClose {
                if (mustUpdate) {
                    activity.finish()
                }
            }
        }
    }

    @SuppressLint("QueryPermissionsNeeded")
    private fun openApk(context: Context, apkFile: File, appConfig: AppConfig) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val uri = FileProvider.getUriForFile(
                context.applicationContext,
                appConfig.fileProviderAuthority,
                apkFile,
            )
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setDataAndType(uri, "application/vnd.android.package-archive")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

            //GRANTING THE PERMISSIONS EXPLICITLY HERE! to all possible choosers (3rd party apps):
            val resolvedInfoActivities: List<ResolveInfo> = context.packageManager
                .queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)

            for (ri in resolvedInfoActivities) {
                context.grantUriPermission(
                    ri.activityInfo.packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        } else {
            val uri = Uri.fromFile(apkFile)
            intent.setDataAndType(uri, "application/vnd.android.package-archive")
        }
        context.startActivity(
            Intent.createChooser(
                intent,
                context.resources.getText(R.string.share_receipt_to)
            ).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    private fun loadFcmToken(fcmToken: MutableState<String>, retryOnFail: Boolean = true) {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.e("Support", "Fetching FCM registration token failed", task.exception)
                if (retryOnFail) {
                    loadFcmToken(fcmToken = fcmToken, retryOnFail = false)
                }
                return@addOnCompleteListener
            }

            // Get new FCM registration token
            fcmToken.value = task.result
        }
    }

