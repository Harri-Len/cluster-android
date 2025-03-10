package com.cluster

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import com.cluster.core.ui.CreditClubActivity
import com.cluster.databinding.ActivityReportBinding
import com.cluster.databinding.ActivityTermsBinding
import com.cluster.ui.dataBinding

class TermsActivity : CreditClubActivity(R.layout.activity_terms) {
    private val binding: ActivityTermsBinding by dataBinding()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding.home.setOnClickListener{
            onBackPressed()
        }
    }
}