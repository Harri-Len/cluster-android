package com.cluster.receiptDetails

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R
import com.cluster.core.type.TransactionStatus
import com.cluster.pos.Platform


@Composable
fun rowItem(
    item : String,
    itemValue : String
){
    Row(
        modifier = Modifier
            .padding(10.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ){
        Text(
            text=item,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Start,
            modifier = Modifier
                .padding(start=10.dp, end=10.dp)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text=itemValue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.End,
            modifier = Modifier
                .padding(end=10.dp)
            ,
            color = colorResource(id = R.color.colorPrimary)
        )
    }
}

@Composable
fun receiptButton(
    print : () -> Unit,
    share : () -> Unit
){
    if(Platform.hasPrinter) {
        printButton {
            print()
        }
    }
    else {
        shareButton {
            share()
        }
    }

}


@Composable
fun cashInReport(
    custName : String,
    phoneNum : String,
    acctNum : String,
    amount : String,
    date : String,
    tranRef: String,
    print : () -> Unit,
    share : () -> Unit,
){
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ){
            rowItem(item = "Customer Name", itemValue = custName)
            rowItem(item = "Phone Number", itemValue = phoneNum)
            rowItem(item = "Beneficiary Acc. No.", itemValue = acctNum)
            rowItem(item = "Amount", itemValue = amount)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ){
          receiptButton(
              print = { print() },
              share = {share() }
          )
        }
    }

}

@Composable
fun PayWithTransferReport(
    virtualAccountName : String,
    pwtFee : String,
    sender : String,
    amount : String,
    accNum : String,
    bank : String,
    date : String,
    amountSettled : String,
    settlementStatus : String,
    print : () -> Unit,
    share : () -> Unit,
    tranRef : String
){
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Customer Name", itemValue = sender)
            rowItem(item = "Amount Received", itemValue = amount)
            rowItem(item = "PWT Acc. No.", itemValue = accNum)
            rowItem(item = "Senders Bank", itemValue = bank)
            rowItem(item = "Amount Settled", itemValue = amountSettled)
            rowItem(item = "Settlement Status", itemValue = settlementStatus)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
            rowItem(item = "Account Name", itemValue = virtualAccountName)
            rowItem(item = "Fee", itemValue = pwtFee)
        }
        Row(
            modifier = Modifier
                .padding(10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}

@Composable
fun cardTransferReport(
    name : String,
    accNum : String,
    bank: String,
    amountWithdrawn : String,
    amountSent : String,
    transferStatus : String,
    tranRef : String,
    print : () -> Unit,
    share: () -> Unit
){
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Beneficiary Name", itemValue = name)
            rowItem(item = "Beneficiary Account No.", itemValue = accNum)
            rowItem(item = "Beneficiary Bank", itemValue = bank)
            rowItem(item = "Amount Withdrawn", itemValue = amountWithdrawn)
            rowItem(item = "Amount Sent", itemValue = amountSent)
            rowItem(item = "Transfer Status", itemValue = transferStatus)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}

@Composable
fun goKollectReport(
    custName : String,
    paymentMode : String,
    serviceType : String,
    amountWithdrawn : String,
    amountSent : String,
    transferStatus : String,
    gokollectReference : String,
    rrn : String,
    print : () -> Unit,
    share: () -> Unit
){
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Customer Name", itemValue = custName)
            rowItem(item = "Payment Mode", itemValue = paymentMode)
            rowItem(item = "Service Type", itemValue = serviceType)
            rowItem(item = "Amount Withdrawn", itemValue = amountWithdrawn)
            rowItem(item = "Amount Transferred", itemValue = amountSent)
            rowItem(item = "Transfer Status", itemValue = transferStatus)
            rowItem(item = "GoKollect Reference", itemValue = gokollectReference)
            rowItem(item = "Transaction Ref.", itemValue = rrn)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}

@Composable
fun commBankTransferReport(
    acctNum: String,
    amount: String,
    beneficiaryBankName: String,
    date: String,
    tranRef: String,
    print: () -> Unit,
    share: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Beneficiary Account No.", itemValue = acctNum)
            rowItem(item = "Beneficiary Bank", itemValue = beneficiaryBankName)
            rowItem(item = "Amount", itemValue = amount)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}

@Composable
fun tokenWithdrawalReport(
    name : String,
    phoneNum: String,
    acctNum: String,
    amount: String,
    date: String,
    tranRef: String,
    print: () -> Unit,
    share: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Customer Name", itemValue = name)
            rowItem(item = "Customer Phone Num", itemValue = phoneNum)
            rowItem(item = "Customer Acc. Num", itemValue = acctNum)
            rowItem(item = "Amount", itemValue = amount)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}

@Composable
fun accountOpeningReport(
    name : String,
    phoneNum: String,
    date: String,
    tranRef: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Customer Name", itemValue = name)
            rowItem(item = "Customer Phone Num", itemValue = phoneNum)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
    }
}

