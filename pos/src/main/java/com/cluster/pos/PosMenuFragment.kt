package com.cluster.pos

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_BALANCE_INQUIRY
import com.cluster.core.data.prefs.LocalStorage.Companion.CARD_WITHDRAWAL
import com.cluster.core.data.prefs.LocalStorage.Companion.CHARGE_BACK
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.data.prefs.LocalStorage.Companion.JSON_STORAGE
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.TextFieldParams
import com.cluster.core.util.debug
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.format
import com.cluster.core.util.safeRunIO
import com.cluster.pos.api.PosApiService
import com.cluster.pos.data.PosPreferences
import com.cluster.pos.databinding.PosMenuFragmentBinding
import com.cluster.pos.extension.posParameter
import com.cluster.pos.util.MenuPage
import com.cluster.pos.util.MenuPages
import com.cluster.pos.util.isNfcEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import java.time.Instant

class PosMenuFragment : PosFragment(R.layout.pos_menu_fragment) {
    private var _binding : PosMenuFragmentBinding? = null
    private val binding get() = _binding!!
    private val posPreferences: PosPreferences by inject()
    private val defaultParameterStore: PosParameter by inject()
    private val posApiService: PosApiService by retrofitService()
    private var isNfcFeatureState = false

    companion object {
        const val IS_NFC_FEATURE_ENABLED_KEY = "IS_NFC_FEATURE_ENABLED_KEY"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        if(_binding == null){
            _binding = PosMenuFragmentBinding.inflate(inflater, container, false)
        }

        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if(savedInstanceState != null) {
            isNfcFeatureState = savedInstanceState.getBoolean(IS_NFC_FEATURE_ENABLED_KEY, false)
            enableOrDisableNfc()
        }

        val creditClubActivity = requireActivity() as CreditClubActivity
        creditClubActivity.setSupportActionBar(binding.toolbar)
        creditClubActivity.supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val preferences by lazy{ context!!.getSharedPreferences(JSON_STORAGE, 0) }
        val returnedList = getArrayList(INSTITUTION_FEATURES, preferences)

        binding.cont.visibility = View.INVISIBLE

        if (localStorage.agent == null) {
            findNavController().popBackStack()
        }
        checkRequirements()
        binding.run {
            if (returnedList != null) {
                if (returnedList.contains(CHARGE_BACK)) {
                    chargebackButton.cardMenu.visibility = View.VISIBLE
                }
                if (returnedList.contains(CARD_WITHDRAWAL)) {
                    purchaseButton.cardMenu.visibility = View.VISIBLE
                }
                if (returnedList.contains(CARD_BALANCE_INQUIRY)) {
                    balanceButton.cardMenu.visibility = View.VISIBLE
                }
                context?.isNfcEnabled()?.let {
                    if(it && Platform.deviceType == 7) {
                        enableTapToPay.cardMenu.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun checkRequirements() {
        if (config.terminalId.isEmpty()) {
            return dialogProvider.showError(getString(R.string.pos_terminal_id_required)) {
                onClose {
                    super.onBackPressed()
                }
            }
        }

        if (!posPreferences.hasCardRoutes) {
            return dialogProvider.confirm(
                "We couldn't download some settings",
                "Do you want to retry?"
            ) {
                onSubmit {
                    if (it) {
                        lifecycleScope.launch {
                            updateBinRoutes()
                            checkRequirements()
                        }
                    } else findNavController().popBackStack()
                }
            }
        }

        lifecycleScope.launch {
            binding.cont.visibility = View.VISIBLE
            checkKeysAndParameters()
            bindView()
            enableOrDisableNfc()
        }
    }

    private suspend fun updateBinRoutes() {
        dialogProvider.showProgressBar("Downloading pos settings")
        val (response, error) = safeRunIO {
            localStorage.authorizationToken?.let {
                posApiService.getCardRoutes(
                    authorization = "Bearer $it"
                )
            }
        }
        dialogProvider.hideProgressBar()
        if (response == null || error != null) {
            return
        }
        if (response.isSuccessful()) {
            posPreferences.binCardRoutes = response.data
        }

        firebaseAnalytics.logEvent("BinRouteDownload", Bundle().apply {
            putString("agent_code", localStorage.agent?.agentCode)
            putString("download_response", response.toString())
            putString("phone_number", localStorage.agentPhone)
        })
    }

    private fun enableOrDisableNfc() {
        binding.enableTapToPay.button.setOnClickListener {
            lifecycleScope.launch {
                isNfcFeatureState = !isNfcFeatureState
                println("OKHTTPCLIENT -> The value of the nfc state is -> $isNfcFeatureState")
                if(isNfcFeatureState) {
                    Toast.makeText(context, "NFC feature enabled", Toast.LENGTH_LONG).show()
                    localStorage.isNfcEnabledOrDisabled = true
                } else {
                    Toast.makeText(context, "NFC feature disabled", Toast.LENGTH_LONG).show()
                    localStorage.isNfcEnabledOrDisabled = false
                }
            }
        }
    }

    private fun bindView() {
        binding.purchaseButton.button.setOnClickListener {
            startActivity(CardWithdrawalActivity::class.java)
        }
        binding.adminButton.button.setOnClickListener {
            lifecycleScope.launch {
                val params = TextFieldParams(hint = "Administrator password", type = "textPassword")
                val password = dialogProvider.getInput(params) ?: return@launch
                val passed = password == config.adminPin
                if (passed) {
                    val intent = Intent(requireActivity(), MenuActivity::class.java)
                    intent.apply {
                        putExtra(MenuPage.TITLE, MenuPages[MenuPages.ADMIN]?.name)
                        putExtra(MenuPage.PAGE_NUMBER, MenuPages.ADMIN)
                    }
                    startActivity(intent)
                } else {
                    dialogProvider.showError("Incorrect Password")
                }
            }
        }
        binding.reprintButton.button.setOnClickListener {
            lifecycleScope.launch {
                supervisorAction {
                    startActivity(ReprintMenuActivity::class.java)
                }
            }
        }
        binding.authButton.button.setOnClickListener {
            startActivity(PreAuthActivity::class.java)
        }
        binding.cashAdvButton.button.setOnClickListener {
            startActivity(CashAdvanceActivity::class.java)
        }
        binding.reversalButton.button.setOnClickListener {
            supervisorAction {
                startActivity(ReversalActivity::class.java)
            }
        }
        binding.balanceButton.button.setOnClickListener {
            startActivity(BalanceInquiryActivity::class.java)
        }
        binding.cashBackButton.button.setOnClickListener {
            startActivity(CashBackActivity::class.java)
        }
        binding.refundButton.button.setOnClickListener {
            supervisorAction {
                startActivity(RefundActivity::class.java)
            }
        }
        binding.salesCompletionButton.button.setOnClickListener {
            startActivity(SalesCompleteActivity::class.java)
        }
        binding.eodButton.button.setOnClickListener {
            supervisorAction {
                startActivity(Intent(
                    requireContext(),
                    MenuActivity::class.java
                ).apply {
                    putExtra(MenuPage.TITLE, MenuPages[MenuPages.REPRINT_EODS]?.name)
                    putExtra(MenuPage.PAGE_NUMBER, MenuPages.REPRINT_EODS)
                })
            }
        }
        binding.unsettledButton.button.setOnClickListener {
            startActivity(UnsettledTransactionsActivity::class.java)
        }

        binding.chargebackButton.button.setOnClickListener {
            findNavController().navigate(R.id.action_to_chargeback)
        }
        binding.keyDownloadButton.button.setOnClickListener {
            lifecycleScope.launch { downloadKeys() }
        }
        binding.parameterDownloadButton.button.setOnClickListener {
            lifecycleScope.launch { downloadParameters() }
        }
    }

    private suspend fun checkKeysAndParameters() {
        if (posParameterList.isEmpty()) {
            dialogProvider.showError("No routes available")
            return
        }

        val localDate = Instant.now().format("MMdd")
        if (localDate == parameters.updatedAt) return

        dialogProvider.showProgressBar("Downloading Keys")
        for (parameterStore in posParameterList) {
            val (_, error) = safeRunIO {
                parameterStore.downloadKeys()
                parameterStore.downloadParameters()
            }
            if (error != null) {
                dialogProvider.hideProgressBar()
                error.message?.let {
                    val errorMessage = if (it.contains("failed to connect")){
                        "Download Failed. Failed to connect to server."
                    } else {
                        "Download Failed. $it"
                    }
                    dialogProvider.showError(errorMessage)
                }
                parameters.updatedAt = ""
                return
            }
        }
        dialogProvider.hideProgressBar()

        parameters.updatedAt = localDate
        dialogProvider.showSuccess("Download successful")
    }

    private suspend fun downloadKeys() {
        if (posParameterList.isEmpty()) {
            dialogProvider.showError("No routes available")
            return
        }

        dialogProvider.showProgressBar("Downloading Keys")
        for (parameterStore in posParameterList) {
            val (_, error) = safeRunIO {
                parameterStore.downloadKeys()
            }
            if (error != null) {
                dialogProvider.hideProgressBar()
                error.message?.let {
                    val errorMessage = if (it.contains("failed to connect")){
                        "Download Failed. Failed to connect to server."
                    } else {
                        "Download Failed. $it"
                    }
                    dialogProvider.showError(errorMessage)
                }
                parameters.updatedAt = ""
                return
            }
        }
        dialogProvider.hideProgressBar()

        parameters.updatedAt = Instant.now().format("MMdd")
        dialogProvider.showSuccess("Download successful")
    }

    private suspend fun downloadParameters() {
        if (posParameterList.isEmpty()) {
            dialogProvider.showError("No routes available")
            return
        }

        dialogProvider.showProgressBar("Downloading Parameters")
        for (parameterStore in posParameterList) {
            val (_, error) = safeRunIO {
                parameterStore.downloadParameters()
            }
            if (error != null) {
                dialogProvider.hideProgressBar()
                error.message?.let {
                    val errorMessage = if (it.contains("failed to connect")){
                        "Download Failed. Failed to connect to server."
                    } else {
                        "Download Failed. $it"
                    }
                    dialogProvider.showError(errorMessage)
                }
                return
            }
        }
        dialogProvider.hideProgressBar()

        parameters.updatedAt = Instant.now().format("MMdd")
        dialogProvider.showSuccess("Download successful")
    }

    private inline fun supervisorAction(crossinline next: () -> Unit) {
        dialogProvider.requestPIN(getString(R.string.pos_enter_supervisor_pin)) {
            onSubmit { pin ->
                confirmSupervisorPin(pin) { passed ->
                    if (passed) next()
                }
            }
        }
    }

    private inline fun confirmSupervisorPin(
        pin: String,
        closeOnFail: Boolean = false,
        crossinline next: (Boolean) -> Unit,
    ) {
        val status = pin == config.supervisorPin
        if (!status) {
            if (closeOnFail) return dialogProvider.showError("Authentication Failed") {
                onClose {
                    findNavController().popBackStack()
                }
            }

            dialogProvider.showError("Authentication Failed")
        }
        next(status)
    }

    private val posParameterList: List<PosParameter> by lazy {
        val context = requireContext()
        val connectionSequence = sequence {
            if (config.remoteConnectionInfo != InvalidRemoteConnectionInfos) {
                yield(config.remoteConnectionInfo)
            }
            posPreferences.binCardRoutes?.run {
                for (binRoutes in this) {
                    for (route in binRoutes.routes) {
                        yield(route)
                    }
                }
            }
        }

        return@lazy connectionSequence
            .distinctBy { "${it.host}:${it.port.toInt()}" }
            .map { it.getParameter(context) }
            .toList()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
        dialogProvider.cancelDialogProvider()
        mainScope.cancel()
    }
}
