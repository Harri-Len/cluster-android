package com.cluster.authentication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cluster.R
import com.cluster.ui.DialogButton


@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun customDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
){
    Dialog(onDismissRequest = onDismiss,
        content = content,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    )
}



@Composable
fun getOTP(
    onDismiss: () -> Unit,
    confirmToken : () -> Unit,
    resendToken : () -> Unit,
    value : String,
    location : String,
    onValueChange : (value : String) -> Unit
){
    customDialog(
        onDismiss = {onDismiss()},
        content = {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(320.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colorResource(id = R.color.design_default_color_background))
                .padding(10.dp)
        ){
            Text(
                modifier = Modifier
                    .padding(10.dp)
                    .align(Alignment.CenterHorizontally),
                text="OTP Verification",
                style = MaterialTheme.typography.h4
            )
            Text(
                modifier = Modifier
                    .padding(10.dp)
                    .align(Alignment.CenterHorizontally),
                text="Please input token sent to your $location",
                style = MaterialTheme.typography.body1
            )
            OutlinedTextField(
//                label = { Text(text = "Token") },
                value = value,
                onValueChange = {
                    val maxLength = 5
                    if(it.length <= maxLength) {
                        onValueChange(it)
                    }
                },
                textStyle =  LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontSize = 30.sp),
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(5.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                isError = value.isBlank()
            )
            DialogButton(modifier = Modifier,
                onClick = { confirmToken()
            }) {
                Text("Confirm Token")
            }
            Text("Resend Token",
                textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .clickable {
                    resendToken()
                }
                .align(Alignment.CenterHorizontally))
        }
    })
}

@Composable
fun Disable2FA(
    confirm : () -> Unit,
    dismiss : () -> Unit,
    onDismiss: () -> Unit,
    showTermsAndConditions : () -> Unit
){
    customDialog(onDismiss = { onDismiss() },
    content ={
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .width(330.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(colorResource(id = R.color.design_default_color_background))
        ){
            Row(horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                .fillMaxWidth()
                .background(colorResource(id = R.color.colorPrimary))){
                Text("DISABLE 2FA",
                    modifier = Modifier
                        .padding(10.dp),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.h6
                )
            }

            Text(
                text = """
                Are you sure you want to disable 2FA ?
                Funds can be transferred out of your 
                account without second level 
                authentication if you do this.
                      """.trimIndent(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.body1,
                modifier = Modifier
                    .padding(vertical=25.dp, horizontal = 10.dp)
            )

            Row(modifier= Modifier.fillMaxWidth().align(Alignment.CenterHorizontally),
                horizontalArrangement = Arrangement.Center){
                Text("By clicking Proceed, you agree to the",
                        textAlign = TextAlign.Start,
                    style = TextStyle(
                        fontSize = 12.sp,
                        color = Color.Gray)
                )
                Text(" terms and condition",
                    textAlign = TextAlign.Start,
                    color = Color.Blue,
                    style = TextStyle(
                        fontSize = 12.sp),
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .clickable {showTermsAndConditions()}
                )
            }
            Row(modifier = Modifier.fillMaxWidth().padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
                ){
                Button(
                    modifier = Modifier
                        .padding(10.dp),
                    colors = ButtonDefaults.buttonColors(
                            contentColor = Color.Gray, backgroundColor = Color.Transparent),
                    onClick = {dismiss()}
                ){
                    Text("CANCEL")
                }
                Button(
                    modifier = Modifier
                        .padding(10.dp),
                    onClick = {confirm()}
                ){
                    Text("PROCEED")
                }
            }
        }
    })
}

@Composable
fun Enable2FA(
    confirm : () -> Unit,
    dismiss : () -> Unit,
    onDismiss: () -> Unit,
    showTermsAndConditions : () -> Unit
){
    customDialog(onDismiss = { onDismiss() },
        content ={
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(330.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colorResource(id = R.color.design_default_color_background))
            ){
                Row(horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                    .fillMaxWidth()
                    .background(colorResource(id = R.color.colorPrimary))){
                    Text("ENABLE 2FA",
                        modifier = Modifier
                            .padding(10.dp),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.h6
                    )
                }

                Text(
                    text = """
                Are you sure you want to enable 2FA ?
                Funds transfer would require 2FA if you
                do this.
                      """.trimIndent(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.body2,
                    modifier = Modifier
                        .padding(vertical=20.dp, horizontal = 10.dp)
                )

                Row(modifier= Modifier.fillMaxWidth().align(Alignment.CenterHorizontally),
                    horizontalArrangement = Arrangement.Center){
                    Text("By clicking Proceed, you agree to the",
                        textAlign = TextAlign.Start,
                        style = TextStyle(
                            fontSize = 12.sp,
                            color = Color.Gray)
                    )
                    Text(" terms and condition",
                        textAlign = TextAlign.Start,
                        color = Color.Blue,
                        style = TextStyle(
                            fontSize = 12.sp),
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .clickable {showTermsAndConditions()}
                    )
                }
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ){
                    Button(
                        modifier = Modifier
                            .padding(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            contentColor = Color.Gray, backgroundColor = Color.Transparent
                        ),
                        onClick = {dismiss()}
                    ){
                        Text("CANCEL")
                    }
                    Button(
                        modifier = Modifier
                            .padding(10.dp),
                        onClick = {confirm()}
                    ){
                        Text("PROCEED")
                    }
                }
            }
        })
}


@Composable
fun ShowTermsAndCondition(
    confirm : () -> Unit,
    dismiss : () -> Unit,
    onDismiss: () -> Unit,
){
    customDialog(onDismiss = { onDismiss() },
        content ={
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .width(330.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(colorResource(id = R.color.design_default_color_background))
            ){
                Row(horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colorResource(id = R.color.colorPrimary))){
                    Text("Terms and Conditions",
                        modifier = Modifier
                            .padding(20.dp),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.h6
                    )
                }
                Text(
                    text = """
                        Terms and Condition
                      """.trimIndent(),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.body2,
                    modifier = Modifier
                        .padding(30.dp)
                )
                Row(modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ){
                    Button(
                        modifier = Modifier
                            .padding(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            contentColor = Color.Gray, backgroundColor = Color.Transparent
                        ),
                        onClick = {dismiss()}
                    ){
                        Text("CANCEL")
                    }
                    Button(
                        modifier = Modifier
                            .padding(10.dp),
                        onClick = {confirm()}
                    ){
                        Text("PROCEED")
                    }
                }
            }
        })
}
