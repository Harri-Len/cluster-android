package com.cluster.screen.goKollect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowForwardIos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.fragment.BillPaymentViewModel
import com.cluster.ui.AppCTButton
import com.cluster.ui.CreditClubAppBar
import kotlinx.coroutines.launch

enum class CurrentPage(val pageName : String){
    FirstPage("Payment Details"),
    SecondPage("Payment"),
    ThirdPage("Confirm Transaction")
}

enum class PaymentType(val type : String){
    CT("Card Transfer"),
    PWT("Pay With Transfer")
}

@Composable
fun GoKollect(
    navController: NavController
){
    val paymentViewModel : BillPaymentViewModel = viewModel()
    val invoiceData by paymentViewModel.paymentDetails.collectAsState()
    var currentPage: CurrentPage? by rememberSaveable { mutableStateOf(CurrentPage.FirstPage) }
    var paymentMethod by remember {mutableStateOf(PaymentType.PWT.type) }

    var title = when (currentPage) {
        CurrentPage.FirstPage -> stringResource(R.string.payment_details)
        CurrentPage.SecondPage -> stringResource(R.string.payment)
        else -> stringResource(R.string.confirm_transaction)
    }

    Column(
        modifier = Modifier
            .background(colorResource(R.color.menuBackground))
            .fillMaxSize(),
    ) {
        CreditClubAppBar(
            title = title,
            onBackPressed = {
                navController.popBackStack()
            }
        )
        when(currentPage){
            CurrentPage.FirstPage ->
                Column(modifier = Modifier.weight(1f)) {
                    if(currentPage == CurrentPage.FirstPage){
                        PaymentItem(itemTag = "Amount", itemValue = invoiceData?.amount.toString())
                        Divider(color = Color.Gray, thickness = 1.dp, modifier = Modifier.fillMaxWidth())
                        PaymentItem(itemTag = "Payer Details", itemValue = invoiceData?.customerName.toString())
                        Divider(color = Color.Gray, thickness = 1.dp, modifier = Modifier.fillMaxWidth())
                        PaymentItem(itemTag = "Category", itemValue = invoiceData?.serviceType.toString())
                    }
                }
            CurrentPage.SecondPage ->
                Column(modifier = Modifier.weight(1f)) {
                    PaymentMethod(method = "Card Transfer") {
                        currentPage = CurrentPage.ThirdPage
                        paymentMethod = PaymentType.CT.type
                    }
                    PaymentMethod(method = "Pay With Transfer") {
                        currentPage = CurrentPage.ThirdPage
                        paymentMethod = PaymentType.PWT.type
                    }
                }
            else ->
                Column(modifier = Modifier.weight(1f)) {
                    PaymentItem(itemTag = "Payment reference", itemValue = invoiceData?.reference.toString())
                    Divider(color = Color.Gray, thickness = 1.dp, modifier = Modifier.fillMaxWidth())
                    PaymentItem(itemTag = "Amount", itemValue = invoiceData?.amount.toString())
                    Divider(color = Color.Gray, thickness = 1.dp, modifier = Modifier.fillMaxWidth())
                    PaymentItem(itemTag = "Payer Details", itemValue = invoiceData?.customerName.toString())
                    Divider(color = Color.Gray, thickness = 1.dp, modifier = Modifier.fillMaxWidth())
                    PaymentItem(itemTag = "Payment method", itemValue = paymentMethod)
            }
        }
        if(currentPage == CurrentPage.FirstPage || currentPage == CurrentPage.ThirdPage){
            AppCTButton(
                onClick = {
                    currentPage = CurrentPage.ThirdPage
                }, isEnabled = true) {
                Text(
                    text = when(currentPage){
                        CurrentPage.FirstPage -> stringResource(id = R.string.proceed_to_payment)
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
        modifier = Modifier
    ) {
        Text(
            text = itemTag
        )
        Text(
            text = itemValue,

        )
    }
}

@Composable
fun PaymentMethod(method : String, onclick : () -> Unit){
    Card(
        modifier = Modifier
            .heightIn(50.dp, 70.dp)
            .fillMaxWidth()
            .padding(6.dp)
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
                    .padding(horizontal = 10.dp)
                    .weight(1f),
            )
            IconButton(
                onClick = {
                },
            ) {
                Icon(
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