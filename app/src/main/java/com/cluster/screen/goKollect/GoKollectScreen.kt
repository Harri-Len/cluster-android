package com.cluster.screen.goKollect

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForwardIos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.core.data.api.BillsPaymentService
import com.cluster.core.data.model.PaymentInvoice
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toCurrencyFormat
import com.cluster.pos.Platform
import com.cluster.pos.PosConfig
import com.cluster.pos.PosParameter
import com.cluster.pos.data.PosPreferences
import com.cluster.ui.AppCTButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.rememberBean
import com.cluster.ui.rememberRetrofitService
import com.cluster.utility.FunctionIds
import com.cluster.utility.FunctionUsageTracker
import com.cluster.viewmodel.GoKollectViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.inject
import com.cluster.core.util.format
import com.cluster.pos.InvalidRemoteConnectionInfos
import com.cluster.pos.api.PosApiService
import com.cluster.pos.getParameter
import java.time.Instant

enum class CurrentPage(val pageName : String){
    FirstPage("Validate Reference"),
    SecondPage("Payment Details"),
    ThirdPage("Payment"),
    FourthPage("Confirm Transaction"),
    Default("Default")
}

enum class PaymentType(val type : String){
    CT("Card Transfer"),
    PWT("Pay With Transfer")
}

@Composable
fun GoKollect(
    navController: NavController,
    dialogProvider : DialogProvider,
    viewModel: GoKollectViewModel
){
    FunctionUsageTracker(FunctionIds.GOKOLLECT)
    val context = LocalContext.current
    val billsPaymentService: BillsPaymentService by rememberRetrofitService()
    val coroutineScope = rememberCoroutineScope()
    val localStorage: LocalStorage by rememberBean()
    val config: PosConfig by inject()
    val posPreferences: PosPreferences by inject()
    val parameters: PosParameter by inject()
    val posApiService: PosApiService by rememberRetrofitService()
    var currentPage: CurrentPage? by rememberSaveable { mutableStateOf(CurrentPage.FirstPage) }
    var paymentMethod by rememberSaveable {mutableStateOf(PaymentType.PWT.type) }
    var invoiceReference by remember { mutableStateOf("") }
    var isReferenceValid = remember(invoiceReference) {invoiceReference.isNotEmpty()}
    var paymentDetails : PaymentInvoice? by rememberSaveable{ mutableStateOf(null) }
    var keyDownloaded: Boolean by remember { mutableStateOf(false) }

    val title = when (currentPage) {
        CurrentPage.FirstPage -> stringResource(R.string.gokollect)
        CurrentPage.SecondPage -> stringResource(R.string.payment_details)
        CurrentPage.ThirdPage -> stringResource(R.string.payment)
        else -> stringResource(R.string.confirm_transaction)
    }

    val queryInvoiceReference: suspend CoroutineScope.() -> Unit =
        remember{
            queryInvoiceReference@{
                dialogProvider.showProgressBar("Fetching payment invoice...")
                val (response, error) = safeRunIO {
                    billsPaymentService.querypaymentInvoice( "Bearer ${localStorage.authorizationToken}", invoiceReference)
                }
                dialogProvider.hideProgressBar()
                if(error != null){
                    dialogProvider.showError(error.message)
                    isReferenceValid = false
                    return@queryInvoiceReference
                }
                if(response?.isUssdSuccess() != true){
                    dialogProvider.showError(response?.message)
                    return@queryInvoiceReference
                }
                paymentDetails = response.data
                currentPage = CurrentPage.SecondPage
            }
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
        if (Platform.isPOS) {
            checkRequirements()
        }
    }
    suspend fun next() {
        currentPage = when (currentPage) {
            CurrentPage.FirstPage -> {
                coroutineScope {
                    queryInvoiceReference()
                }
                currentPage
            }
            CurrentPage.SecondPage -> CurrentPage.ThirdPage
            CurrentPage.ThirdPage -> CurrentPage.FourthPage
            else -> {
                viewModel.isGoKollectPayment.value = true
                viewModel.paymentDetails.value = paymentDetails
                if(paymentMethod == PaymentType.CT.type){
                        navController.navigate(Routes.CTGoKollect)
                }
                else{
                    navController.navigate(Routes.PWTGokollect)
                }
                CurrentPage.Default
            }
        }
    }

    fun navigateHome(){
        navController.navigate(Routes.Home) {
            popUpTo(navController.graph.id) {
                inclusive = true
            }
        }
    }

    BackHandler {
        navigateHome()
    }


    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize(),
    ) {
        CreditClubAppBar(
            title = title,
            onBackPressed = {
                when (currentPage) {
                    CurrentPage.FirstPage -> {
                     navigateHome()
                    }
                    CurrentPage.FourthPage -> {
                        currentPage = CurrentPage.ThirdPage
                    }
                    else -> {
                        currentPage = CurrentPage.FirstPage
                    }
                }
            }
        )
        when(currentPage){
            CurrentPage.FirstPage ->
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        label = { Text(text = "Payment reference") },
                        value = invoiceReference,
                        enabled = true,
                        onValueChange = {invoiceReference = it},
                        keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Text),
                        modifier = Modifier
                            .padding(top = 16.dp, start = 16.dp, end = 16.dp)
                            .fillMaxWidth(),
                        singleLine = true
                    )
                }
            CurrentPage.SecondPage ->
                Column(modifier = Modifier.weight(1f)) {
                        PaymentItem(itemTag = "Amount", itemValue = paymentDetails?.amount!!.toCurrencyFormat())
                        DividerRule()
                        PaymentItem(itemTag = "Payer Details", itemValue = paymentDetails?.customerName.toString())
                        DividerRule()
                        PaymentItem(itemTag = "Category", itemValue = paymentDetails?.serviceType.toString())
                }
            CurrentPage.ThirdPage ->
                Column(modifier = Modifier
                    .weight(1f)
                    .padding(5.dp)
                ) {
                    if (Platform.isPOS){
                        PaymentMethod(method = "Card Transfer") {
                            currentPage = CurrentPage.FourthPage
                            paymentMethod = PaymentType.CT.type
                        }
                    }
                    PaymentMethod(method = "Pay With Transfer") {
                        Toast.makeText(context, "This payment method is not available at the moment. Please check back soon", Toast.LENGTH_LONG).show()
//                        currentPage = CurrentPage.FourthPage
                        paymentMethod = PaymentType.PWT.type
                    }
                }
            else ->
                Column(modifier = Modifier.weight(1f)) {
                    PaymentItem(itemTag = "Payment reference", itemValue = paymentDetails?.retrievalReferenceNumber.toString())
                    DividerRule()
                    PaymentItem(itemTag = "Amount", itemValue = paymentDetails?.amount!!.toCurrencyFormat())
                    DividerRule()
                    PaymentItem(itemTag = "Payer Details", itemValue = paymentDetails?.customerName.toString())
                    DividerRule()
                    PaymentItem(itemTag = "Payment method", itemValue = paymentMethod)
            }
        }
        if(currentPage != CurrentPage.ThirdPage){
            AppCTButton(
                onClick = {
                    coroutineScope.launch {
                        next()
                    }
                }, isEnabled = isReferenceValid) {
                Text(
                    text = when(currentPage){
                        CurrentPage.FirstPage -> stringResource(id = R.string.validate_reference)
                        CurrentPage.SecondPage -> stringResource(id = R.string.proceed_to_payment)
                        else -> stringResource(id = R.string.confirm_transaction_)
                    }
                )
            }
        }
    }
}


