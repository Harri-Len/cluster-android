package com.cluster.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R

@Composable
fun PLSection(name: String, date: String) {
    Row(modifier = Modifier.fillMaxWidth().height(50.dp).background(color = Color(
        255,
        255,
        255,
        255
    ), shape = RoundedCornerShape(8.dp))) {
        Column(modifier = Modifier.fillMaxWidth(0.45f).fillMaxHeight().offset(x = 18.dp, y = 2.dp)) {
            Text(text = name, color = Color(0,0,0), fontSize = 17.sp)
            Text(text = "Date Created: $date", color = Color(82, 82, 82, 255), fontSize = 13.sp)
        }
        Row(modifier = Modifier.fillMaxWidth().fillMaxHeight(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Image(
                painter = painterResource(R.drawable.ic_001_arrows),
                contentDescription = "The arrow",
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
@Preview(showBackground = false)
@Composable
fun SectionPreview() {
    PLSection(name = "Payment Link 1", date = "03-04-2025")
}