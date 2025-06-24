package com.cluster.ui

import android.annotation.SuppressLint
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.cluster.R
import com.cluster.databinding.ItemSurveyChoiceBinding
import com.cluster.core.ui.SimpleBindingAdapter
import com.cluster.core.ui.widget.DialogOptionItem


/**
 * Created by Emmanuel Nosakhare <enosakhare@appzonegroup.com> on 18/11/2019.
 * Appzone Ltd
 */

class SurveyMultipleChoiceAdapter(
    override var values: MutableList<DialogOptionItem>,
    val onItemClick: (Int) -> Unit
) :
    SimpleBindingAdapter<DialogOptionItem, ItemSurveyChoiceBinding>(R.layout.item_survey_choice) {

    private var selectedPosition = RecyclerView.NO_POSITION
    override fun onBindViewHolder(holder: ViewHolder, @SuppressLint("RecyclerView") position: Int) {
        val item = values[position]

        with(holder.binding) {
            titleTv.text = item.title

            root.apply {
                setOnClickListener {
                    val oldPosition = selectedPosition
                    selectedPosition = position
                    notifyItemChanged(oldPosition)
                    notifyItemChanged(selectedPosition)
                    onItemClick(position)
                }
                if (position == selectedPosition){
                    setRoundedBackground(R.color.colorPrimary)
                }
                else{
                    setRoundedBackground(R.color.colorAccentTransparent)
                }
            }
        }
    }
}

fun View.setRoundedBackground(colorRes: Int, cornerRadiusDp: Float = 16f)  {
    val drawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = cornerRadiusDp * context.resources.displayMetrics.density
        setColor(ContextCompat.getColor(context, colorRes))
    }
    background = drawable
}