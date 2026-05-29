package ru.mmilkinn.lab3_chat.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ProgressBar
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import ru.mmilkinn.lab3_chat.ChatViewModel
import ru.mmilkinn.lab3_chat.R
import ru.mmilkinn.lab3_chat.ui.adapter.ChatsAdapter

class ChatsFragment : Fragment() {
    private val viewModel: ChatViewModel by activityViewModels()
    private lateinit var adapter: ChatsAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return inflater.inflate(R.layout.fragment_chats, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val logoutButton = view.findViewById<Button>(R.id.logoutButton)
        val progressBar = view.findViewById<ProgressBar>(R.id.chatsProgress)
        val recyclerView = view.findViewById<RecyclerView>(R.id.chatsRecyclerView)

        adapter = ChatsAdapter { chat ->
            viewModel.selectChat(chat)
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        logoutButton.setOnClickListener {
            viewModel.logout()
        }

        viewModel.channelsState.observe(viewLifecycleOwner) { state ->
            progressBar.isVisible = state.loading
            adapter.submitList(state.items)
        }

        viewModel.navigation.observe(viewLifecycleOwner) { state ->
            adapter.selectedChat = state.selectedChat
        }

        viewModel.loadChannelsOnce()
    }
}
