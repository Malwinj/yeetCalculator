package com.malwinj.yeetcalculator.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.malwinj.yeetcalculator.R
import com.malwinj.yeetcalculator.component.displayNumber
import com.malwinj.yeetcalculator.component.SharedPrefs
import com.malwinj.yeetcalculator.component.getDefSharedPrefs
import com.malwinj.yeetcalculator.models.HistoryItem

class InlineHistoryAdapter(private val onUseExpression: (String) -> Unit) :
    RecyclerView.Adapter<InlineHistoryAdapter.HistoryViewHolder>() {

    private val differ = AsyncListDiffer(this, HISTORY_DIFF)

    fun show(newItems: List<HistoryItem>, onCommitted: (() -> Unit)? = null) {
        differ.submitList(newItems.toList(), onCommitted?.let { callback -> Runnable { callback() } })
    }

    fun refreshDisplay() {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount)
    }

    override fun getItemCount() = differ.currentList.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        HistoryViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.inline_history_item, parent, false))

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(differ.currentList[position])
    }

    inner class HistoryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val expression: TextView = view.findViewById(R.id.inlineHistoryExpression)
        val result: TextView = view.findViewById(R.id.inlineHistoryResult)

        fun bind(item: HistoryItem) {
            expression.text = item.expression
            val places = itemView.context.getDefSharedPrefs()
                .getInt(SharedPrefs.DISPLAY_PRECISION_KEY, 6).coerceIn(3, 15)
            result.text = displayNumber(item.result, places)

            itemView.setOnClickListener { onUseExpression(item.expression) }
            expression.setOnClickListener { onUseExpression(item.expression) }
            result.setOnClickListener { onUseExpression(item.result) }
        }
    }

    private companion object {
        val HISTORY_DIFF = object : DiffUtil.ItemCallback<HistoryItem>() {
            override fun areItemsTheSame(oldItem: HistoryItem, newItem: HistoryItem) =
                oldItem.timestamp == newItem.timestamp

            override fun areContentsTheSame(oldItem: HistoryItem, newItem: HistoryItem) =
                oldItem == newItem
        }
    }
}
