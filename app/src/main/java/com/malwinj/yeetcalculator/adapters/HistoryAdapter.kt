package com.malwinj.yeetcalculator.adapters

import android.app.Activity
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textview.MaterialTextView
import com.malwinj.yeetcalculator.R
import com.malwinj.yeetcalculator.models.HistoryItem
import com.malwinj.yeetcalculator.component.displayNumber
import com.malwinj.yeetcalculator.component.SharedPrefs
import com.malwinj.yeetcalculator.component.getDefSharedPrefs
import com.malwinj.yeetcalculator.utils.setVibOnClick

class HistoryAdapter(
    private val context: Activity,
    private val onSelectionChanged: (Int) -> Unit
) : RecyclerView.Adapter<HistoryAdapter.HistoryViewHolder>() {

    private var histList: List<HistoryItem> = emptyList()
    private val selected = sortedSetOf<Int>()

    val selectedPositions: Set<Int> get() = selected.toSet()

    fun setItems(items: List<HistoryItem>) {
        histList = items
        clearSelection()
    }

    fun clearSelection() {
        selected.clear()
        notifyDataSetChanged()
        onSelectionChanged(0)
    }

    private fun toggleSelection(position: Int) {
        if (position == RecyclerView.NO_POSITION) return
        if (!selected.remove(position)) selected.add(position)
        notifyItemChanged(position)
        onSelectionChanged(selected.size)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val inflater: LayoutInflater = LayoutInflater.from(context)
        val view: View = inflater.inflate(R.layout.history_list_item, parent, false)
        return HistoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(histList[position], position in selected)
    }

    override fun getItemCount(): Int = histList.size

    inner class HistoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val card: View = itemView.findViewById(R.id.histLayout)
        private val timestampView: MaterialTextView = itemView.findViewById(R.id.timestamptext)
        private val expView: MaterialTextView = itemView.findViewById(R.id.histexp)
        private val resView: MaterialTextView = itemView.findViewById(R.id.histres)

        init {
            itemView.setOnClickListener { if (selected.isNotEmpty()) select() }
            expView.setOnClickListener { selectOrUse("expression", expView) }
            resView.setOnClickListener {
                val item = histList.getOrNull(bindingAdapterPosition) ?: return@setOnClickListener
                selectOrUse("result", resView, item.result)
            }

            for (view in listOf(itemView, expView, resView)) {
                view.setOnLongClickListener {
                    select()
                    true
                }
            }
        }

        fun bind(historyItem: HistoryItem, isSelected: Boolean) {
            timestampView.text = historyItem.timestamp
            expView.text = historyItem.expression
            val places = context.getDefSharedPrefs().getInt(SharedPrefs.DISPLAY_PRECISION_KEY, 6).coerceIn(3, 15)
            resView.text = displayNumber(historyItem.result, places)
            itemView.isSelected = isSelected
            card.setBackgroundResource(if (isSelected) R.drawable.history_selected_bg else R.drawable.date_card_bg)
        }

        private fun select() {
            setVibOnClick(context.applicationContext)
            toggleSelection(bindingAdapterPosition)
        }

        private fun selectOrUse(key: String, view: MaterialTextView, rawValue: String = view.text.toString()) {
            if (selected.isNotEmpty()) {
                select()
                return
            }
            setVibOnClick(context.applicationContext)
            context.setResult(Activity.RESULT_OK, Intent().putExtra(key, rawValue))
            context.finish()
        }
    }
}
