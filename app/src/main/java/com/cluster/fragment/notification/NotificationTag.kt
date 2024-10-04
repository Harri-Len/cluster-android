package com.cluster.fragment.notification

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R

@Composable
fun NotificationTag(
    value : String,
    isSelected : Boolean,
    onClick : () -> Unit
){
    val backgroundColor = if (isSelected) R.color.colorPrimaryTransparent else R.color.white
    val textColor = if (isSelected) R.color.white else R.color.colorAccentTransparent
    val cornerShape = if (isSelected) 40.dp else 0.dp
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(60.dp)
            .padding(15.dp)
            .clip(RoundedCornerShape(cornerShape))
            .background(colorResource(id = backgroundColor))
            .clickable(onClick = onClick)
    ) {
        Spacer(modifier = Modifier
            .width(10.dp))
        Text(text = value,
            color = colorResource(id = textColor),
            modifier =  Modifier
                .align(Alignment.CenterVertically),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier
            .width(10.dp))
    }
}

@Preview
@Composable
fun ShowNotificationTag(){
    NotificationTag(value = "Transactions", isSelected = false, onClick = {})
}

