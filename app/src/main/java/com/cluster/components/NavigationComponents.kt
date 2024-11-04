package com.cluster.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cluster.R


const val BORDER_THICKNESS = 0.5
@Composable
fun NavigationRow(
    title: String,
    titleDescription : String = "",
    painter: Painter,
    onClick: () -> Unit
) {
    NavigationRow(
        title = title,
        titleDescription = titleDescription,
        image = {
            Image(
                painter = painter,
                contentDescription = null,
                colorFilter = ColorFilter.tint(MaterialTheme.colors.onSurface.copy(0.7f)),
                modifier = Modifier
                    .padding(5.dp)
                    .size(24.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
fun NavigationRow(
    title: String,
    titleDescription: String,
    image: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val background = Color.Transparent
    val textColor = MaterialTheme.colors.onSurface.copy(1f)
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .background(background)
            .fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier
                    .size(50.dp)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(colorResource(id = R.color.unreadColor))
                ){
                    image()
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .padding(start = 10.dp, end = 10.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        color = textColor,
                        text = title,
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

                Box(modifier = Modifier
                    .size(50.dp)
                    .padding(10.dp)
                    .align(Alignment.CenterVertically)
                ){
                    IconButton(
                        onClick = {  },
                        modifier = Modifier
                            .padding(5.dp)
                            .size(24.dp),
                        content = {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_chevron_right_black_24dp),
                                contentDescription = "Cancel",
                                tint = colorResource(R.color.ef_grey)
                            )
                        }
                    )
                }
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
fun PreviewNavigationRow(){
    NavigationRow(
        title = "Mini Statement",
        titleDescription = "Stay Updated with your account inflows and outflows",
        painter = painterResource(id = R.drawable.preferences)
    ){}
}