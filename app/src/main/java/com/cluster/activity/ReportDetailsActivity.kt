package com.cluster.activity

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.widget.TextView
import com.cluster.R
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.CreditClubActivity
import com.cluster.databinding.ActivityReportBinding
import com.cluster.databinding.ActivityReportBindingImpl
import com.cluster.ui.dataBinding

class ReportDetailsActivity : CreditClubActivity(R.layout.activity_report_details) {
    private val transactionGroup = institutionConfig.transactionTypes
    private var selectedTransactionType = if(transactionGroup.isEmpty()) TransactionType.Nothing else transactionGroup.first()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reportType = findViewById<TextView>(R.id.reportTypeContentTv)
        reportType.text = selectedTransactionType.label
    }
}