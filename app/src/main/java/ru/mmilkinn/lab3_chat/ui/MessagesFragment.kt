package ru.mmilkinn.lab3_chat.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ru.mmilkinn.lab3_chat.ChatViewModel
import ru.mmilkinn.lab3_chat.R
import ru.mmilkinn.lab3_chat.ui.adapter.MessagesAdapter

class MessagesFragment : Fragment() {
    private val viewModel: ChatViewModel by activityViewModels()
    private lateinit var adapter: MessagesAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_messages, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val backButton = view.findViewById<Button>(R.id.backButton)
        val loadMoreButton = view.findViewById<Button>(R.id.loadMoreButton)
        val sendButton = view.findViewById<Button>(R.id.sendButton)
        val messageEditText = view.findViewById<EditText>(R.id.messageEditText)
        val chatTitleTextView = view.findViewById<TextView>(R.id.chatTitleTextView)
        val emptyTextView = view.findViewById<TextView>(R.id.emptyMessagesTextView)
        val progressBar = view.findViewById<ProgressBar>(R.id.messagesProgress)
        val recyclerView = view.findViewById<RecyclerView>(R.id.messagesRecyclerView)

        adapter = MessagesAdapter { link ->
            viewModel.openImage(link)
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        backButton.setOnClickListener {
            viewModel.closeChat()
        }

        loadMoreButton.setOnClickListener {
            viewModel.loadMoreMessages()
        }

        sendButton.setOnClickListener {
            val text = messageEditText.text.toString()
            viewModel.sendMessage(text)
            if (text.isNotBlank()) {
                messageEditText.text.clear()
            }
        }

        viewModel.messagesState.observe(viewLifecycleOwner) { state ->
            chatTitleTextView.text = state.chatName.orEmpty()
            progressBar.isVisible = state.loading
            emptyTextView.isVisible = !state.loading && state.items.isEmpty()
            loadMoreButton.isVisible = !state.loading && !state.endReached
            loadMoreButton.isEnabled = !state.loadingMore
            loadMoreButton.setText(if (state.loadingMore) R.string.loading else R.string.load_more)

            val oldSize = adapter.itemCount
            val oldLastId = adapter.currentList.lastOrNull()?.id
            val newLastId = state.items.lastOrNull()?.id
            adapter.submitList(state.items) {
                if (state.items.isNotEmpty() && (oldSize == 0 || oldLastId != newLastId)) {
                    recyclerView.scrollToPosition(state.items.lastIndex)
                }
            }
        }
    }
}
