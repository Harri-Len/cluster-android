package com.cluster.screen.paywithtransfer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Button
import androidx.compose.material.ButtonDefaults
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.sharp.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.cluster.R
import com.cluster.Routes
import com.cluster.components.BORDER_THICKNESS
import com.cluster.core.data.api.PayWithTransferService
import com.cluster.core.data.model.GenerateAccountResponse
import com.cluster.core.util.safeRunIO
import com.cluster.ui.AppPWTButton
import com.cluster.ui.CreditClubAppBar
import com.cluster.ui.rememberRetrofitService
import com.cluster.viewmodel.PayWithTransferViewModel
import kotlinx.coroutines.launch

@Composable
fun PayWithTransferVirtualAccount(
    navController: NavController
){
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val payWithTransferViewModel : PayWithTransferViewModel = viewModel()
    val payWithTransferService : PayWithTransferService by rememberRetrofitService()
    val getPosAccountList by payWithTransferViewModel.getPosAccountList.collectAsState()


    LaunchedEffect(key1 = 1) {
        val (response) = safeRunIO {
            payWithTransferService.getPosAccounts()
        }

        response?.data?.let { apiResponse ->
            payWithTransferViewModel.getPosAccountList.value = apiResponse
        }
    }

    Column {
        CreditClubAppBar(
            title = stringResource(R.string.pay_with_transfer),
            onBackPressed = { navController.popBackStack() },
        )
        Box(modifier = Modifier.fillMaxSize()
            .padding(10.dp)) {
            LazyColumn(
                modifier = Modifier
                    .background(MaterialTheme.colors.surface)
                    .align(Alignment.TopStart)
            ) {
                item {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                items(getPosAccountList){
                    VirtualAccountNumbersItem(
                        getPosAccountDetails = it,
                        onClickEditButton = { accountInformation ->
                            navController.navigate(
                                Routes.editPayWithTransferAccount(
                                    accountName = accountInformation.accountName?.ifEmpty { "PWT" },
                                    accountNumber = accountInformation.accountNumber?.ifEmpty { "000" }
                                )
                            )
                        },
                        onClickCopyButton = { accountNumber ->
                            coroutineScope.launch {
                                val clipboardManager =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                val clipData: ClipData = ClipData.newPlainText(
                                    "Account Number",
                                    accountNumber
                                )
                                clipboardManager.setPrimaryClip(clipData)
                                Toast.makeText(
                                    context,
                                    "Account number has been copied",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(60.dp))
                }
            }
            Button(
                modifier = Modifier
                    .padding(start = 40.dp, end = 40.dp, bottom = 20.dp)
                    .height(50.dp)
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                colors = ButtonDefaults.buttonColors(
                    backgroundColor = colorResource(R.color.colorPrimary),
                    contentColor = colorResource(R.color.white),
                ),
                onClick = {
                navController.navigate(
                    Routes.CreatePayWithTransferAccount
                )
            }) {
                Text(
                    text = "Create PWT Account",
                    fontSize = 17.sp,
                    fontStyle = FontStyle.Normal,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }
}

@Composable
fun VirtualAccountNumbersItem(
    getPosAccountDetails: GenerateAccountResponse,
    onClickEditButton : (GenerateAccountResponse) -> Unit,
    onClickCopyButton : (String) -> Unit
){
    val background = Color.Transparent
    val textColor = MaterialTheme.colors.onSurface.copy(1f)
    Row(
        modifier = Modifier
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
                            .size(15.dp)
                            .align(Alignment.Center)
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
                        text = getPosAccountDetails.accountName.orEmpty(),
                        maxLines = 1,
                        fontFamily = FontFamily(Font(R.font.rajdhani)),
                        fontSize = 16.sp,
                        style = MaterialTheme.typography.subtitle1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = getPosAccountDetails.accountNumber.orEmpty(),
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
                ){
                    IconButton(
                        onClick = {
                            onClickEditButton(
                                GenerateAccountResponse(
                                    accountName = getPosAccountDetails.accountName.orEmpty(),
                                    accountNumber = getPosAccountDetails.accountNumber.orEmpty()
                                )
                            ) },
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
                            onClickCopyButton(getPosAccountDetails.accountNumber.orEmpty())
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
        getPosAccountDetails = GenerateAccountResponse(
            "Jegede Ajibola Oluwatosin",
            "11223990499"
        ),
        onClickEditButton = ({}),
        onClickCopyButton = ({})
    )
}

@Preview
@Composable
fun PreviewVirtualAccountScreen(){
    val accountInformation = listOf(
        GenerateAccountResponse("Jegede Ajibola Oluwatosin","1234567890"),
        GenerateAccountResponse("Adekoya Ifedayo Roland", "123455677890"),
        GenerateAccountResponse("Collections Account 3", "09009288394")
    )
    LazyColumn {
        item {
            AppPWTButton(onClick = {}) {
                Text(text = "Create PWT Account",
                    fontSize = 17.sp,
                    fontStyle = FontStyle.Normal,
                    fontWeight = FontWeight.Light
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(10.dp))
        }
        items(accountInformation){
            VirtualAccountNumbersItem(getPosAccountDetails = it, onClickEditButton = {}) {

            }
        }
    }
}