package com.cluster.adapter

import android.annotation.SuppressLint
import com.cluster.R
import com.cluster.core.data.model.CardTransferReportResponse
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.util.CREDIT_CLUB_DATE_PATTERN
import com.cluster.core.util.format
import com.cluster.core.util.toCurrencyFormat
import com.cluster.ui.databinding.ItemCardTransferBinding

class CardTransferAdapter(override var values : List<CardTransferReportResponse.CardTransferReport>, private val onItemClicked: (CardTransferReportResponse.CardTransferReport) -> Unit):
    SimpleBindingAdapter<CardTransferReportResponse.CardTransferReport, ItemCardTransferBinding>(R.layout.item_card_transfer) {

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
            accountNumberTv.text = transactions.beneficiaryAccount
            transferAmountTv.text = transactions.transferAmount.toCurrencyFormat()
            withdrawalAmountTv.text = transactions.withdrawalAmount.toCurrencyFormat()
            dateTv.text = transactions.date?.format("dd-MM-yyyy hh:mm:ss")
            bankTv.text = transactions.beneficiaryBank
            accountNum.text = "Acc. No."
//            printReceiptButton.setOnClickListener{
//                listener?.onClick(transactions)
//            }
        }
        holder.itemView.setOnClickListener{
            onItemClicked(transactions)
        }
    }
}