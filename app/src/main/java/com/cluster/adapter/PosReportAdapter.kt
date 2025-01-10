package com.cluster.adapter

import android.view.View
import com.cluster.core.data.model.PosTransactionReport
import com.cluster.core.type.TransactionType
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.util.*
import com.cluster.pos.Platform
import com.cluster.ui.R
import com.cluster.ui.databinding.ItemPosCashoutBinding


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 25/09/2019.
 * Appzone Ltd
 */
class PosReportAdapter(override var values: MutableList<PosTransactionReport.Report>, private val onItemClicked: (PosTransactionReport.Report) -> Unit) :
    SimpleBindingAdapter<PosTransactionReport.Report, ItemPosCashoutBinding>(R.layout.item_pos_cashout) {

    private var listener: OnPrintClickListener? = null

    fun setOnPrintClickListener(listener: OnPrintClickListener) {
        this.listener = listener
    }

    fun interface OnPrintClickListener {
        fun onClick(item: PosTransactionReport.Report, type: TransactionType)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val transaction = values[position]

        with(holder.binding) {
            amountTv.text = transaction.transactionAmount.toCurrencyFormat()
            customerNameTv.text = transaction.cardHolderName
            dateTransactionTv.text = transaction.transactionDateTime?.replace("T", " ")
            amountTv2.text = transaction.amountCreditedToAgent.toCurrencyFormat()

            if (transaction.settlementDate == null) {
                dateSettledTv.text = "Unsettled"
            } else {
                dateSettledTv.text = transaction.settlementDate?.replace("T", " ")
            }
            holder.itemView.setOnClickListener{
                onItemClicked(transaction)
            }
        }
    }
}