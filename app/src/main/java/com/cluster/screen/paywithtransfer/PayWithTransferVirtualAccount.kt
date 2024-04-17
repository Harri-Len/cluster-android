package com.cluster.screen.paywithtransfer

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.sharp.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.components.BORDER_THICKNESS
import com.cluster.core.ui.widget.DialogProvider

@Composable
fun PayWithTransferVirtualAccount(
    navController: NavController,
    dialogProvider : DialogProvider,
){
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current


}

@Composable
fun VirtualAccountNumbersItem(
    accountNumberName : String,
    virtualAccountNumber: String,
    onClickEditButton : () -> Unit,
    onClickCopyButton : (String) -> Unit
){
    val background = Color.Transparent
    val textColor = MaterialTheme.colors.onSurface.copy(1f)
    Row(
        modifier = Modifier
            .clickable(onClick = onClickEditButton)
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
                    Image(
                        painter = painterResource(id = R.drawable.ic_bank_building),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(MaterialTheme.colors.onSurface.copy(0.7f)),
                        modifier = Modifier
                            .padding(5.dp)
                            .size(24.dp),
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(start = 10.dp, end = 10.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        color = textColor,
                        text = accountNumberName,
                        maxLines = 1,
                        fontFamily = FontFamily(Font(R.font.rajdhani)),
                        fontSize = 16.sp,
                        style = MaterialTheme.typography.subtitle1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = virtualAccountNumber ?: "",
                        maxLines = 1,
                        fontSize = 13.sp,
                        fontFamily = FontFamily(Font(R.font.rajdhani)),
                        style = MaterialTheme.typography.caption,
                        color = colorResource(R.color.colorPrimary),
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth(),
                    )
                }

                Box(modifier = Modifier
                    .size(50.dp)
                    .padding(10.dp)
                    .align(Alignment.CenterVertically)
                    .clickable { onClickEditButton() }
                ){
                    IconButton(
                        onClick = {  },
                        modifier = Modifier
                            .padding(5.dp)
                            .size(30.dp),
                        content = {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit",
                                tint = colorResource(R.color.ef_grey)
                            )
                        }
                    )
                }

                Box(modifier = Modifier
                    .size(50.dp)
                    .padding(10.dp)
                    .align(Alignment.CenterVertically)
                ){
                    IconButton(
                        onClick = {
                            onClickCopyButton(virtualAccountNumber)
                        },
                        modifier = Modifier
                            .padding(5.dp)
                            .size(30.dp),
                        content = {
                            Icon(
                                imageVector = Icons.Sharp.ContentCopy,
                                contentDescription = "Copy",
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
fun PreviewVirtualAccountNumberItem(){
    VirtualAccountNumbersItem(
        accountNumberName = "Jegede Ajibola Oluwatosin",
        virtualAccountNumber = "1100223443",
        onClickEditButton = ({}),
        onClickCopyButton = ({})
    )
}