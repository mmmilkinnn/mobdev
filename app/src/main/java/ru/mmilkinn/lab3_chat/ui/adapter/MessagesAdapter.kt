package ru.mmilkinn.lab3_chat.ui.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import ru.mmilkinn.lab3_chat.R
import ru.mmilkinn.lab3_chat.model.ChatMessage
import ru.mmilkinn.lab3_chat.network.NetworkClient

class MessagesAdapter(
    private val onImageClick: (String) -> Unit
) : ListAdapter<ChatMessage, MessagesAdapter.MessageViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return MessageViewHolder(view)
    }

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(getItem(position), onImageClick)
    }

    class MessageViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val authorTextView = view.findViewById<TextView>(R.id.authorTextView)
        private val messageTextView = view.findViewById<TextView>(R.id.messageTextView)
        private val imageView = view.findViewById<ImageView>(R.id.messageImageView)

        fun bind(message: ChatMessage, onImageClick: (String) -> Unit) {
            authorTextView.text = itemView.context.getString(
                R.string.message_author_format,
                message.from.orEmpty()
            )

            val text = message.data?.text?.text
            val imageLink = message.data?.image?.link

            messageTextView.isVisible = !text.isNullOrBlank()
            messageTextView.text = text.orEmpty()

            imageView.isVisible = !imageLink.isNullOrBlank()
            if (imageLink.isNullOrBlank()) {
                imageView.setImageDrawable(null)
                imageView.setOnClickListener(null)
            } else {
                imageView.load(NetworkClient.thumbUrl(imageLink))
                imageView.setOnClickListener {
                    onImageClick(imageLink)
                }
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
        override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem.id != null && oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem == newItem
        }
    }
}
