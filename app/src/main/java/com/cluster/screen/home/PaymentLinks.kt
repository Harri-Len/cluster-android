package com.cluster.screen.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.Navigator
import com.cluster.R
import com.cluster.Routes
import com.cluster.components.PLSection

data class PL(val name: String, val date: String)
val PaymentLinks = listOf(
    PL("Payment Link 1", "02-03-2022"),
    PL("Payment Link 2", "05-05-2022"),
    PL("Payment Link 3", "8-11-2022"),
    PL("Payment Link 4", "21-01-2023"),
    PL("Payment Link 5", "13-04-2023"),
    PL("Payment Link 6", "21-04-2023"),
    PL("Payment Link 7", "05-05-2023"),
    PL("Payment Link 8", "11-05-2023"),
    PL("Payment Link 9", "23-05-2023"),
    PL("Payment Link 10", "27-05-2023"),
    PL("Payment Link 11", "19-11-2023"),
    PL("Payment Link 12", "21-03-2024"),
)

@Composable
fun PaymentLinks(navigator: NavController) {
    Scaffold(bottomBar = {
        Button(onClick = {navigator.navigate(Routes.CreatePaymentLink)}, colors = ButtonDefaults.buttonColors(backgroundColor = Color(231, 123, 22, 255)), modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(text = "Create payment")
        }
    }, modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth().height(45.dp).background(color = Color(
                231,
                123,
                22,
                255
            )
            ), verticalAlignment = Alignment.CenterVertically) {
                Image(painter = painterResource(R.drawable.ic_arrow_back), contentDescription = "Go back")
                Spacer(modifier = Modifier.size(2.dp))
                Column(modifier = Modifier.fillMaxWidth(0.3f).fillMaxHeight(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
                    Text(text = "Payment Links", fontSize = 14.sp, color = Color(255,255,255))
                }
            }
            Spacer(modifier = Modifier.size(8.dp))
            Column(modifier = Modifier.fillMaxSize(1f)) {
                PaymentLinks.map { pay ->
                    Column(modifier = Modifier.fillMaxWidth().height(25.dp)) {
                        PLSection(name = pay.name, date = pay.date)
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                }
            }
        }
    }
}