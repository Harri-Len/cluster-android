package com.cluster.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R
import com.cluster.components.BORDER_THICKNESS

@Composable
fun Toggle(
    text : String,
    titleDescription : String = "",
    onShowDialog : () -> Unit,
    status : Boolean
) {

    Row(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    Box(modifier = Modifier
                        .size(50.dp)
                        .padding(10.dp)
                        .clip(CircleShape)
                        .background(colorResource(id = R.color.unreadColor))
                    ){
                        Image(
                            painter = painterResource(id = R.drawable.padlock_icon),
                            contentDescription = null,
                            colorFilter =  ColorFilter.tint(MaterialTheme.colors.onSurface.copy(0.7f)),
                            modifier = Modifier
                                .padding(5.dp)
                                .size(24.dp),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .padding(start = 10.dp, end = 10.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            color = MaterialTheme.colors.onSurface.copy(1f),
                            text = text,
                            maxLines = 1,
                            fontSize = 16.sp,
                            style = MaterialTheme.typography.subtitle1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = titleDescription ?: "",
                            maxLines = 1,
                            fontSize = 10.sp,
                            style = MaterialTheme.typography.caption,
                            color = colorResource(R.color.ef_grey),
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth(),
                        )
                    }
                }

                Switch(
                    checked = status,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colorResource(id = R.color.colorPrimary)
                    ),
                    onCheckedChange = {
                        onShowDialog()
                    }
                )
            }
            Box(modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp)
                .height(BORDER_THICKNESS.dp)
                .background(colorResource(id = R.color.ef_grey))
            )
        }
    }
}

@Preview
@Composable
fun PreviewToggle(){
    Toggle(
        text = "Funds Transfer 2FA",
        titleDescription = "Setup 2FA for Funds transfer",
        onShowDialog = { /*TODO*/ },
        status = true)
}