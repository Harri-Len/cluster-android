package com.cluster.receiptDetails


import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R


@Composable
fun BaseReceiptButton(
    @DrawableRes drawableRes : Int,
    onClick : () -> Unit,
    buttonText : String

){
    Button(
        modifier = Modifier
            .padding(5.dp)
            .height(50.dp),
        colors = ButtonDefaults.buttonColors(
            backgroundColor = Color.White
        ),
        shape = RoundedCornerShape(8.dp),
        onClick = {
           onClick()
        }){
        Image(
            painter = painterResource(id = drawableRes),
            contentDescription = "$buttonText icon",
            modifier = Modifier
                .size(20.dp, 20.dp) ,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.tint(colorResource(id = R.color.colorPrimary))
        )
        Text(
            modifier = Modifier.padding(5.dp),
            text = buttonText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal
        )
    }
}


@Composable
fun printButton(
    print : () -> Unit
){
    BaseReceiptButton(drawableRes = R.drawable.printer, onClick = { print()}, buttonText = "Print Receipt")
}

@Composable
fun shareButton(
    share : () -> Unit
){
    BaseReceiptButton(drawableRes = R.drawable.ic_menu_share, onClick = { share()}, buttonText = "Share E-Receipt")
}

@Composable
fun checkStatusButton(
    checkStatus : () -> Unit
){
    BaseReceiptButton(drawableRes = R.drawable.solar_share_linear, onClick = { checkStatus()}, buttonText = "Check Status")
}
@Preview
@Composable
fun showButton(){
    checkStatusButton {

    }
}
