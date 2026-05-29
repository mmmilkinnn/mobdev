package ru.mmilkinn.lab3_chat.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import ru.mmilkinn.lab3_chat.R

class ChatsAdapter(
    private val onClick: (String) -> Unit
) : ListAdapter<String, ChatsAdapter.ChatViewHolder>(DiffCallback) {

    var selectedChat: String? = null
        set(value) {
            val oldValue = field
            field = value
            val oldIndex = currentList.indexOf(oldValue)
            val newIndex = currentList.indexOf(value)
            if (oldIndex >= 0) {
                notifyItemChanged(oldIndex)
            }
            if (newIndex >= 0) {
                notifyItemChanged(newIndex)
            }
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_chat, parent, false) as TextView
        return ChatViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        val chat = getItem(position)
        holder.bind(chat, chat == selectedChat, onClick)
    }

    class ChatViewHolder(
        private val textView: TextView
    ) : RecyclerView.ViewHolder(textView) {
        fun bind(chat: String, selected: Boolean, onClick: (String) -> Unit) {
            textView.text = chat
            val colorId = if (selected) R.color.chat_selected else R.color.panel_background
            textView.setBackgroundColor(ContextCompat.getColor(textView.context, colorId))
            textView.setOnClickListener {
                onClick(chat)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }

        override fun areContentsTheSame(oldItem: String, newItem: String): Boolean {
            return oldItem == newItem
        }
    }
}
