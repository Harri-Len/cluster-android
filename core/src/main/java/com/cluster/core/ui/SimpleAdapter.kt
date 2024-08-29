package com.cluster.core.ui

import android.view.View
import androidx.recyclerview.widget.RecyclerView

abstract class SimpleAdapter<A : RecyclerView.ViewHolder, T> : RecyclerView.Adapter<A>() {

    protected abstract var values: MutableList<T>

    fun setData(newData: List<T>?) {
        this.values = newData?.toMutableList() ?: mutableListOf()
        notifyDataSetChanged()
    }

    fun addData(newData: List<T>?){
        val currentSize = values.size
        newData?.let {
            values.addAll(it)
            notifyItemRangeInserted(currentSize, it.size)
        }
    }

    override fun getItemCount(): Int = values.size

    abstract class ViewHolder(val rootView: View) : RecyclerView.ViewHolder(rootView)
}
