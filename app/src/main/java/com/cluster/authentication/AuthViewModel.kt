package com.cluster.authentication

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import com.cluster.core.data.model.AdditionalInformation
import com.cluster.core.data.model.AgentSettingsRequests
import com.cluster.core.data.model.Notification
import com.cluster.core.data.model.ResetTransactionPin
import com.cluster.core.data.model.ValidateAgentPin
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.isInternalServerError
import com.cluster.core.util.safeRunIO
import kotlinx.coroutines.flow.MutableStateFlow


class AuthViewModel() : ViewModel() {
    val isOtpDialogOpen = mutableStateOf(false)
    val isOtpDialogOpenRtp = MutableStateFlow(false)
    val  isTransactionPinDialogOpen = MutableStateFlow(false)
    private val otpToken = mutableStateOf("")
    private val secondOtpToken = mutableStateOf("")
    private val finalCallToken = mutableStateOf("")


    suspend fun getFTTwoFAStatus(
        localStorage: LocalStorage,
        authRepo: AuthenticationServiceRepository,
        dialogProvider: DialogProvider,
    ) : Boolean {
        val (response, error) =  authRepo.getAgentSettings(
            agentCode = localStorage.agent?.agentCode!!,
            authorization =  "Bearer ${localStorage.authorizationToken}",
        )

        if (error != null || response == null){
            dialogProvider.showError("Could not retrieve agent settings")
        }
        if (response?.isUssdSuccess() == true){
            val value = response.data?.find { it["Code"] == "LFT"}?.value.toString().split(",")
            if (value.isNotEmpty() && value.size == 2){
                localStorage.fTTransactionSettings =  "true"
            }
            if (value.isNotEmpty() && value.size == 1){
                localStorage.fTTransactionSettings =  "false"
            }

        }
        else {
            dialogProvider.showErrorAndWait(response?.message ?: "No 2FA Settings for this agent")
        }
        return localStorage.fTTransactionSettings.toBoolean()
    }

