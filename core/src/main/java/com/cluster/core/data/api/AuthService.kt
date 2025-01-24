package com.cluster.core.data.api

import com.cluster.core.data.model.*
import com.cluster.core.data.response.AgentActivationResponse
import com.cluster.core.data.response.BackendResponse
import com.cluster.core.data.response.BackendResponseWithPayload
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.Query

interface AuthService {
    @POST("Auth/Login")
    suspend fun login(
        @Header("DeviceReference") deviceReference: String,
        @Header("FlowReference") flowReference: String,
        @Header("OperationReference") operationReference: String,
        @Header("UserReference") userReference: String,
        @Header("oSVersion") oSVersion : Int,
        @Body loginRequest: LoginRequest
    ): BackendResponseWithPayload<AuthResponsePayload>?

    @POST("Auth/Activate")
    suspend fun activate(@Body request: ActivationRequest): AgentActivationResponse?

    @POST("Auth/Verify")
    suspend fun verify(@Body verificationRequest: VerificationRequest): BackendResponse?

    @POST("Auth/RefreshToken")
    suspend fun refreshToken(
        @Query("phoneNumber") phoneNumber: String,
        @Query("institutionCode") institutionCode: String
    ) : BackendResponseWithPayload<String>?

    @POST("Auth/SendLoginPinResetOTP")
    suspend fun sendLoginPinResetOTP(@Body sendLoginPinRequestOTP: SendLoginPinRequestOTP): BackendResponse?

    @POST("Auth/ConfirmLoginPinOTP")
    suspend fun confirmLoginPinOTP(@Body confirmLoginPinOTP: ConfirmLoginPinOTP) : BackendResponse?

    @POST("Auth/ResetLoginPin")
    suspend fun resetLoginPinOTP(@Body resetLoginPin: ResetLoginPin) : BackendResponse?

    @POST("Auth/ChangePassword")
    suspend fun changePassword(@Body request: PasswordChangeRequest): BackendResponse?

    @POST("Auth/ChangeTransactionPin")
    suspend fun changeTransactionPin(@Body request: TransactionPinChangeRequest): BackendResponse?
}