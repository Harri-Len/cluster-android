package com.cluster.adapter

import com.cluster.R
import com.cluster.core.data.model.PWTTransactionReportResponse
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.util.toCurrencyFormat
import com.cluster.ui.databinding.ItemPayWithTransferBinding

class PWTReportAdapter(override var values: List<PWTTransactionReportResponse.PayWithTransferReport>,
                       private val onItemClicked: (PWTTransactionReportResponse.PayWithTransferReport) -> Unit) :
    SimpleBindingAdapter<PWTTransactionReportResponse.PayWithTransferReport, ItemPayWithTransferBinding>(R.layout.item_pay_with_transfer){

    private var listener: OnPrintClickListener? = null

    fun setOnPrintClickListener(listener: OnPrintClickListener) {
        this.listener = listener
    }

    fun interface OnPrintClickListener {
        fun onClick(item: PWTTransactionReportResponse.PayWithTransferReport)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val transaction = values[position]

        with(holder.binding){
            receivedAmountTv.text = transaction.amountReceived?.toCurrencyFormat()
            customerNameTv.text = transaction.customerName
            virtualAccountTv.text = transaction.virtualAccountNumber
            dateTv.text = transaction.date?.replace("T", " ")
//            printReceiptButton.setOnClickListener{
//                listener?.onClick(transaction)
//            }
            bankTv.text = transaction.customerBankName
        }
        holder.itemView.setOnClickListener{
            onItemClicked(transaction)
        }
    }
}