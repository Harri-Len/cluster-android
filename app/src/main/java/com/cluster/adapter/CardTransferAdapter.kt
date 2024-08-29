package com.cluster.adapter

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import com.cluster.R
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.util.CREDIT_CLUB_DATE_PATTERN
import com.cluster.core.util.format
import com.cluster.core.util.mask
import com.cluster.core.util.toCurrencyFormat
import com.cluster.ui.databinding.ItemCardTransferBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CardTransferAdapter(
    val context: Context,
    override var values : MutableList<CardTransferReportResponse.CardTransferReport>,
    private val onItemClicked: (CardTransferReportResponse.CardTransferReport) -> Unit
): SimpleBindingAdapter<CardTransferReportResponse.CardTransferReport, ItemCardTransferBinding>(R.layout.item_card_transfer) {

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
            beneficiaryNameTv.text = transactions.beneficiaryName
            accountNumberTv.text = transactions.beneficiaryAccount.mask(4, 2)
            transferAmountTv.text = transactions.transferAmount.toCurrencyFormat()
            //withdrawalAmountTv.text = transactions.withdrawalAmount.toCurrencyFormat()
            dateTv.text = transactions.date?.format("dd-MM-yyyy hh:mm:ss a")
            when(transactions.transferStatus.toString()){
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
            accountNum.text = "Acc. No."
        }
        holder.itemView.setOnClickListener{
            onItemClicked(transactions)
        }
    }

    private fun setBackgroundColor(colorInt : Int) : Int {
        return ContextCompat.getColor(context, colorInt)
    }
}