package com.cluster

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.runtime.mutableStateOf
import androidx.recyclerview.widget.LinearLayoutManager
import com.cluster.utility.FunctionIds
import com.cluster.core.data.request.MiniStatementRequest
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DateInputParams
import com.cluster.core.util.safeRunIO
import com.cluster.core.util.toString
import com.cluster.ui.adapter.MiniStatementAdapter
import com.cluster.ui.dataBinding
import com.cluster.databinding.ActivityMiniStatementBinding
import com.cluster.core.data.api.StaticService
import com.cluster.core.data.api.retrofitService
import com.cluster.report.Tag
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Period

class MiniStatementActivity : CreditClubActivity(R.layout.activity_mini_statement) {
    private val binding: ActivityMiniStatementBinding by dataBinding()
    override val functionId = FunctionIds.AGENT_MINI_STATEMENT

    private val adapter by lazy { MiniStatementAdapter(this, mutableListOf()) }
    private var agentPIN = ""

    private var currentDate = LocalDate.now()
    private var startDate = currentDate.minusDays(6)
    private var composeStartDate = mutableStateOf(startDate.toString("uuuu-MM-dd"))
    private var composeCurrentDate = mutableStateOf(currentDate.toString("uuuu-MM-dd"))
    private val staticService: StaticService by retrofitService()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        dialogProvider.requestPIN("Enter agent PIN") {
            onSubmit { pin ->
                agentPIN = pin

                if (agentPIN.length != 4) {
                    return@onSubmit dialogProvider.showError("Agent PIN must be 4 digits") {
                        onClose {
                            finish()
                        }
                    }
                }

                supportActionBar?.setDisplayHomeAsUpEnabled(true)

                handleDateFilterButtonClick()

                binding.content.refreshButton.setOnClickListener {
                    mainScope.launch { fetchMiniStatement() }
                }

                binding.content.home.setOnClickListener {
                    onBackPressed()
                }

                binding.content.container.layoutManager = LinearLayoutManager(this@MiniStatementActivity)
                binding.content.container.adapter = adapter
                mainScope.launch { fetchMiniStatement(closeOnFail = true) }
            }

            onClose {
                finish()
            }
        }
    }

    private fun handleDateFilterButtonClick(){
        binding.content.fromDate.setText(composeStartDate.value)
        binding.content.toDate.setText(composeCurrentDate.value)
        binding.content.fromDate.setOnClickListener{
            val params = DateInputParams(
                "Select start date",
                maxDate = currentDate,
                minDate = currentDate.minusMonths(2)
            )
            dialogProvider.showDateInput(params) {
                onSubmit { date ->
                    startDate = date
                    binding.content.fromDate.setText(date.toString("uuuu-MM-dd"))
                    composeStartDate.value = (binding.content.fromDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: startDate).toString()

                    mainScope.launch { fetchMiniStatement() }
                }
            }
        }

        binding.content.toDate.setOnClickListener {
            val params = DateInputParams(
                "Select end date",
                maxDate = currentDate,
                minDate = currentDate.minusMonths(2)
            )
            dialogProvider.showDateInput(params) {
                onSubmit { date ->
                    currentDate = date
                    binding.content.toDate.setText(date.toString("uuuu-MM-dd"))
                    composeCurrentDate.value = (binding.content.toDate.text.takeIf { it!!.isNotEmpty() }?.toString() ?: currentDate).toString()

                    mainScope.launch{ fetchMiniStatement()}
                }
            }
        }
    }

    private suspend fun fetchMiniStatement(closeOnFail: Boolean = false) {
        val period = Period.between(startDate, currentDate)
        if (period.days < 0) {
            return dialogProvider.showError("Start date must not be greater than end date")
        }

        if (period.days > 6) {
            return dialogProvider.showError("Date range must not be more than seven (7) days")
        }

        val request = MiniStatementRequest(
            agentPhoneNumber = localStorage.agentPhone,
            startDate = composeStartDate.value,
            endDate = composeCurrentDate.value,
            geoLocation = localStorage.lastKnownLocation,
            transactionCount = 20,
            institutionCode = localStorage.institutionCode,
            agentPin = agentPIN,
        )

        dialogProvider.showProgressBar("Getting transactions...")
        val (response, error) = safeRunIO {
            staticService.miniStatement(request)
        }
        dialogProvider.hideProgressBar()

        if (error != null) return dialogProvider.showError(error)
        if (response == null) return showInternalError()

        if (!response.isSuccessful) {
            dialogProvider.showErrorAndWait(
                response.responseMessage ?: getString(R.string.an_error_occurred)
            )
            if (closeOnFail) finish()
            return
        }

        if (response.data?.isNullOrEmpty() == true) {
            dialogProvider.showError("You don't have any transaction for this period")
            return
        }

        adapter.setData(response.data)
        adapter.notifyDataSetChanged()
    }
}