@Composable
fun localFundsTransferReport(
    beneficiaryAcctNum: String,
    beneficiaryBankName: String,
    agentAcctNum : String,
    amount: String,
    date: String,
    tranRef: String,
    print : () -> Unit,
    share : () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Beneficiary Account No", itemValue = beneficiaryAcctNum)
            rowItem(item = "Beneficiary Bank", itemValue = beneficiaryBankName)
            rowItem(item = "Agent Account No.", itemValue = agentAcctNum)
            rowItem(item = "Amount", itemValue = amount)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}
@Composable
fun POSCashOutReport(
    terminalID : String,
    tranAmount : String,
    amtSettled : String,
    dateSettled : String,
    transactionDate : String,
    transactionStatus : String,
    settlementStatus: String,
    tranRef: String,
    lastStatusUpdate : String,
    print: () -> Unit,
    share: () -> Unit,
    checkCardWithdrawalStatus : () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Terminal ID", itemValue = terminalID)
            rowItem(item = "Transaction Amount", itemValue = tranAmount)
            rowItem(item = "Amount Settled", itemValue = amtSettled)
            rowItem(item = "Transaction Status", itemValue = transactionStatus)
            rowItem(item = "Settlement Status", itemValue = settlementStatus)
            rowItem(item = "Date Settled", itemValue = dateSettled)
            rowItem(item = "Date of Transaction", itemValue = transactionDate)
            rowItem(item = "Last Status Update", itemValue = lastStatusUpdate)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        if (transactionStatus == TransactionStatus.Pending.label) {
            Row(
                modifier = Modifier
                    .padding(top = 30.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                checkStatusButton(
                    checkStatus = { checkCardWithdrawalStatus() }
                )
                receiptButton(
                    print = { print() },
                    share = { share() }
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .padding(top = 30.dp, start = 10.dp, end = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                receiptButton(
                    print = { print() },
                    share = { share() }
                )
            }
        }
    }
}

@Composable
fun airtimeAndBillsPayment(
    custName: String,
    phoneNum : String,
    agentAcctNum: String,
    product : String,
    amount: String,
    date : String,
    tranRef: String,
    print: () -> Unit,
    share: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.BGLight))
        ) {
            rowItem(item = "Customer Name", itemValue = custName)
            rowItem(item = "Customer Phone No.", itemValue = phoneNum)
            rowItem(item = "Agent Account No.", itemValue = agentAcctNum)
            rowItem(item = "Product", itemValue = product)
            rowItem(item = "Amount", itemValue = amount)
            rowItem(item = "Date", itemValue = date)
            rowItem(item = "Transaction Ref.", itemValue = tranRef)
        }
        Row(
            modifier = Modifier
                .padding(top = 30.dp, start = 10.dp, end = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            receiptButton(
                print = { print() },
                share = {share() }
            )
        }
    }
}
@Preview
@Composable
fun showReport(

){
  rowItem(item = "This is a lengthy text to test ", itemValue = "BENJAMIN JEGEDE AYOBAMI")
}

