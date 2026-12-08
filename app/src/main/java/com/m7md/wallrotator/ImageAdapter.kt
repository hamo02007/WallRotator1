package com.m7md.wallrotator

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Collections

class ImageAdapter(
    private val thumbs: ThumbLoader,
    private val onDelete: (id: String, position: Int) -> Unit
) : RecyclerView.Adapter<ImageAdapter.VH>() {

    val items = mutableListOf<String>()
    var set: String = ImageStore.SYNC
        private set

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val img: ImageView = v.findViewById(R.id.img)
        val num: TextView = v.findViewById(R.id.num)
        val del: ImageButton = v.findViewById(R.id.btnDelete)
    }

    init { setHasStableIds(true) }

    override fun getItemId(position: Int) = items[position].hashCode().toLong()

    fun submit(set: String, ids: List<String>) {
        this.set = set
        items.clear()
        items.addAll(ids)
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    fun move(from: Int, to: Int) {
        if (from < to) for (i in from until to) Collections.swap(items, i, i + 1)
        else for (i in from downTo to + 1) Collections.swap(items, i, i - 1)
        notifyItemMoved(from, to)
    }

    fun removeAt(pos: Int) {
        items.removeAt(pos)
        notifyItemRemoved(pos)
        notifyItemRangeChanged(pos, items.size - pos, "num")
    }

    fun renumber() = notifyItemRangeChanged(0, items.size, "num")

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_image, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty()) h.num.text = (position + 1).toString()
        else onBindViewHolder(h, position)
    }

    override fun onBindViewHolder(h: VH, position: Int) {
        val id = items[position]
        h.num.text = (position + 1).toString()
        thumbs.load(set, id, h.img)
        h.del.setOnClickListener {
            val p = h.bindingAdapterPosition
            if (p != RecyclerView.NO_POSITION) onDelete(items[p], p)
        }
    }
}
