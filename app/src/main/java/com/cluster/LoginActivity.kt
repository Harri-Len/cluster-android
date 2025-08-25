package com.cluster

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.widget.Toast
import androidx.core.content.edit
import androidx.databinding.library.BuildConfig
import coil.imageLoader
import coil.request.ImageRequest
import com.cluster.core.data.CreditClubSurveyClient
import com.cluster.core.data.TRANSACTIONS_CLIENT
import com.cluster.core.data.api.*
import com.cluster.core.data.model.LoginRequest
import com.cluster.core.data.model.SurveyQuestion
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.USER_TYPE
import com.cluster.core.data.request.SurveySubmissionRequest
import com.cluster.core.data.response.isSuccessful
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.getLatestVersion
import com.cluster.core.util.*
import com.cluster.core.util.delegates.addItemToList
import com.cluster.core.util.delegates.deleteArrayList
import com.cluster.core.util.delegates.jsonStore
import com.cluster.core.util.delegates.saveHashMap
import com.cluster.databinding.ActivityLoginBinding
import com.cluster.pos.*
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosDatabase
import com.cluster.pos.extension.posConfig
import com.cluster.pos.extension.posParameter
import com.cluster.pos.model.NewPosTenant
import com.cluster.pos.models.mapper.convertToPosNotificationModel
import com.cluster.pos.util.executePosNotificationTransaction
import com.cluster.ui.SurveyDialog
import com.cluster.ui.dataBinding
import com.google.firebase.ktx.Firebase
import com.google.firebase.perf.ktx.performance
import kotlinx.coroutines.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import org.koin.android.ext.android.get
import org.koin.android.ext.android.inject
import java.time.Instant
import java.util.*

private const val PASSWORD_LENGTH = 6

