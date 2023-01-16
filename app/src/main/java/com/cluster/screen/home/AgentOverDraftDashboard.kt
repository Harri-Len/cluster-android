package com.cluster.screen.home

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cluster.R
import com.cluster.core.util.format
import com.cluster.core.util.toCurrencyFormat
import com.cluster.ui.theme.CreditClubTheme
import com.cluster.viewmodel.AppViewModel
import org.koin.androidx.compose.inject
import java.time.Instant
import java.time.LocalDate

@Composable
fun AgentOverDraftDashboard(
    onShowHistory: () -> Unit
){
    val appViewModel : AppViewModel = viewModel()
    val agentOverdraftResponse = appViewModel.agentLoanOverdraft.collectAsState()
    val overdraftResponse = agentOverdraftResponse.value
    val convertedDueDate = overdraftResponse?.dueDate?.format("dd MMMM, yyyy")
    val dueDate = overdraftResponse?.dueDate?.format("dd/MM/yyyy")
    val currentDate = LocalDate.now().format("dd/MM/yyyy")
    val dueTime = overdraftResponse?.dueDate?.format("hh:mm:ss")
    val currentTime = Instant.now().format("hh:mm:ss")
    val amountBorrowed = remember(overdraftResponse?.amountBorrowed){
        overdraftResponse?.amountBorrowed?.toCurrencyFormat().toString()
    }
    val interestAccrued = remember(overdraftResponse?.interestAccrued){
        overdraftResponse?.interestAccrued?.toCurrencyFormat().toString()
    }
    var backgroundColor = colorResource(id = R.color.unreadColor)
    var textColor = colorResource(id = R.color.unreadColor)
    var overdueString = remember{""}
//    if(currentDate <= dueDate.toString() && currentTime <= dueTime.toString()){
//        overdueString = "Next repayment due : $convertedDueDate"
//        backgroundColor = colorResource(id = R.color.unreadColor)
//        textColor = colorResource(id = R.color.black)
//    } else if(currentDate == dueDate.toString() && currentTime > dueTime.toString()){
//        overdueString = "Payment overdue since $convertedDueDate"
//        backgroundColor = colorResource(id = R.color.overdueLoanColor)
//        textColor = colorResource(id = R.color.white)
//    } else if(currentDate > dueDate.toString() && currentTime > dueTime.toString()){
//        overdueString = "Payment overdue since $convertedDueDate"
//        backgroundColor = colorResource(id = R.color.overdueLoanColor)
//        textColor = colorResource(id = R.color.white)
//    }

    if(overdraftResponse?.isOverdue == false){
        overdueString = "Next repayment due : $convertedDueDate"
        backgroundColor = colorResource(id = R.color.unreadColor)
        textColor = colorResource(id = R.color.black)
    } else if(overdraftResponse?.isOverdue == true){
        overdueString = "Payment overdue since $convertedDueDate"
        backgroundColor = colorResource(id = R.color.overdueLoanColor)
        textColor = colorResource(id = R.color.white)
    }

    Log.d("OkHttpClient", "Here to check the current time $currentTime")
    Log.d("OkHttpClient", "Here to check the due time $dueTime")
    Log.d("OkHttpClient", "Here to check the due date $dueDate")

    Card(
        modifier = Modifier
            .height(215.dp)
            .fillMaxWidth()
            .padding(6.dp),
        elevation = 2.dp,
        backgroundColor = colorResource(id = R.color.colorBalanceCardBg),
        contentColor = MaterialTheme.colors.onSecondary,
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(start = 15.dp, top = 24.dp, end = 15.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Active Overdraft",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colors.onSecondary,
                    fontFamily = FontFamily(Font(R.font.inter_bold)),
                    modifier = Modifier.weight(1f)
                )
                Card(
                    modifier = Modifier
                        .height(30.dp)
                        .width(90.dp)
                        .clickable(onClick = onShowHistory),
                    shape = RoundedCornerShape(10.dp),
                    backgroundColor = colorResource(id = R.color.unreadColor),
                    contentColor = MaterialTheme.colors.primary
                ) {
                    Column(
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "View history",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily(Font(R.font.inter_medium)),
                        )
                    }

                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            val totalAmountOwed = overdraftResponse?.interestAccrued?.let { interestAccrued ->
                overdraftResponse.amountBorrowed?.plus(
                    interestAccrued
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Text(
                    text = "Total Amount Owed",
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily(
                        Font(R.font.inter_regular, FontWeight.Normal)
                    )
                )
                Text(
                    text = totalAmountOwed?.toCurrencyFormat().toString(),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    fontFamily = FontFamily(
                        Font(R.font.inter_bold)
                    )
                )
            }
            Spacer(modifier = Modifier.height(7.dp))
            Row{
                Column(
                    modifier = Modifier
                        .weight(1f)
                ) {
                    Text(
                        text = "Amount Borrowed",
                        fontSize = 10.sp,
                        fontFamily = FontFamily(
                            Font(R.font.inter_regular, FontWeight.Normal)
                        )
                    )
                    Text(
                        text = amountBorrowed,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily(Font(R.font.inter_bold)),
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Interest Accrued",
                        fontSize = 10.sp,
                        fontFamily = FontFamily(
                            Font(R.font.inter_regular, FontWeight.Normal)
                        )
                    )
                    Text(
                        text = interestAccrued,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily(Font(R.font.inter_bold)),
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(30.dp)
                    .background(Color.Transparent),
                contentAlignment = Alignment.Center

            ){
                Divider(
                        modifier = Modifier
                            .ignoreHorizontalParentPadding(15.dp)
                            .height(30.dp)
                            .background(backgroundColor.copy(alpha = 0.75f))
                            .align(Alignment.Center)
                    )
                Column(
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = overdueString,
                        fontFamily = FontFamily(Font(R.font.inter_regular)),
                        fontSize = 12.sp,
                        color = textColor,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

fun Modifier.ignoreHorizontalParentPadding(horizontal: Dp): Modifier {
    return this.layout { measurable, constraints ->
        val overridenWidth = constraints.maxWidth + 2 * horizontal.roundToPx()
        val placeable = measurable.measure(constraints.copy(maxWidth = overridenWidth))
        layout(placeable.width, placeable.height) {
            placeable.place(0, 0)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun DefaultPreview(){
    CreditClubTheme {
        AgentOverDraftDashboard(
            onShowHistory = {

            }
        )
    }
}