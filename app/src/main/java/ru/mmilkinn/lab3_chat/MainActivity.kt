package ru.mmilkinn.lab3_chat

import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import ru.mmilkinn.lab3_chat.model.AppError
import ru.mmilkinn.lab3_chat.model.NavigationState
import ru.mmilkinn.lab3_chat.ui.ChatsFragment
import ru.mmilkinn.lab3_chat.ui.EmptyChatFragment
import ru.mmilkinn.lab3_chat.ui.ImageFragment
import ru.mmilkinn.lab3_chat.ui.LoadingFragment
import ru.mmilkinn.lab3_chat.ui.LoginFragment
import ru.mmilkinn.lab3_chat.ui.MessagesFragment

class MainActivity : AppCompatActivity() {
    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        viewModel.navigation.observe(this) { state ->
            render(state)
        }

        viewModel.errorEvent.observe(this) { event ->
            if (event != null) {
                showError(event.error)
                viewModel.clearError(event.id)
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val state = viewModel.navigation.value ?: NavigationState()
                when {
                    state.imageLink != null -> viewModel.closeImage()
                    state.isLoggedIn && state.selectedChat != null -> viewModel.closeChat()
                    else -> finish()
                }
            }
        })

        viewModel.start()
    }

    private fun render(state: NavigationState) {
        if (state.autoLoginLoading) {
            showOnlyContent(LoadingFragment(), TAG_LOADING)
            return
        }

        if (!state.isLoggedIn) {
            showOnlyContent(LoginFragment(), TAG_LOGIN)
            return
        }

        if (state.imageLink != null) {
            showOnlyContent(ImageFragment(), TAG_IMAGE)
            return
        }

        val chatsContainer = findViewById<View?>(R.id.chats_container)
        val divider = findViewById<View?>(R.id.land_divider)

        if (chatsContainer == null) {
            if (state.selectedChat == null) {
                showFragment(R.id.content_container, ChatsFragment(), TAG_CHATS)
            } else {
                showFragment(R.id.content_container, MessagesFragment(), TAG_MESSAGES)
            }
        } else {
            chatsContainer.visibility = View.VISIBLE
            divider?.visibility = View.VISIBLE
            showFragment(R.id.chats_container, ChatsFragment(), TAG_CHATS)
            if (state.selectedChat == null) {
                showFragment(R.id.content_container, EmptyChatFragment(), TAG_EMPTY)
            } else {
                showFragment(R.id.content_container, MessagesFragment(), TAG_MESSAGES)
            }
        }
    }

    private fun showOnlyContent(fragment: Fragment, tag: String) {
        findViewById<View?>(R.id.chats_container)?.visibility = View.GONE
        findViewById<View?>(R.id.land_divider)?.visibility = View.GONE
        showFragment(R.id.content_container, fragment, tag)
    }

    private fun showFragment(containerId: Int, fragment: Fragment, tag: String) {
        val current = supportFragmentManager.findFragmentById(containerId)
        if (current?.tag == tag) {
            return
        }
        supportFragmentManager.commit {
            replace(containerId, fragment, tag)
        }
    }

    private fun showError(error: AppError) {
        val messageId = when (error) {
            AppError.BAD_LOGIN -> R.string.error_bad_login
            AppError.EMPTY_MESSAGE -> R.string.error_empty_message
            AppError.NETWORK -> R.string.error_network
            AppError.NEED_LOGIN -> R.string.error_need_login
            AppError.SERVER -> R.string.error_server
            AppError.UNKNOWN -> R.string.error_unknown
        }

        AlertDialog.Builder(this)
            .setTitle(R.string.error_title)
            .setMessage(messageId)
            .setPositiveButton(R.string.ok, null)
            .show()
    }

    private companion object {
        const val TAG_CHATS = "chats"
        const val TAG_EMPTY = "empty"
        const val TAG_IMAGE = "image"
        const val TAG_LOADING = "loading"
        const val TAG_LOGIN = "login"
        const val TAG_MESSAGES = "messages"
    }
}
