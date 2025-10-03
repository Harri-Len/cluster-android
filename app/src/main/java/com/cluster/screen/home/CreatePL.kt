
package com.cluster.screen.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.ExposedDropdownMenuBox
import androidx.compose.material.ExposedDropdownMenuDefaults
import androidx.compose.material.TextField
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Text
import androidx.compose.material.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.toLowerCase
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.components.SharedViewModel

@Composable
fun CreatePaymentLink(navigator: NavController, linker: SharedViewModel = viewModel()) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    if (!submitted){
        Column {
            Row(modifier = Modifier.fillMaxWidth().height(45.dp).background(color = Color(
                231,
                123,
                22,
                255
            )
            ), verticalAlignment = Alignment.CenterVertically) {
                Image(painter = painterResource(R.drawable.ic_arrow_back), contentDescription = "Go back")
                Spacer(modifier = Modifier.size(2.dp))
                Column(modifier = Modifier.fillMaxWidth(0.4f).fillMaxHeight(), horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Center) {
                    Text(text = "Create Payment", fontSize = 14.sp, color = Color(255,255,255), modifier = Modifier.fillMaxWidth(1f))
                }
            }
            Spacer(modifier = Modifier.size(14.dp))
            TextField(value = name, modifier = Modifier.fillMaxWidth(1f), onValueChange = {newText -> name = newText}, label = {Text(text="Link Name")}, placeholder = {Text(text = "Enter Link name")}, colors = TextFieldDefaults.textFieldColors(
                focusedIndicatorColor = Color(231,123,22,255),
                focusedLabelColor = Color(0,0,0),
                unfocusedLabelColor = Color(101, 101, 101, 255)
            ))
            Spacer(modifier = Modifier.size(14.dp))
            TextField(value = description, modifier = Modifier.fillMaxWidth(1f), onValueChange = { newText -> description = newText}, label = {Text(text="Link Description")}, placeholder = {Text(text = "Enter Link description")}, colors = TextFieldDefaults.textFieldColors(
                focusedIndicatorColor = Color(231,123,22,255),
                focusedLabelColor = Color(0,0,0),
                unfocusedLabelColor = Color(101, 101, 101, 255)
            ))
            Spacer(modifier = Modifier.size(14.dp))
            TextField(value = options, modifier = Modifier.fillMaxWidth(1f), onValueChange = { newOpt -> options = newOpt}, label = {Text(text = "Amount Type")}, placeholder = {Text(text = "Enter an Amount Type, e.g. Flexible amount")}, colors = TextFieldDefaults.textFieldColors(
                placeholderColor = Color(89, 89, 89, 255),
                focusedIndicatorColor = Color(231,123,22,255),
                unfocusedLabelColor = Color(101,101,101,255),
                focusedLabelColor = Color(0,0,0)
            ))
            Spacer(modifier = Modifier.size(14.dp))
            TextField(value = amount, modifier = Modifier.fillMaxWidth(1f), onValueChange = { newamount -> amount = newamount}, label = {Text(text="Minimum amount")}, placeholder = {Text(text = "Enter Minimum amount")}, colors = TextFieldDefaults.textFieldColors(
                focusedIndicatorColor = Color(231,123,22,255),
                focusedLabelColor = Color(0,0,0),
                unfocusedLabelColor = Color(101, 101, 101, 255)
            ))
            Spacer(modifier = Modifier.size(14.dp))
            Button(onClick = {submitted = true}, modifier = Modifier.fillMaxWidth(1f), colors = ButtonDefaults.buttonColors(backgroundColor = Color(231,123,22,255))) {
                Text(text = "Create payment")
            }
        }
    } else {
        ConfirmPaymentLink(name = name, description = description, option = options, amount = amount)
    }
}

@Composable
fun ConfirmPaymentLink(name: String, amount: String, description: String, option: String, navigator: NavController) {
    var popup by remember { mutableStateOf(false) }

    Column (modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth().height(47.dp).background(color = Color(255,255,255), shape = RoundedCornerShape(11.dp))) {
            Column(modifier = Modifier.offset(5.dp, 0.dp)) {
                Text(text = name, fontSize = 13.sp)
                Spacer(modifier = Modifier.size(8.dp))
                Text(text = "N$amount", color = Color.Green, fontSize = 12.sp)
                Spacer(modifier = Modifier.size(6.dp))
                Text(text = description, color = Color.Gray, fontSize = 10.sp)
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        Button(modifier = Modifier.fillMaxWidth(), onClick = {popup = true}, colors = ButtonDefaults.buttonColors(
            backgroundColor = Color(231, 123, 22, 255),
        )) {
            Text(text = "Confirm", color = Color(255,255,255))
        }
        if (popup) {
            Dialog(onDismissRequest = {popup = false}) {
                Box(modifier = Modifier.background(color = Color(255,255,255), shape = RoundedCornerShape(16.dp)).padding(20.dp)) {
                    Column {
                        Image(painter = painterResource(R.drawable.confirmation), contentDescription = "Confirmation image", modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.size(5.dp))
                        Text(text = "SUCCESS", fontSize = 21.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.size(9.dp))
                        Text(text = "Payment link ${name.lowercase()} has successfully been created", textAlign = TextAlign.Center, color = Color.Gray)
                        ClickableText(text = AnnotatedString(text = "http://clusterpayment/${name.substring(0, 4)}"), style = TextStyle(
                            color = Color.Blue,
                            textAlign = TextAlign.Center
                        ), onClick = {null})
                        Spacer(modifier = Modifier.size(9.dp))
                        Button(onClick = {
                            popup = false,
                            navigator.navigate(Routes.PaymentLinks)
                        }, colors = ButtonDefaults.buttonColors(
                            backgroundColor = Color(231,123,22,255)
                        )) {
                            Text(text = "Close")
                        }
                    }

                }
            }
        }
    }
}