class LoginActivity : CreditClubActivity(R.layout.activity_login) {
    private val posTenant: NewPosTenant by inject()
    private val jsonPrefs by lazy { getSharedPreferences("JSON_STORAGE", 0) }
    private val posDatabase: PosDatabase by inject()
    private val ioScope = CoroutineScope(Dispatchers.IO)
    private val binding: ActivityLoginBinding by dataBinding()
    private val posApiService: PosApiService by retrofitService()
    private val staticService: StaticService by retrofitService()
    private val authService: AuthService by retrofitService()
    private val versionService: VersionService by retrofitService()
    private val surveyClient : CreditClubSurveyClient by inject()
    private val loginTrace = Firebase.performance.newTrace("login_time_to_value")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loginTrace.start()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.statusBarColor = getColor(R.color.colorLoginBg)
            window.navigationBarColor = getColor(R.color.colorLoginBg)
        }

        binding.versionTv.text = "Version ${packageInfo?.versionName}"
        binding.loginPhoneNumber.setText(localStorage.agentPhone)
        val agentName = localStorage.agent?.agentName
        if (agentName != null) {
            binding.welcomeMessageTv.text = "Welcome back, $agentName"
        }

        binding.emailSignInButton.setOnClickListener {
            mainScope.launch { attemptLogin() }
        }

        mainScope.launch {
            getLatestVersion(
                versionService = versionService,
                appDataStorage = get(),
                appConfig = appConfig,
                localStorage = localStorage,
                deviceType = Platform.deviceType,
            )
        }

        if (intent.getBooleanExtra("SESSION_TIMEOUT", false)) {
            dialogProvider.showError("Timeout due to inactivity")
        } else {
            val loggedOut = intent.getBooleanExtra("LOGGED_OUT", false)

            if (!loggedOut && jsonPrefs.contains("DATA_BANNER_IMAGES")) {
                startActivity(Intent(this, BannerActivity::class.java))
            }

            checkLocalSurveyQuestions()
        }

        downloadBannerImages()
        downloadSurveyQuestions()
        if (Platform.isPOS) {
            mainScope.launch { settle() }
        }

        binding.forgetDeviceBtn.setOnClickListener {
            mainScope.launch { attemptForgetDevice() }
        }

        binding.forgotPasswordBtn.setOnClickListener {
            val intent = Intent(this, ForgotLoginPinActivity::class.java).apply {
                putExtra("phone_number", localStorage.agentPhone)
            }
            startActivity(intent)
        }

        debugOnly {
            if (BuildConfig.BUILD_TYPE == "debug") {
                binding.skipAuthBtn.run {
                    visibility = View.VISIBLE
                    setOnClickListener {
                        mainScope.launch {
                            if (!syncAgentInfo()) return@launch
                            if (!getInstitutionFeatures()) return@launch
                            val intent = Intent(this@LoginActivity, MainActivity::class.java)
                            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
                            startActivity(intent)
                            finish()
                        }
                    }
                }
            }
        }
    }

    private suspend fun attemptForgetDevice() {
        val confirmed = dialogProvider.getConfirmation(
            title = "Forget Device",
            subtitle = "Are you sure you want to remove your ${getString(R.string.app_name)} profile from this device"
        )
        if (!confirmed) return
        if (Platform.isPOS) {
            dialogProvider.showProgressBar("Processing")
            settle()
            dialogProvider.hideProgressBar()

            val notificationCount = withContext(Dispatchers.IO) {
                posDatabase.singlePosNotificationDao().count()
            }
            if (notificationCount > 0) {
                dialogProvider.showErrorAndWait(
                    "Hmm. \n" +
                            "There are pending cashout settlement requests \n" +
                            "Kindly contact your administrator."
                )
                return
            }
        }
        localStorage.agentAccountNumber = null
        localStorage.agentBankName = null
        localStorage.fTTransactionSettings = null
        localStorage.isSubAgent = null
        localStorage.isNfcEnabledOrDisabled = false
        localStorage.authorizationToken = null
        localStorage.isNotificationSoundEnabledOrDisabled = false
        localStorage.edit { remove("ACTIVATED") }

        val intent = Intent(this, AgentActivationActivity::class.java)
        startActivity(intent)
        finish()
    }

    private fun checkLocalSurveyQuestions() {
        var surveyQuestions by jsonPrefs.jsonStore(
            "SURVEY_QUESTIONS_DATA",
            ListSerializer(SurveyQuestion.serializer())
        )
        val questions = surveyQuestions ?: return
        if (questions.isEmpty()) return

        ioScope.launch {
            val (response, error) = safeRunIO {
                surveyClient.service.getSurveyQuestions(
                    localStorage.agent?.agentCode.toString(),
                    localStorage.institutionCode.toString()
                )
            }

            if (response?.allowCancellation != null) {
                localStorage.allowCancellation = response.allowCancellation!!
            }
        }

        SurveyDialog.create(this, questions, localStorage.surveyTitle, localStorage.allowCancellation,
            onCloseButtonClicked = {
                    ioScope.launch {
                        safeRunIO {
                            surveyClient.service.cancelSurvey(
                                surveyId = questions[0].surveyId,
                                userId = localStorage.agent?.agentCode.toString(),
                                institutionCode = localStorage.institutionCode
                            )
                        }
                    }
            }) {
            onSubmit { data ->
                ioScope.launch {
                    safeRunIO {
                        val surveyData = SurveySubmissionRequest(
                            respondent = localStorage.agent?.agentName,
                            respondentId = localStorage.agent?.agentCode.toString(),
                            institutionCode = localStorage.institutionCode.toString(),
                            questionResponses = data
                        )

                        questions[0].surveyId.let {
                            surveyClient.service.submitSurvey(
                                surveyId = it, surveyData)
                        }
                    }
                    surveyQuestions = null
                }
            }
        }.show()
    }

    private fun downloadBannerImages() {
        var bannerImages by jsonPrefs.jsonStore(
            "DATA_BANNER_IMAGES",
            ListSerializer(String.serializer())
        )
        ioScope.launch {
            val (response) = safeRunIO {
                staticService.getBannerImages(
                    localStorage.institutionCode,
                    localStorage.agentPhone,
                    packageInfo?.versionName
                )
            }

            response ?: return@launch
            val data = response.data ?: return@launch

            if (response.isSuccessful) {
                data.forEach {
                    val request = ImageRequest.Builder(this@LoginActivity)
                        .data(it)
                        .build()
                    request.context.imageLoader.enqueue(request)
                }
                bannerImages = data
            }
        }
    }

    private fun downloadSurveyQuestions() {
        var surveyQuestions by jsonPrefs.jsonStore(
            "SURVEY_QUESTIONS_DATA",
            ListSerializer(SurveyQuestion.serializer())
        )
        ioScope.launch {
            val (response, error) = safeRunIO {
                surveyClient.service.getSurveyQuestions(
                    localStorage.agent?.agentCode.toString(),
                    localStorage.institutionCode.toString()
                )
            }

            response ?: return@launch
            val data = response.questions

            if (response.questions != null) {
                localStorage.surveyTitle = response.title.toString()
                surveyQuestions = data
            }
        }
    }

    override fun onResume() {
        super.onResume()
        ensureLocationEnabled()
    }

    override fun onBackPressed() {
        super.onBackPressed()
        dialogProvider.confirm("Close Application", null) {
            onSubmit {
                finish()
            }
        }
    }

    private suspend fun attemptLogin() {
        val phoneNumber = binding.loginPhoneNumber.text.toString()
        val pin = binding.loginPin.text.toString()

        if (TextUtils.isEmpty(phoneNumber)) {
            showError("Phone number is required", R.id.login_phoneNumber)
            return
        }

        if (phoneNumber.length != 11) {
            showError("Phone number must be 11 digits", R.id.login_phoneNumber)
            return
        }

        if (localStorage.agentPhone != phoneNumber) {
            showError("Phone number is incorrect", R.id.login_phoneNumber)
            return
        }

        if (TextUtils.isEmpty(pin)) {
            showError("Login PIN is required", R.id.login_pin)
            return
        }

        if (pin.length != PASSWORD_LENGTH && pin.length != 4) {
            dialogProvider.showError("Login PIN must be $PASSWORD_LENGTH digits or 4 digits for old PIN")
            return
        }

        if (!syncAgentInfo()) return
        if (!getInstitutionFeatures()) return

        dialogProvider.showProgressBar("Logging you in")
        val deviceID = localStorage.deviceNumber
        val terminalID = localStorage.agent?.terminalID
        val flowID = "LGN"
        val uniqueReference = UUID.randomUUID().toString()
        val locationTracking = localStorage.lastKnownLocation
        val currentTimeStamp = Instant.now().toString("dd-MM-yyyy hh:mm")
        val agentCategory = localStorage.agent!!.agentCategory
        val userType = "UserType"
        val instituteCode = localStorage.institutionCode
        val (response, error) = safeRunIO {
            val request = LoginRequest(
                agentPhoneNumber = phoneNumber,
                appVersion = appVersionName,
                deviceType = Platform.deviceType,
                institutionCode = localStorage.institutionCode!!,
                password = pin,
            )
            authService.login(
                deviceReference = "$deviceID-$terminalID",
                flowReference = "$flowID-$uniqueReference-$locationTracking",
                operationReference = "$uniqueReference-$currentTimeStamp",
                userReference = "$instituteCode-$agentCategory-$userType",
                oSVersion = Build.VERSION.SDK_INT,
                request
            )
        }
        dialogProvider.hideProgressBar()

        if (error != null) return dialogProvider.showError(error)
        if (response == null) return dialogProvider.showError("PIN is invalid")
        if (!response.isSuccessful) return dialogProvider.showError(response.responseMessage)

        localStorage.agentLoanEligibility = response.data?.loanEligibility
        localStorage.authorizationToken = response.data?.authorizationToken
        localStorage.institutionName = response.data?.institutionName
        localStorage.institutionLogo = response.data?.institutionLogo
        localStorage.lastLogin = Instant.now().format(CREDIT_CLUB_REQUEST_DATE_PATTERN)
        localStorage.edit {
            putString(
                "LAST_LOGIN",
                Instant.now().format(CREDIT_CLUB_REQUEST_DATE_PATTERN)
            )
        }

        val agent = localStorage.agent
        firebaseAnalytics.logEvent("login", Bundle().apply {
            putString("agent_code", agent?.agentCode)
            putString("institution_code", localStorage.institutionCode)
            putString("institution_name", localStorage.institutionName)
            putString("phone_number", phoneNumber)
            putString("terminal_id", agent?.terminalID)
        })

        val intent = Intent(this@LoginActivity, MainActivity::class.java)
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        startActivity(intent)
        loginTrace.stop()
        finish()
    }

    private fun showError(message: String, viewId: Int) {
        dialogProvider.showError(message)
        findViewById<View>(viewId).requestFocus()
    }

    private suspend fun settle() = withContext(Dispatchers.IO) {
        val posNotificationDao = posDatabase.singlePosNotificationDao()
        val posApiService: PosApiService by retrofitService(TRANSACTIONS_CLIENT)

        val jobs = posNotificationDao.all().map { notification ->
            async {
                val (response) = executePosNotificationTransaction(
                    fetcher = {
                        posApiService.initiateCardWithdrawalNotification(
                            notification.convertToPosNotificationModel(),
                            "Bearer ${localStorage.authorizationToken}"
                        )
                    },
                    reFetcher = {
                        posApiService.initiateCardWithdrawalNotification(
                            notification.convertToPosNotificationModel(),
                            "Bearer ${localStorage.authorizationToken}"
                        )
                    },
                    isSettlementTime = true,
                    dialogProvider = dialogProvider
                )

                if (response?.isSuccessful == true) {
                    withContext(Dispatchers.IO){
                        posNotificationDao.delete(notification)
                    }
                }
            }
        }

        jobs.awaitAll()
    }

    private suspend fun getInstitutionFeatures(): Boolean {
        dialogProvider.showProgressBar("Getting Agent Features")
        val(features, error) = safeRunIO {
            staticService.getInstitutionFeatures(
                localStorage.institutionCode!!,
                localStorage.agent!!.agentCategory
            )
        }
        dialogProvider.hideProgressBar()

        if(error != null){
            dialogProvider.showErrorAndWait(error)
            return false
        }

        if(features == null){
            dialogProvider.showErrorAndWait("Error getting agent features")
            return false
        }

        if(features.isSuccessful){
            deleteArrayList(INSTITUTION_FEATURES, jsonPrefs)
            val storeUserTypeAndCode = hashMapOf<String, Int>()
            for (data in features.data) {
                firebaseAnalytics.logEvent(INSTITUTION_FEATURES, Bundle().apply {
                    putString(data?.name, data?.code)
                })
                safeRunIO {
                    data?.let {
                        jsonPrefs.addItemToList(INSTITUTION_FEATURES, it.code)
                        storeUserTypeAndCode[it.code.orEmpty()] = it.userType
                        saveHashMap(pref = jsonPrefs, map = storeUserTypeAndCode, prefKey = USER_TYPE)
                    }
                }
            }
        }
        return true
    }

    private suspend fun syncAgentInfo(): Boolean {
        dialogProvider.showProgressBar("Checking agent details")
        val (agent, error) = safeRunIO {
            staticService.getAgentInfoByPhoneNumber(
                localStorage.institutionCode,
                localStorage.agentPhone
            )
        }
        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showErrorAndWait(error)
            return false
        }
        if (agent == null) {
            dialogProvider.showErrorAndWait("Invalid agent details")
            return false
        }

        localStorage.agent = agent
        localStorage.isSubAgent = agent.isSubAgent.toString()
        firebaseCrashlytics.setUserId(agent.agentCode ?: "0")
        firebaseCrashlytics.setCustomKey("agent_name", agent.agentName ?: "")
        firebaseCrashlytics.setCustomKey("agent_phone", agent.phoneNumber ?: "")
        firebaseCrashlytics.setCustomKey("terminal_id", agent.terminalID ?: "")

        if (Platform.isPOS) {
            val configHasChanged = posConfig.terminalId != agent.terminalID
            val defaultConnectionInfo = posTenant.infoList.find { it.id == agent.posMode }
                ?: InvalidRemoteConnectionInfos
            posConfig.remoteConnectionInfo = defaultConnectionInfo
            debug("default connection info is $defaultConnectionInfo")
            firebaseCrashlytics.setCustomKey("default_pos_mode", agent.posMode ?: "")
            firebaseCrashlytics.setCustomKey("pos_host", defaultConnectionInfo.host)
            firebaseCrashlytics.setCustomKey("pos_port", defaultConnectionInfo.port)

            if (configHasChanged) {
                val notificationCount = withContext(Dispatchers.IO) {
                    posDatabase.singlePosNotificationDao().count()
                }

                if (notificationCount > 0) {
                    dialogProvider.showErrorAndWait(
                        "Access restricted. \n" +
                                "There are pending cashout settlement requests against your previous terminal id. \n" +
                                "Kindly contact your administrator"
                    )
                    return false
                }

                posConfig.terminalId = agent.terminalID ?: ""
                posParameter.reset()
            }
        }

        return true
    }

    private fun ensureLocationEnabled() {
        var locationMode = 0

        try {
            locationMode = Settings.Secure.getInt(
                applicationContext.contentResolver,
                Settings.Secure.LOCATION_MODE
            )
        } catch (e: Settings.SettingNotFoundException) {

        }

        if (locationMode == 0) {
            val title = "An active GPS service is needed for this application"
            val subtitle = "Click 'OK' to activate it"

            dialogProvider.confirm(title, subtitle) {
                onSubmit {
                    if (it) {
                        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                        startActivity(intent)
                    } else finish()
                }

                onClose {
                    finish()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        ioScope.cancel()
    }
}

