package com.cluster.screen.goKollect

import android.content.SharedPreferences
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.cluster.core.data.GOKOLLECT_CLIENT
import com.cluster.core.data.api.PayWithTransferService
import com.cluster.core.data.model.Additional
import com.cluster.core.data.model.GetFee
import com.cluster.core.data.model.InitiatePayment
import com.cluster.core.data.model.InitiatePaymentRequest
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.newTransactionReference
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.getMessage
import com.cluster.core.util.isKotlinNPE
import com.cluster.core.util.safeRunIO
import com.cluster.screen.paywithtransfer.PayWithTransferDetails
import com.cluster.ui.AppUssdButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.ErrorMessage
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.viewmodel.GoKollectViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json


@Composable
fun PWTGokollect(
    navController: NavController,
    dialogProvider : DialogProvider,
    preferences: SharedPreferences,
    viewModel : GoKollectViewModel
) {
    val isgoKollectPayment by viewModel.isGoKollectPayment.collectAsState()
    val goKollectPaymentDetails by viewModel.paymentDetails.collectAsState()
    var amountString by remember { mutableStateOf(goKollectPaymentDetails?.amount.toString()) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val payWithTransferService: PayWithTransferService by rememberRetrofitService()
    var getFee: GetFee? by remember { mutableStateOf(null) }
    val localStorage: LocalStorage by rememberBean()
    var errorMessage: String? by rememberSaveable { mutableStateOf(null) }
    var assignPin by remember { mutableStateOf("") }
    var initiatePaymentResponse: InitiatePayment? by remember { mutableStateOf(null) }

    val initiatePayment: suspend CoroutineScope.() -> Unit =
        remember(amountString) {
            initiatePayment@{
                errorMessage = ""
                if (assignPin.isBlank()) {
                    val pin = dialogProvider.getPin("Agent PIN") ?: return@initiatePayment
                    if (pin.isEmpty()) return@initiatePayment dialogProvider.showError("Please enter your PIN")
                    if (pin.length != 4) return@initiatePayment dialogProvider.showError("PIN must be four digits")
                    assignPin = pin
                }
                val serializer = Additional.serializer()
                val agent = localStorage.agent
                var additional = Additional()
                additional.agentCode = agent?.agentCode
                additional.terminalId = agent?.terminalID

                val initiatePaymentRequest = InitiatePaymentRequest(
                    agentPhoneNumber = agent?.phoneNumber,
                    institutionCode = localStorage.institutionCode,
                    agentPin = assignPin,
                    customerName = "",
                    retrievalReferenceNumber = localStorage.newTransactionReference(),
                    geolocation = localStorage.lastKnownLocation,
                    deviceNumber = localStorage.deviceNumber,
                    amount = amountString.substringBefore('.').toInt(),
                    additionalInformation = Json.encodeToString(serializer, additional)
                )

                dialogProvider.showProgressBar(
                    "Generating Transfer Details..",
                    isCancellable = true
                ) {
                    onClose {
                        cancel()
                    }
                }
                val (response, error) = safeRunIO {
                    payWithTransferService.initiateGKPayment(
                        initiatePaymentRequest
                    )
                }

                dialogProvider.hideProgressBar()

                if (error != null) {
                    errorMessage = error.message
                    return@initiatePayment
                }

                if (response == null) {
                    errorMessage = "A network-related error occurred while getting details"
                    return@initiatePayment
                }
                if (!response.isUssdSuccess()) {
                    errorMessage = response.message
                    return@initiatePayment
                }
                initiatePaymentResponse = response.data
            }
        }

    if(initiatePaymentResponse != null){
        PayWithTransferDetails(
            amount = amountString.toInt(),
            navController = navController,
            initiatePaymentResponse = initiatePaymentResponse!!,
            dialogProvider = dialogProvider,
            preferences = preferences
        )
        return
    }

    LaunchedEffect(Unit){
        if(isgoKollectPayment){
            dialogProvider.showProgressBar("Fetching Fee..")
            val (response, error) = safeRunIO {
                payWithTransferService.getGoKollectAmountFee(
                    institutionCode = localStorage.institutionCode!!,
                    phoneNumber = localStorage.agentPhone!!,
                    amount = amountString
                )
            }
            dialogProvider.hideProgressBar()
            if(error != null){
                if (error is SerializationException || error.isKotlinNPE()) {
                    errorMessage = "Unable to get transaction details"
                    return@LaunchedEffect
                }
                errorMessage = error.getMessage(context)
            }
            if(response == null){
                errorMessage = "No response from server"
                return@LaunchedEffect
            }
            if(!response.isUssdSuccess()){
                errorMessage = response.message
                return@LaunchedEffect
            }
            getFee = response.data
        }

    }

    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize()
    ) {
        CreditClubAppBar(
            title = stringResource(id = R.string.pay_with_transfer),
            onBackPressed = {
                navController.navigate(Routes.GoKollect){
                    popUpTo(navController.graph.id) {
                        inclusive = false
                    }
                }
            }
        )

        Column(modifier = Modifier.weight(1f)) {
            OutlinedTextField(
                label = { Text(text = stringResource(id = R.string.amount)) },
                value = amountString,
                onValueChange = {},
                shape = RoundedCornerShape(5.dp),
                singleLine = true,
                readOnly = true,
                keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            )
            val transactionFee = getFee?.totalFee ?: 0

            if(getFee != null){
                OutlinedTextField(
                    label = { Text(text = stringResource(id = R.string.transaction_fee)) },
                    value = transactionFee.toString(),
                    onValueChange = { transactionFee.toString() },
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 20.dp, start = 20.dp),
                    singleLine = true,
                )
            }

            if(!errorMessage.isNullOrBlank()){
                    ErrorMessage(content = errorMessage!!)
            }

            Spacer(modifier = Modifier.height(10.dp))
                AppUssdButton(
                    onClick = {
                        coroutineScope.launch {
                            initiatePayment()
                        }
                    },
                    isEnabled = getFee != null
                ) {
                    Text(text = stringResource(id = R.string.confirm))
                }
        }

    }

}
