package com.cluster.core.ui.widget

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.widget.EditText
import androidx.annotation.StringRes
import androidx.compose.runtime.MutableState
import com.cluster.core.R
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

interface DialogProvider {
    val activity: Activity

    val context: Context get() = activity

    fun hideProgressBar()

    fun cancelDialogProvider()

    fun hideCountdownProgressBar()

    fun cancelCountdownDialogProvider()

    fun showError(message: CharSequence?) = showError(message, null)

    fun showError(message: CharSequence?, block: DialogListenerBlock<*>?)

    fun showError(error: Throwable) = showError(error, null)

    fun showError(error: Throwable, block: DialogListenerBlock<*>?)

    fun showInfo(message: CharSequence?, block: DialogListenerBlock<Unit>?)

    fun showInfo(message: CharSequence?) = showInfo(message, null)

    fun showSuccess(message: CharSequence?) = showSuccess(message, null)

    fun showSuccess(message: CharSequence?, block: DialogListenerBlock<*>?)

    fun indicateError(message: CharSequence?, view: EditText?)

    fun showProgressBar(
        title: CharSequence,
        message: CharSequence? = context.getString(R.string.please_wait),
        isCancellable: Boolean = false,
        block: DialogListenerBlock<*>? = null,
    ): Dialog

    fun showProgressBar(title: CharSequence): Dialog {
        return showProgressBar(title, context.getString(R.string.please_wait), false, null)
    }

    fun showProgressBar(@StringRes title: Int): Dialog {
        return showProgressBar(
            title = context.getString(title),
            message = context.getString(R.string.please_wait),
            isCancellable = false,
            block = null
        )
    }

    fun showProgressBar(title: CharSequence, message: CharSequence?): Dialog {
        return showProgressBar(title, message, false, null)
    }

    fun showProgressBar(
        title: CharSequence,
        message: CharSequence?,
        block: DialogListenerBlock<*>?,
    ): Dialog {
        return showProgressBar(title, message, true, block)
    }

    fun requestPIN(title: CharSequence, subtitle: CharSequence = "", block: DialogListenerBlock<String>)

    fun requestLoginPin(title: CharSequence, subtitle: CharSequence = "", block: DialogListenerBlock<String>)

    fun showInput(params: TextFieldParams, block: DialogListenerBlock<String>)

    fun showDateInput(params: DateInputParams, block: DialogListenerBlock<LocalDate>)

    suspend fun getDate(params: DateInputParams): LocalDate?

    fun showOptions(
        title: CharSequence,
        options: List<DialogOptionItem>,
        block: DialogListenerBlock<Int>,
    )

    fun confirm(params: DialogConfirmParams, block: DialogListenerBlock<Boolean>?)
    fun confirmNfc(params: DialogConfirmParams, block: DialogListenerBlock<Boolean>?)
    fun confirmApkDownload(params: DialogConfirmParams, gracePeriod : Int = 0, block: DialogListenerBlock<Boolean>?)
    fun confirm(params: LoanDialogConfirmParams, block: DialogListenerBlock<Boolean>?)
    fun confirm(params: OverdraftDialogConfirmParams, block: DialogListenerBlock<Boolean>?)
    fun showDialogProgressBar(
      isCancellable: Boolean = false,
      message: CharSequence?,
      totalTimeInSeconds: Int,
      block: DialogListenerBlock<*>? = null
    ) : Dialog

    fun showDialogProgressBar(
        message: CharSequence?,
        totalTimeInSeconds: Int,
        block: DialogListenerBlock<*>?,
    ) : Dialog  = showDialogProgressBar(false,message,totalTimeInSeconds, null)


    fun confirmApkDownload(
        title: CharSequence,
        subtitle: CharSequence? = null,
        gracePeriod: Int = 0,
        block: DialogListenerBlock<Boolean>?,
    ) = confirmApkDownload(DialogConfirmParams(
            title = title,
            subtitle = subtitle,
            yesButtonTex = "Ok",
            noButtonTex = "Cancel"
        ), gracePeriod, block
    )

    fun confirm(
        title: CharSequence,
        subtitle: CharSequence? = null,
        block: DialogListenerBlock<Boolean>?,
    ) = confirm(DialogConfirmParams(
            title = title,
            subtitle = subtitle,
            yesButtonTex = "Ok",
            noButtonTex = "Cancel")
        , block)

    suspend fun getInput(params: TextFieldParams) =
        suspendCoroutine<String?> { continuation ->
            showInput(params) {
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(null) }
            }
        }

    suspend fun getSelection(title: CharSequence, options: List<DialogOptionItem>) =
        suspendCoroutine<Int?> { continuation ->
            showOptions(title, options) {
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(null) }
            }
        }

    suspend fun getPin(title: CharSequence, subtitle: CharSequence = "") =
        suspendCoroutine<String?> { continuation ->
            requestPIN(
                title = title,
                subtitle = subtitle
            ) {
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(null) }
            }
        }

    suspend fun getLoginPin(title: CharSequence, subtitle: CharSequence) =
        suspendCoroutine<String?> { continuation ->
            requestLoginPin(
                title = title,
                subtitle = subtitle
            ){
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(null) }
            }
        }

    suspend fun getPin(@StringRes title: Int) = getPin(context.getString(title))
    suspend fun getAgentPin(subtitle: CharSequence = "") = getPin(
        title = context.getString(R.string.agent_pin),
        subtitle = subtitle
    )

    suspend fun getAgentLoginPin(subtitle: CharSequence = "") = getLoginPin(
        title = context.getString(R.string.agent_login_pin),
        subtitle = subtitle
    )

    suspend fun getConfirmation(
        title: CharSequence,
        subtitle: CharSequence = ""
    ) =
        suspendCoroutine<Boolean> { continuation ->
            confirm(DialogConfirmParams(
                title = title,
                subtitle = subtitle
            )) {
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(false) }
            }
        }

    suspend fun getLoanConfirmation(
        title: CharSequence,
        subtitle: CharSequence = ""
    ) =
        suspendCoroutine<Boolean> { continuation ->
            confirm(LoanDialogConfirmParams(
                title = title,
                subtitle = subtitle
            )) {
                onSubmit {
                    dismiss()
                    continuation.resume(it)
                }
                onClose { continuation.resume(false) }
            }
        }

    suspend fun getOverdraftConfirmation(
        title: CharSequence,
        subtitle: CharSequence = ""
    ) = suspendCoroutine<Boolean> { continuation ->
        confirm(OverdraftDialogConfirmParams(
            title = title,
            subtitle = subtitle
        )) {
            onSubmit {
                dismiss()
                continuation.resume(it)
            }
            onClose { continuation.resume(false) }
        }
    }

    suspend fun showErrorAndWait(message: CharSequence)

    suspend fun showErrorAndWait(title: CharSequence, message: CharSequence)

    suspend fun showErrorAndWait(exception: Exception)

    suspend fun showSuccessAndWait(message: CharSequence) =
        suspendCoroutine<Unit> { continuation ->
            showSuccess(message) {
                onClose { continuation.resume(Unit) }
            }
        }
}