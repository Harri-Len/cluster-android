package com.cluster.receiptDetails

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clickable{
                print()
            }
            .background(colorResource(id = R.color.white))
            .padding(5.dp)
            .clip(RoundedCornerShape(8.dp))
            .shadow(4.dp, shape = RoundedCornerShape(8.dp))
    ){
        Image(
            painter = painterResource(id = R.drawable.bills_payment_icon),
            contentDescription = null,
            modifier = Modifier,
            contentScale = ContentScale.Crop
        )

        Text(
            modifier = Modifier.padding(5.dp),
            text = "Print E-Receipt",
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
fun shareButton(
    share : () -> Unit
){
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .background(colorResource(id = R.color.white))
            .clickable{
                share()
            }
            .padding(5.dp)
            .clip(RoundedCornerShape(8.dp))
            .shadow(4.dp, shape = RoundedCornerShape(8.dp))
    ){
        Image(
            painter = painterResource(id = R.drawable.bills_payment_icon),
            contentDescription = null,
            modifier = Modifier,
            contentScale = ContentScale.Crop
        )

        Text(
            modifier = Modifier.padding(5.dp),
           text = "Share E-Receipt",
            fontSize = 10.sp,
            fontWeight = FontWeight.Normal
        )
    }
}

@Preview
@Composable
fun showShareButton(){
    shareButton {

    }
}