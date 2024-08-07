package com.cluster.receiptDetails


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
fun printButton(
    print : () -> Unit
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
            print()
        }) {
        Image(
            painter = painterResource(id = R.drawable.printer),
            contentDescription = null,
            modifier = Modifier
                .size(20.dp, 20.dp) ,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.tint(colorResource(id = R.color.colorPrimary))
        )

        Text(
            modifier = Modifier.padding(5.dp),
            text = "Print Receipt",
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
fun shareButton(
    share : () -> Unit
){
   Button(
       modifier = Modifier
           .padding(5.dp)
           .height(50.dp),
       shape = RoundedCornerShape(8.dp),
       colors = ButtonDefaults.buttonColors(
           backgroundColor = Color.White
       ),
       onClick = {
       share()
   }) {
       Image(
           painter = painterResource(id = R.drawable.ic_menu_share),
           contentDescription = null,
           modifier = Modifier,
           contentScale = ContentScale.Crop,
           colorFilter = ColorFilter.tint(colorResource(id = R.color.colorPrimary))
       )
       Text(
           modifier = Modifier.padding(5.dp),
           text = "Share E-Receipt",
           fontSize = 10.sp,
           fontWeight = FontWeight.Normal
       )
   }
}

@Composable
fun checkStatusButton(
    checkStatus : () -> Unit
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
            checkStatus()
        }) {
        Image(
            painter = painterResource(id = R.drawable.solar_share_linear),
            contentDescription = null,
            modifier = Modifier
                .size(20.dp, 20.dp) ,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.tint(colorResource(id = R.color.colorPrimary))
        )

        Text(
            modifier = Modifier.padding(5.dp),
            text = "Check Status",
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal
        )
    }
}
@Preview
@Composable
fun showButton(){
    checkStatusButton {

    }
}