    suspend fun performValidateOTP(
        dialogProvider: DialogProvider,
        operationCode: String,
        correlationId: String,
        otpToken : String,
        otpString: String,
        authRepo: AuthenticationServiceRepository,
        onSuccess: () -> Unit
    ) : String {
        isOtpDialogOpen.value = false
        dialogProvider.showProgressBar("Validating OTP")
        val (response, error) = authRepo.authenticate(
            authorization = "Bearer $otpToken",
            operationCode = operationCode,
            correlationId = correlationId,
            agentSettings = AgentSettingsRequests(type = "OTP", value = otpString)
        )
        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message!!)
            return ""
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Could not send request")
            return ""
        }

        if (response.isUssdSuccess()) {
            finalCallToken.value  = response.data?.token.toString()
            onSuccess()
        } else {
            dialogProvider.showErrorAndWait(response.message ?: "OTP incorrect, please wait for 30secs and retry")
        }
        return finalCallToken.value
    }

    suspend fun performResendOTP(
        localStorage: LocalStorage,
        dialogProvider: DialogProvider,
        operationCode: String,
        pin: String,
        authRepo: AuthenticationServiceRepository,
        payload : String,
        correlationId: String
    ) : String {
        isOtpDialogOpen.value = false

        dialogProvider.showProgressBar("Resending..")
        val (response, error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = operationCode,
            agentSettings = AgentSettingsRequests(
                type = "TransactionPin",
                value = pin,
                AdditionalInformation(
                    payload = payload
                )
            ),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message!!)
            return ""
        }
        if (response == null) {
            dialogProvider.showErrorAndWait("Could not send request")
            return ""
        }
        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken.value = response.data?.token.toString()
                isOtpDialogOpen.value = true
            }
            return otpToken.value
        }
        if (!response.isUssdSuccess()) {
            dialogProvider.showErrorAndWait(
                response.message ?: "Unable to Send request"
            )
        }
        return otpToken.value
    }


    suspend fun validateAgentPin(
        localStorage: LocalStorage,
        dialogProvider: DialogProvider,
        payload : String,
        operationCode : String,
        onSuccess: () -> Unit,
        pin : String,
        authRepo: AuthenticationServiceRepository,
        correlationId: String
    ) : Pair<String, String> {

        dialogProvider.showProgressBar("Validating Agent Pin")
        val (response, error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = operationCode,
            agentSettings = AgentSettingsRequests(
                type = "TransactionPin",
                value = pin,
                AdditionalInformation(
                    payload = payload
                )
            ),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message!!)
            return Pair("", "")
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Could not send request")
            return Pair("", "")
        }

        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken.value = response.data?.token.toString()
                isOtpDialogOpen.value = true
            }
            if (response.data?.next == null){
                finalCallToken.value = response.data?.token.toString()
                onSuccess()
            }
        } else {
            dialogProvider.showErrorAndWait(response.message ?: "Agent transaction pin incorrect")
        }
        return Pair(otpToken.value, finalCallToken.value)
    }

    suspend fun validateLoginPin(
        loginPin: String,
        dialogProvider: DialogProvider,
        authRepo: AuthenticationServiceRepository,
        onSuccess: () -> Unit
    ) {
        dialogProvider.showProgressBar("Validating login pin...")
        val (response, error) = authRepo.validateLoginPin(loginPin = ValidateAgentPin(pin = loginPin))
        dialogProvider.hideProgressBar()
        if (error != null) {
            dialogProvider.showError(error.message.toString())
            return
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Internal server error, please try again")
            return
        }

        if(!response.isUssdSuccess()) {
            dialogProvider.showErrorAndWait(response.message.toString())
            return
        }

        if (response.isUssdSuccess()) {
            onSuccess()
        }
    }

    suspend fun validateAgentPinWithNextAuthToken(
        dialogProvider: DialogProvider,
        authorizationToken: String,
        payload : String,
        operationCode : String,
        onSuccess: () -> Unit,
        pin : String,
        authRepo: AuthenticationServiceRepository,
        correlationId: String
    ) : Pair<String, String> {

        isOtpDialogOpen.value = false
        dialogProvider.showProgressBar("Validating Agent Pin")
        val (response, error) = authRepo.authenticate(
            authorization = "Bearer $authorizationToken",
            operationCode = operationCode,
            agentSettings = AgentSettingsRequests(
                type = "TransactionPin",
                value = pin,
                AdditionalInformation(
                    payload = payload
                )
            ),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message!!)
            return Pair("", "")
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Could not send request")
            return Pair("", "")
        }

        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                secondOtpToken.value = response.data?.token.toString()
                isOtpDialogOpen.value = true
            } else if (response.data?.next == null){
                finalCallToken.value = response.data?.token.toString()
                onSuccess()
            }
        } else {
            close()
            dialogProvider.showErrorAndWait(response.message ?: "Agent transaction pin incorrect")
        }
        return Pair(secondOtpToken.value, finalCallToken.value)
    }

    suspend fun validateAgentAuthRequest(
        localStorage: LocalStorage,
        dialogProvider: DialogProvider,
        payload : String,
        operationCode : String,
        onSuccess: () -> Unit,
        authRepo: AuthenticationServiceRepository,
        correlationId: String
    ) : Pair<String, String> {

        dialogProvider.showProgressBar("Validating Agent Authentication..")
        val (response, error) = authRepo.authenticate(
            authorization = "Bearer ${localStorage.authorizationToken}",
            operationCode = operationCode,
            agentSettings = AgentSettingsRequests(
                type = null,
                value = null,
                AdditionalInformation(
                    payload = payload
                )
            ),
            correlationId = correlationId
        )

        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message!!)
            return Pair("", "")
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Could not send request")
            return Pair("", "")
        }

        if (response.isUssdSuccess()) {
            if (response.data?.next == "OTP") {
                otpToken.value = response.data?.token.toString()
                isOtpDialogOpenRtp.value = true
            }
            if(response.data?.next == "TransactionPin"){
                otpToken.value = response.data?.token.toString()
                isTransactionPinDialogOpen.value = true
            }
            if (response.data?.next == null){
                finalCallToken.value = response.data?.token.toString()
                onSuccess()
            }
        } else {
            dialogProvider.showErrorAndWait(response.message ?: "Agent transaction pin incorrect")
        }
        return Pair(otpToken.value, finalCallToken.value)
    }

    suspend fun resetTransactionPin(
        resetTransactionPin: ResetTransactionPin,
        authorizationToken : String,
        dialogProvider: DialogProvider,
        authRepo: AuthenticationServiceRepository,
        onSuccess: () -> Unit
    ){
        dialogProvider.showProgressBar("Resetting transaction pin..")
        val (response, error) = authRepo.resetAgentTransactionPin(
            resetTransactionPinRequest = resetTransactionPin,
            authorization = "Bearer $authorizationToken"
        )
        dialogProvider.hideProgressBar()

        if (error != null) {
            dialogProvider.showError(error.message.toString())
            return
        }

        if (response == null) {
            dialogProvider.showErrorAndWait("Internal server error, please try again")
            return
        }

        if (response.isUssdSuccess()) {
            dialogProvider.showInfo(response.message){
                onSuccess()
            }
        }
    }

    fun close(){
        isTransactionPinDialogOpen.value = false
    }

}

