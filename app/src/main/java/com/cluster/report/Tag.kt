package com.cluster.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cluster.R
import java.time.format.TextStyle

@Composable
fun Tag(
    value : String,
    clearSelection : () -> Unit
){
   Row(
       horizontalArrangement = Arrangement.Center,
       verticalAlignment = Alignment.CenterVertically,
       modifier = Modifier
           .height(50.dp)
           .padding(5.dp)
           .clip(RoundedCornerShape(40.dp))
           .background(colorResource(id = R.color.colorPrimaryTransparent))
   ) {
       Spacer(modifier = Modifier
           .width(10.dp))
       Text(text = value,
           color = colorResource(id = R.color.BGLight),
           modifier =  Modifier
               .align(Alignment.CenterVertically)
       )
       Spacer(modifier = Modifier
           .width(10.dp))
       IconButton(
           onClick = { clearSelection() },
           modifier = Modifier
               .size(12.dp)
               .align(Alignment.CenterVertically),
           content = {
               Icon(
                   imageVector = Icons.Default.Close,
                   contentDescription = "Cancel",
                   tint = colorResource(id = R.color.BGLight)
               )
           }
       )
       Spacer(modifier = Modifier
           .width(10.dp))
   }
}

@Preview
@Composable
fun showPreview(){
Tag(value = "Date") {
    
}
}
