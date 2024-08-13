package com.cluster.screen.paywithtransfer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context.CLIPBOARD_SERVICE
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.core.data.api.PayWithTransferService
import com.cluster.core.data.model.ConfirmStatusResponse
import com.cluster.core.data.model.InitiatePayment
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.notification.PopUpNotificationService
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.printer.PrintJob
import com.cluster.receipt.payWithTransferReceipt
import com.cluster.screen.ReceiptDetails
import com.cluster.ui.AppPWTButton
import com.cluster.ui.AppPWTWhiteButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberDialogProvider
import com.cluster.ui.rememberRetrofitService
import com.cluster.ui.theme.CreditClubTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Timer
import java.util.TimerTask
import kotlin.concurrent.scheduleAtFixedRate

/**
 * Created by Ifedayo Adekoya <iadekoya@appzonegroup.com> on 29/11/2022.
 * Appzone Ltd
 */

private const val TIMER_DELAY = 30000L
private const val TIMER_PERIOD = 5000L
@Composable
fun PayWithTransferDetails(
    amount: Int?,
    navController: NavController,
    initiatePaymentResponse: InitiatePayment,
    dialogProvider: DialogProvider,
    preferences: SharedPreferences?
) {

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val payWithTransferService : PayWithTransferService by rememberRetrofitService()
    var confirmStatusResponse : ConfirmStatusResponse? by remember{ mutableStateOf(null) }
    var receipt: PrintJob? by remember { mutableStateOf(null) }
    val ioScope = CoroutineScope(Dispatchers.IO)
    val localStorage : LocalStorage by rememberBean()
    var timerTask : TimerTask? = null
    var isNotificationSent : Boolean by remember { mutableStateOf(false) }

    val confirmStatus : suspend CoroutineScope.() -> Unit =
        confirmStatus@{
            val(response, error) = safeRunIO {
                payWithTransferService.confirmStatus(
                    institutionCode = localStorage.institutionCode!!,
                    reference = initiatePaymentResponse.trackingReference!!
                )
            }
            if(response == null){
                return@confirmStatus
            }

            if(error != null){
                return@confirmStatus
            }

            if(!response.isUssdSuccess()){
                return@confirmStatus
            }

            if(response.isUssdSuccess()){
                timerTask?.cancel()
            }

            confirmStatusResponse = response.data!!
        }
    if (confirmStatusResponse != null){
        val service = PopUpNotificationService(context)
        if (amount != null && !isNotificationSent) {
            service.showNotification(
                "${amount.toCurrencyFormat()} has been credited into agent account ${initiatePaymentResponse.virtualAccountNumber}"
            )
            isNotificationSent = true
        }
    }
    val confirmStatusOnBtnPress : suspend CoroutineScope.() -> Unit =
        confirmStatusOnBtnPress@{
            dialogProvider.showProgressBar("Getting transaction status..", isCancellable = true) {
                onClose {
                    cancel()
                }
            }

            val(response, error) = safeRunIO {
                payWithTransferService.confirmStatus(
                    institutionCode = localStorage.institutionCode!!,
                    reference = initiatePaymentResponse.trackingReference!!
                )
            }

            dialogProvider.hideProgressBar()

            if (error != null) {
                dialogProvider.showErrorAndWait(error)
                return@confirmStatusOnBtnPress
            }

            if(response == null){
                dialogProvider.showErrorAndWait("A network-related error occurred while getting details")
                return@confirmStatusOnBtnPress
            }

            if(!response.isUssdSuccess()){
                dialogProvider.showInfo(response.message)
                return@confirmStatusOnBtnPress
            }

            if(response.isUssdSuccess()){
                timerTask?.cancel()
            }

            confirmStatusResponse = response.data!!
            receipt = payWithTransferReceipt(
                context = context,
                confirmStatusResponse = response,
                initiatePayment = initiatePaymentResponse,
                preferences = preferences!!
            )
        }

    if(receipt != null && confirmStatusResponse != null){
        ReceiptDetails(
            navController = navController,
            printJob = receipt!!
        )
        return
    }

    LaunchedEffect(key1 = 1){
        ioScope.launch {
            timerTask = Timer().scheduleAtFixedRate(
                TIMER_DELAY,
                TIMER_PERIOD,
            ){
                ioScope.launch {
                    confirmStatus()
                }
            }
        }
    }


    Column(
            modifier = Modifier
                .fillMaxSize()
    ){
        CreditClubAppBar(
            title = stringResource(id = R.string.pay_with_transfer),
            onBackPressed = {
                navController.popBackStack()
                timerTask?.cancel()
            }
        )
        LazyColumn {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .height(420.dp)
                        .fillMaxWidth()
                        .padding(15.dp),
                    backgroundColor = colorResource(id = R.color.ef_grey),
                    elevation= 5.dp,
                    contentColor = colorResource(id = R.color.black)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "Transfer exactly",
                            textAlign = TextAlign.Center,
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = amount?.toCurrencyFormat()!!,
                            fontSize = 25.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "TO",
                            textAlign = TextAlign.Center,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = initiatePaymentResponse.bankName.toString(),
                            textAlign = TextAlign.Center,
                            fontSize = 25.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = initiatePaymentResponse.virtualAccountNumber.toString(),
                            textAlign = TextAlign.Center,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.CenterHorizontally)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Text(
                            text = "This Account number is only valid for 30 minutes",
                            textAlign = TextAlign.Center,
                            fontSize = 15.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentWidth()
                                .align(Alignment.CenterHorizontally)
                                .padding(start = 35.dp, end = 35.dp)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Card(
                            modifier = Modifier
                                .height(40.dp)
                                .fillMaxWidth()
                                .padding(start = 40.dp, end = 40.dp)
                                .clickable(onClick = {
                                    coroutineScope.launch {
                                        val clipboardManager =
                                            context.getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                                        val clipData: ClipData = ClipData.newPlainText(
                                            "Account Number",
                                            initiatePaymentResponse.virtualAccountNumber
                                        )
                                        clipboardManager.setPrimaryClip(clipData)
                                        Toast
                                            .makeText(
                                                context,
                                                "Account number has been copied",
                                                Toast.LENGTH_LONG
                                            )
                                            .show()
                                    }

                                }),
                            elevation = 5.dp,
                            backgroundColor = colorResource(R.color.black4),
                            contentColor = colorResource(id = R.color.black),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .padding(horizontal = 16.dp, vertical = 5.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Copy Account Number",
                                        fontSize = 12.sp,
                                        style = MaterialTheme.typography.button,
                                        color = colorResource(id = R.color.black),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp)
                                            .weight(1f),
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.FileCopy,
                                        contentDescription = null
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        AppPWTButton(
            onClick = {
                coroutineScope.launch {
                    timerTask?.cancel()
                    confirmStatusOnBtnPress()
                }
            }
        ) {
            Text(
                text = stringResource(id = R.string.getReceipt))
        }
        Spacer(modifier = Modifier.height(8.dp))
        AppPWTWhiteButton(
            onClick = {
                timerTask?.cancel()
                navController.navigate(Routes.PayWithTransfer)
            }
        ) {
            Text(
                text = stringResource(id = R.string.another_payment)
            )
        }
    }
}

@Preview
@Composable
fun DefaultPreview2() {
    val amountVar = 1000
    val context = LocalContext.current
    val dialogProvider by rememberDialogProvider()
    CreditClubTheme {
        PayWithTransferDetails(
            navController = rememberNavController(),
            amount = amountVar,
            initiatePaymentResponse = InitiatePayment(
                trackingReference = null,
                virtualAccountNumber = "102345678",
                bankName = "Cluster"
            ),
            dialogProvider = dialogProvider,
            preferences = null
        )
    }
}
