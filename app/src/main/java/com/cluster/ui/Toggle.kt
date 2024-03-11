package com.cluster.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.SwitchDefaults
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cluster.R

@Composable
fun Toggle(
    text : String,
    onShowDialog : () -> Unit,
    status : Boolean
) {

    Row(
        modifier = Modifier
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row (
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
                ) {
            Image(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colors.onSurface.copy(0.6f)),
                modifier = Modifier
                    .padding(start = 16.dp, end = 5.dp, top = 16.dp, bottom = 16.dp)
                    .size(24.dp),
            )

            Text(
                modifier = Modifier.padding(10.dp),
                color = MaterialTheme.colors.onSurface.copy(0.6f),
                style = MaterialTheme.typography.body1,
                text=text
            )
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
}