package com.cluster.report

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cluster.R

@Composable
fun Tag(
    value : String
){
   Row(
       modifier = Modifier
           .padding(5.dp)
           .clip(RoundedCornerShape(5.dp))
           .background(colorResource(id = R.color.colorOnSecondary))
   ) {
       Text(text = value,
            modifier =  Modifier)
       Button(onClick = { /*TODO*/ }) {
           
       }
   }
}

@Preview
@Composable
fun showTag(){
    Tag("Settled")
}