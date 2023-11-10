package com.cluster.activity

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.TextView
import androidx.compose.ui.platform.ComposeView
import com.cluster.R
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.databinding.ActivityReportBinding
import com.cluster.databinding.ActivityReportBindingImpl
import com.cluster.receiptDetails.printButton
import com.cluster.receiptDetails.shareButton
import com.cluster.ui.dataBinding

class ReportDetailsActivity : CreditClubActivity(R.layout.activity_report_details) {
    private val transactionGroup = institutionConfig.transactionTypes
    private var selectedTransactionType = if(transactionGroup.isEmpty()) TransactionType.Nothing else transactionGroup.first()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reportType = findViewById<TextView>(R.id.reportTypeContentTv)
        reportType.text = selectedTransactionType.label

        val composeView1 = findViewById<ComposeView>(R.id.composeView)
        val composeView2 = findViewById<ComposeView>(R.id.composeView2)
        val composeView3 = findViewById<ComposeView>(R.id.compose_view)

        composeView2.setContent {
            shareButton {

            }
        }
        composeView3.setContent {
            printButton {

            }
        }

    }
}