@Composable
fun PaymentItem(
    itemTag : String,
    itemValue : String
){
    Column(
        modifier = Modifier.padding(start = 15.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Text(
            modifier = Modifier.padding(2.dp),
            text = itemTag,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = Color.Black,
            fontFamily = FontFamily(
                Font(R.font.inter_regular)
            ),
        )
        Text(
            modifier = Modifier.padding(2.dp),
            text = itemValue,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Black,
            fontFamily = FontFamily(
                Font(R.font.inter_regular)
            )
        )
    }
}

@Composable
fun DividerRule(){
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        Divider(
            color = Color.Gray,
            thickness = 1.dp,
            modifier = Modifier.fillMaxWidth(0.9f)
        )
    }

}

@Composable
fun PaymentMethod(method : String, onclick : () -> Unit){
    Card(
        modifier = Modifier
            .heightIn(70.dp, 90.dp)
            .fillMaxWidth()
            .padding(8.dp)
            .clickable { onclick() }
        ,
        elevation = 2.dp,
        backgroundColor = colorResource(R.color.white),
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = method,
                style = MaterialTheme.typography.button,
                color = Color.Black,
                modifier = Modifier
                    .padding(top = 10.dp, start = 10.dp, bottom = 10.dp)
                    .weight(1f),
            )
            IconButton(
                onClick = {
                },
            ) {
                Icon(
                    modifier  = Modifier.size(15.dp),
                    imageVector = Icons.Outlined.ArrowForwardIos,
                    contentDescription = null
                )
            }
        }
    }
}


@Preview
@Composable
fun PaymentItemPreview(){
    PaymentItem(itemTag = "Amount", itemValue = "N50,000")
}