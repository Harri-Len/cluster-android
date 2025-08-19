package com.cluster.adapter

import android.annotation.SuppressLint
import android.content.Context
import androidx.core.content.ContextCompat
import com.cluster.R
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.GoKollectReportResponse
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.util.toCurrencyFormat
import com.cluster.ui.databinding.ItemGokollectPaymentBinding

class GoKollectPaymentAdapter(
    val context: Context,
    override var values : MutableList<GoKollectReportResponse.Result>,
    private val onItemClicked: (GoKollectReportResponse.Result) -> Unit
): SimpleBindingAdapter<GoKollectReportResponse.Result, ItemGokollectPaymentBinding>(R.layout.item_gokollect_payment) {

    private var listener: OnPrintClickListener? = null

    fun setOnPrintClickListener(listener: OnPrintClickListener) {
        this.listener = listener
    }

    fun interface OnPrintClickListener {
        fun onClick(item: CardTransferReportResponse.CardTransferReport)
    }

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val transactions = values[position]

        with(holder.binding){
            beneficiaryNameTv.text = transactions.customerName
            paymentModeTv.text = transactions.paymentMode
            transferAmountTv.text= transactions.transferAmount.toCurrencyFormat()
            referenceTv.text = transactions.gokollectReference

            when(transactions.transferStatus){
                "Failed" -> {
                    statusCardView.setCardBackgroundColor(setBackgroundColor(R.color.statusFailed))
                    transferStatusTv.setTextColor(setBackgroundColor(R.color.red))
                }
                "Successful" -> {
                    statusCardView.setCardBackgroundColor(setBackgroundColor(R.color.statusApproved))
                    transferStatusTv.setTextColor(setBackgroundColor(R.color.green))
                }
                "Pending" -> {
                    statusCardView.setCardBackgroundColor(setBackgroundColor(R.color.statusPending))
                    transferStatusTv.setTextColor(setBackgroundColor(R.color.statusPendingText))
                }
            }
            transferStatusTv.text = "Transfer ${transactions.transferStatus.orEmpty()}"
        }
        holder.itemView.setOnClickListener{
            onItemClicked(transactions)
        }
    }

    private fun setBackgroundColor(colorInt : Int) : Int {
        return ContextCompat.getColor(context, colorInt)
    }

}