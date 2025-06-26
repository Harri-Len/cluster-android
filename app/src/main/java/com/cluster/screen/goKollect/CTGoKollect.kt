package com.cluster.screen.goKollect

import android.content.Intent
import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.GOKOLLECT_CLIENT
import com.cluster.core.data.api.CardTransferService
import com.cluster.core.data.model.GetCTFee
import com.cluster.core.data.model.ValidateTransactionPinRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.debug
import com.cluster.core.util.debugOnly
import com.cluster.core.util.format
import com.cluster.core.util.getMessage
import com.cluster.core.util.isKotlinNPE
import com.cluster.core.util.safeRunIO
import com.cluster.pos.CardTransferActivity
import com.cluster.pos.InvalidRemoteConnectionInfos
import com.cluster.pos.PosConfig
import com.cluster.pos.PosParameter
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.getParameter
import com.cluster.ui.AppCTButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.ErrorMessage
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.viewmodel.GoKollectViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import org.koin.androidx.compose.inject
import java.time.Instant


@Composable
fun CTGoKollect(
    navController: NavController,
    dialogProvider: DialogProvider,
    viewModel : GoKollectViewModel
) {
    val context = LocalContext.current
    val posApiService: PosApiService by rememberRetrofitService()
    val localStorage: LocalStorage by rememberBean()
    val config: PosConfig by inject()
    val posPreferences: PosPreferences by inject()
    val parameters: PosParameter by inject()
    val coroutineScope = rememberCoroutineScope()
    var activeJob: Job? by remember { mutableStateOf(null) }
    val isgoKollectPayment by viewModel.isGoKollectPayment.collectAsState()
    val goKollectPaymentDetails by viewModel.paymentDetails.collectAsState()
    var keyDownloaded: Boolean by remember { mutableStateOf(false) }
    val isCompleted = remember { mutableStateOf(false) }
    var agentPin by remember { mutableStateOf("") }
    val cardTransferService: CardTransferService by rememberRetrofitService()
    var getCTFee: GetCTFee? by remember { mutableStateOf(null) }
    var withdrawalFee by remember { mutableStateOf(0.0) }
    var transferAmountString by remember { mutableStateOf(if (isgoKollectPayment) goKollectPaymentDetails?.amount.toString() else "") }
    val transferAmtNotBlank = remember(transferAmountString) { transferAmountString.isNotBlank() }
    var errorMessage by remember(transferAmountString) {
        mutableStateOf("")
    }


    val posParameterList: List<PosParameter> by lazy {
        val connectionSequence = sequence {
            if (config.remoteConnectionInfo != InvalidRemoteConnectionInfos) {
                yield(config.remoteConnectionInfo)
            }
            posPreferences.binCardRoutes?.run {
                for (binRoutes in this) {
                    for (route in binRoutes.routes) {
                        yield(route)
                    }
                }
            }
        }

        return@lazy connectionSequence
            .distinctBy { "${it.host}:${it.port.toInt()}" }
            .map { it.getParameter(context) }
            .toList()
    }

    val updateBinRoutes: suspend CoroutineScope.() -> Unit = {
        dialogProvider.showProgressBar("Downloading pos settings")
        val (response) = safeRunIO {
            localStorage.authorizationToken?.let {
                posApiService.getCardRoutes(
                    authorization = "Bearer $it"
                )
            }
        }
        dialogProvider.hideProgressBar()
        if (response?.isSuccessful() == true) {
            posPreferences.binCardRoutes = response.data
        }
    }

    suspend fun checkKeysAndParameters() {
        if (posParameterList.isEmpty()) {
            dialogProvider.showError("No routes available")
            return
        }

        val localDate = Instant.now().format("MMdd")
        if (localDate == parameters.updatedAt) return

        dialogProvider.showProgressBar("Downloading Keys")
        for (parameterStore in posParameterList) {
            val (_, error) = safeRunIO {
                parameterStore.downloadKeys()
                parameterStore.downloadParameters()
            }
            if (error != null) {
                dialogProvider.hideProgressBar()
                dialogProvider.showError("Download Failed. ${error.message}")
                parameters.updatedAt = ""
                keyDownloaded = false
                return
            }
        }
        dialogProvider.hideProgressBar()

        parameters.updatedAt = localDate
        keyDownloaded = true
        dialogProvider.showSuccess("Download successful")
    }

    fun checkRequirements() {
        if (config.terminalId.isEmpty()) {
            return dialogProvider.showError("You need a terminal ID to access card functions. Please contact your administrator for assistance") {
                onClose {
                    return@onClose
                }
            }
        }

        if (!posPreferences.hasCardRoutes) {
            return dialogProvider.confirm(
                "We couldn't download some settings",
                "Do you want to retry?"
            ) {
                onSubmit {
                    if (it) {
                        coroutineScope.launch {
                            updateBinRoutes()
                            checkRequirements()
                        }
                    } else navController.popBackStack()
                }
            }
        }

        coroutineScope.launch {
            checkKeysAndParameters()
        }
    }

    LaunchedEffect(!keyDownloaded) {
        checkRequirements()
    }

    val validateAgentPin: suspend CoroutineScope.() -> Boolean =
        remember(
            transferAmountString,
            agentPin
        ) {
            validateAgentPin@{
                agentPin = dialogProvider.getAgentPin("Enter Pin") ?: ""
                if (agentPin.isBlank()) {
                    dialogProvider.showErrorAndWait("Pin cannot be empty")
                    return@validateAgentPin false
                }
                if (agentPin.length != 4) {
                    dialogProvider.showErrorAndWait("Agent pin must be 4 digits")
                    return@validateAgentPin false
                }

                val validateTransactionPinRequest = ValidateTransactionPinRequest(
                    pin = agentPin,
                    phoneNumber = localStorage.agentPhone!!,
                    institutionCode = localStorage.institutionCode!!,
                    transactionType = 43
                )
                dialogProvider.showProgressBar("Validating Agent Pin")
                val (response, error) = safeRunIO {
                    cardTransferService.validateAgentPin(validateTransactionPinRequest)
                }
                dialogProvider.hideProgressBar()
                if (error != null) {
                    if (error is SerializationException || error.isKotlinNPE()) {
                        dialogProvider.showErrorAndWait("Unable to get transaction details")
                        return@validateAgentPin false
                    }
                    dialogProvider.showErrorAndWait(error.getMessage(context))
                    return@validateAgentPin false
                }
                if (response == null) {
                    dialogProvider.showErrorAndWait("No response from server")
                    return@validateAgentPin false
                }
                if (!response.isUssdSuccess()) {
                    dialogProvider.showErrorAndWait(
                        response.message ?: "Agent transaction pin incorrect"
                    )
                    return@validateAgentPin false
                }
                if (response.isUssdSuccess()) {
                    debugOnly {
                        debug("Agent Pin validated successfully.")
                    }
                    return@validateAgentPin true
                }
                return@validateAgentPin true
            }
        }

    LaunchedEffect(transferAmountString){
        if (transferAmountString.length > 2) {
            coroutineScope.launch {
                errorMessage = ""
                dialogProvider.showProgressBar("Calculating fee...")
                val (response, error) = safeRunIO {
                    cardTransferService.getGoKollectCTFee(
                        institutionCode = localStorage.institutionCode!!,
                        phoneNumber = localStorage.agentPhone!!,
                        amount = transferAmountString,
                        transactionType = "GoKollectPayment"
                    )
                }
                dialogProvider.hideProgressBar()
                if (error != null) {
                    if (error is SerializationException || error.isKotlinNPE()) {
                        errorMessage = "Unable to get transaction details"
                        return@launch
                    }
                    errorMessage = error.getMessage(context)
                }
                if (response == null) {
                    errorMessage = "No response from server"
                    return@launch
                }
                if (!response.isUssdSuccess()) {
                    errorMessage = response.message ?: "Invalid amount"
                }
                if (!response.isUssdSuccess()) {
                    errorMessage = response.message!!
                    return@launch
                }
                getCTFee = response.data
            }
        }
    }


    if (isCompleted.value) {
        LaunchedEffect(Unit) {
            navController.navigate(Routes.Home) {
                popUpTo(navController.graph.id) {
                    inclusive = true
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize(),
    ) {
        CreditClubAppBar(
            title = stringResource(id = R.string.card_transfer),
            onBackPressed = {
                navController.popBackStack()
            })

        Column(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                label = { Text(text = "Transfer Amount") },
                value = transferAmountString,
                keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                onValueChange = {
                    transferAmountString = it
                },
                maxLines = 1,
                modifier = Modifier
                    .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                    .fillMaxWidth(),
                singleLine = true,
                readOnly = true
            )

            if (transferAmtNotBlank) {
                if (transferAmountString.contains(".")) {
                    if (transferAmountString.substringAfter(".").length > 2) {
                        errorMessage =
                            "Amount can only be in two decimal places. For example NGN123.45"
                    }
                }
            }

            withdrawalFee = getCTFee?.totalFee ?: 0.0

            if(getCTFee != null){
                OutlinedTextField(
                    label = { Text(text = "Transaction Charge") },
                    value = withdrawalFee.toString(),
                    onValueChange = { withdrawalFee.toString() },
                    keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                    enabled = false,
                    maxLines = 1,
                    modifier = Modifier
                        .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                        .fillMaxWidth(),
                    singleLine = true,
                )
            }

            if(errorMessage.isNotEmpty()){
                ErrorMessage(errorMessage)
            }

            AppCTButton(
                    onClick = {
                        activeJob = coroutineScope.launch {
                            if (!validateAgentPin()) return@launch
                            val intent = Intent(context, CardTransferActivity::class.java)
                            intent.apply {
                                putExtra("transferAmount", transferAmountString)
                                putExtra("transactionCharge", withdrawalFee.toString())
                                putExtra("rrn", goKollectPaymentDetails?.retrievalReferenceNumber)
                                putExtra("isGoKollectPayment", true)
                                putExtra("agentPin", agentPin)
                                putExtra("customerName", goKollectPaymentDetails?.customerName)
                                putExtra("serviceType", goKollectPaymentDetails?.serviceType)
                                putExtra("description", goKollectPaymentDetails?.description)
                            }
                            context.startActivity(intent)
                        }
                    },
                    isEnabled = getCTFee != null && transferAmtNotBlank,
                ){
                    Text(text = stringResource(id = R.string.confirm_payment))
                }
        }
    }
}