package com.cluster.fragment

import android.graphics.Bitmap
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.ripple.rememberRipple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.databinding.DataBindingUtil
import androidx.fragment.app.activityViewModels
import coil.compose.AsyncImage
import com.bumptech.glide.Glide
import com.cluster.R
import com.cluster.core.data.api.NotificationService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.model.Notification
import com.cluster.core.data.model.NotificationRequest
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.*
import com.cluster.databinding.NotificationDetailDialogBinding
import com.cluster.databinding.NotificationFragmentBinding
import com.cluster.fragment.notification.NotificationTag
import com.cluster.ui.dataBinding
import com.cluster.ui.theme.CreditClubTheme
import com.google.accompanist.insets.ProvideWindowInsets
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.*

class NotificationFragment : CreditClubFragment(R.layout.notification_fragment) {
    private val binding by dataBinding<NotificationFragmentBinding>()
    private val viewModel by activityViewModels<NotificationViewModel>()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        (activity as AppCompatActivity).setSupportActionBar(binding.toolbar)
        (activity as AppCompatActivity).supportActionBar?.setDisplayHomeAsUpEnabled(true)
        binding.viewModel = viewModel
        binding.composeView.setContent {
            CreditClubTheme {
                ProvideWindowInsets {
                    NotificationsContent()
                }
            }
        }
        mainScope.launch {
            viewModel.getCurrentNotifications(notificationService,localStorage)
        }
        binding.swipeRefreshLayout.setOnRefreshListener {
            mainScope.launch {
                getNotifications()
            }
        }
    }

    @Composable
    private fun NotificationsContent() {
        val notifications by viewModel.notificationList.collectAsState()
        var isTransactionTagSelected by remember { mutableStateOf(true) }
        var isAnnouncementTagSelected by remember { mutableStateOf(false) }

        Column(
            modifier = Modifier
        ) {
            Row(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 15.dp, start = 10.dp, end = 10.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                NotificationTag(
                    value = "Transactions",
                    isSelected = isTransactionTagSelected,
                    onClick = {
                        isTransactionTagSelected = true
                        isAnnouncementTagSelected = false
                    }
                )

                NotificationTag(
                    value = "Updates",
                    isSelected = isAnnouncementTagSelected,
                    onClick = {
                        isTransactionTagSelected = false
                        isAnnouncementTagSelected = true
                    }
                )
            }
            LazyColumn(
                modifier = Modifier
                    .background(MaterialTheme.colors.surface),
            ) {
                items(notifications, key = { it.id }) {
                  if(it.kind == 1 && isTransactionTagSelected || it.kind == 0 && isAnnouncementTagSelected) {
                        NotificationItem(
                            notification = it,
                            onClick = {
                                showDetails(it)
                            }
                        )
                  }
                }
            }
        }
    }

    private suspend fun getNotifications() {
        binding.swipeRefreshLayout.isRefreshing = true
        val (response, error) = safeRunIO {
            notificationService.getNotifications(
                NotificationRequest(
                    localStorage.agentPhone,
                    localStorage.institutionCode,
                    20,
                    0
                )
            )
        }

        if (response != null) {
            viewModel.notificationList.value = response.response ?: emptyList()
            viewModel.totalNotification.value = response.total ?: 0
        }
        if (error != null) dialogProvider.showError(error)
        binding.swipeRefreshLayout.isRefreshing = false
    }

    private fun showDetails(notification: Notification) {
        val dialog = requireContext().createDialog()
        val layoutInflater = LayoutInflater.from(requireContext())
        val binding = DataBindingUtil.inflate<NotificationDetailDialogBinding>(
            layoutInflater,
            R.layout.notification_detail_dialog,
            null,
            false,
        )
        binding.titleTv.text = notification.header
        binding.messageTv.text = notification.message
        binding.dateLoggedTv.text = notification.dateLogged?.replace("T", " ")
        mainScope.launch {
            binding.imageView.setImageBitmap(notification.imageUrl?.let { retrieveNotificationImageById(it) })
        }

        dialog.setContentView(binding.root)
        dialog.show()
        binding.btnDone.setOnClickListener { dialog.dismiss() }
        ioScope.launch {
            readNotification(notification)
        }
        mainScope.launch {
            coroutineScope {
                getNotifications()
            }
        }
    }

    private suspend fun retrieveNotificationImageById(imageUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (imageUrl.isNotBlank()) {
                return@withContext Glide.with(requireContext()).asBitmap()
                    .load(imageUrl)
                    .submit(300, 300)
                    .get()
            }
        } catch (e: Exception) {
            firebaseAnalytics.logEvent("RetrieveNotificationImageException", Bundle().apply {
                firebaseAnalytics.setUserId(localStorage.agent!!.agentCode)
                putString("ImageDownloadException", "Exception : ${e.printStackTrace()}")
            })
        }
        return@withContext null
    }


    private suspend fun readNotification(notification: Notification){
        val agentPhone = localStorage.agentPhone
        val referenceNumber = notification.reference
        val instituteCode = localStorage.institutionCode
        val (response, error) = safeRunIO {
            notificationService.markAsRead(
                agentPhoneNumber = agentPhone,
                institutionCode =  instituteCode,
                reference = referenceNumber
            )
        }
        if(error != null) dialogProvider.showError(error)
        if(response != null){
            if(response.response){
                debug("Notification read successfully")
            }
        }
    }
}

@Composable
private fun NotificationItem(notification: Notification, onClick: () -> Unit) {
    val formattedDate = remember(notification.dateLogged) {
        notification.dateLogged?.toInstant(CREDIT_CLUB_DATE_PATTERN)?.timeAgo()
    }
    val backgroundColour = if(notification.isRead == true) colorResource(id = R.color.white) else colorResource(id = R.color.unreadNotColor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClick = onClick,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberRipple(color = colorResource(R.color.ef_grey)),
            )
            .background(backgroundColour)

    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .fillMaxHeight()
                .padding(start = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ){
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                AsyncImage(
                    model = notification.imageUrl.orEmpty(),
                    placeholder = painterResource(id = R.drawable.card_pan),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 10.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row{
                    Text(
                        notification.header?.uppercase(Locale.ROOT) ?: "",
                        color = colorResource(id = R.color.colorPrimary),
                        maxLines = 1,
                        style = MaterialTheme.typography.subtitle1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formattedDate.orEmpty(),
                        maxLines = 1,
                        style = MaterialTheme.typography.caption,
                        color = colorResource(R.color.ef_grey),
                    )
                }
                Text(
                    text = notification.message ?: "",
                    maxLines = 1,
                    style = MaterialTheme.typography.body1,
                    color = colorResource(R.color.ef_grey),
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth(),
                )
            }

        }

        Divider(startIndent = 0.dp)
    }
}

@Preview
@Composable
private fun NotificationItemPreview() {
    val dateLogged = "2022-11-25T11:18:10"
    LazyColumn {
        items(5) {
            val notification = Notification(
                id = it,
                dateLogged = dateLogged,
                header = "New note $it",
                message = "Very new note $it",
                agentPhoneNumber = "070990239488",
                isActive = true,
                isRead = true,
                reference = "234APPZONEREF",
                type = 1,
                useCase = "PWT_Payment",
                imageUrl = "https://clusterafrica.blob.core.windows.net/cluster-container/TestMFB-logo.jpg",
                kind = 1
            )

            NotificationItem(notification = notification, onClick = {})
        }
    }
}
