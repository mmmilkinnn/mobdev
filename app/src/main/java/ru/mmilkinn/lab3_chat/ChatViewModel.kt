package ru.mmilkinn.lab3_chat

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import ru.mmilkinn.lab3_chat.model.AppError
import ru.mmilkinn.lab3_chat.model.ChannelsState
import ru.mmilkinn.lab3_chat.model.ChatMessage
import ru.mmilkinn.lab3_chat.model.ErrorEvent
import ru.mmilkinn.lab3_chat.model.LoginRequest
import ru.mmilkinn.lab3_chat.model.MessageData
import ru.mmilkinn.lab3_chat.model.MessagesState
import ru.mmilkinn.lab3_chat.model.NavigationState
import ru.mmilkinn.lab3_chat.model.SendMessage
import ru.mmilkinn.lab3_chat.model.TextData
import ru.mmilkinn.lab3_chat.network.NetworkClient

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    val navigation = MutableLiveData<NavigationState>()
    val loginLoading = MutableLiveData(false)
    val channelsState = MutableLiveData(ChannelsState())
    val messagesState = MutableLiveData(MessagesState())
    val errorEvent = MutableLiveData<ErrorEvent?>()

    private val api = NetworkClient.api
    private val prefs = application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val messagesByChat = mutableMapOf<String, List<ChatMessage>>()
    private val endedChats = mutableSetOf<String>()

    private var started = false
    private var channelsLoaded = false
    private var channelsLoading = false
    private var messagesLoadingChat: String? = null
    private var moreLoadingChat: String? = null
    private var errorId = 0L

    private var username = prefs.getString(KEY_NAME, "").orEmpty()
    private var password = prefs.getString(KEY_PASSWORD, "").orEmpty()
    private var token = prefs.getString(KEY_TOKEN, "").orEmpty()

    fun start() {
        if (started) {
            return
        }
        started = true

        if (username.isNotBlank() && password.isNotBlank()) {
            navigation.value = NavigationState(autoLoginLoading = true)
            login(username, password, auto = true)
        } else {
            navigation.value = NavigationState()
        }
    }

    fun savedName(): String = username

    fun savedPassword(): String = password

    fun login(name: String, pwd: String, auto: Boolean = false) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || pwd.isEmpty()) {
            sendError(AppError.BAD_LOGIN)
            return
        }

        loginLoading.value = true
        api.login(LoginRequest(cleanName, pwd)).enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                loginLoading.value = false
                if (response.isSuccessful) {
                    val newToken = response.body()?.string().orEmpty().trim().trim('"')
                    if (newToken.isBlank()) {
                        navigation.value = NavigationState()
                        sendError(AppError.SERVER)
                        return
                    }

                    username = cleanName
                    password = pwd
                    token = newToken
                    prefs.edit()
                        .putString(KEY_NAME, username)
                        .putString(KEY_PASSWORD, password)
                        .putString(KEY_TOKEN, token)
                        .apply()

                    navigation.value = NavigationState(isLoggedIn = true)
                    loadChannelsOnce()
                    return
                }

                navigation.value = NavigationState()
                if (!auto || response.code() == HTTP_UNAUTHORIZED) {
                    sendError(AppError.BAD_LOGIN)
                } else {
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                loginLoading.value = false
                navigation.value = NavigationState()
                sendError(AppError.NETWORK)
            }
        })
    }

    fun loadChannelsOnce() {
        if (channelsLoaded || channelsLoading) {
            return
        }

        channelsLoading = true
        channelsState.value = channelsState.value.orEmpty().copy(loading = true)

        api.getChannels().enqueue(object : Callback<List<String>> {
            override fun onResponse(call: Call<List<String>>, response: Response<List<String>>) {
                channelsLoading = false
                if (response.code() == HTTP_UNAUTHORIZED) {
                    handleUnauthorized()
                    return
                }

                if (response.isSuccessful) {
                    channelsLoaded = true
                    val channels = response.body().orEmpty().sorted()
                    channelsState.value = ChannelsState(items = channels)
                } else {
                    channelsState.value = channelsState.value.orEmpty().copy(loading = false)
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<List<String>>, t: Throwable) {
                channelsLoading = false
                channelsState.value = channelsState.value.orEmpty().copy(loading = false)
                sendError(AppError.NETWORK)
            }
        })
    }

    fun selectChat(chat: String) {
        navigation.value = navigation.value.orEmpty().copy(
            isLoggedIn = true,
            autoLoginLoading = false,
            selectedChat = chat,
            imageLink = null
        )

        val cached = messagesByChat[chat]
        if (cached == null) {
            messagesState.value = MessagesState(chatName = chat, loading = true)
            loadFirstMessages(chat)
        } else {
            messagesState.value = MessagesState(
                chatName = chat,
                items = cached,
                endReached = endedChats.contains(chat)
            )
        }
    }

    fun closeChat() {
        navigation.value = navigation.value.orEmpty().copy(
            selectedChat = null,
            imageLink = null
        )
        messagesState.value = MessagesState()
    }

    fun openImage(link: String) {
        if (link.isBlank()) {
            return
        }
        navigation.value = navigation.value.orEmpty().copy(imageLink = link)
    }

    fun closeImage() {
        navigation.value = navigation.value.orEmpty().copy(imageLink = null)
    }

    fun loadMoreMessages() {
        val chat = navigation.value?.selectedChat ?: return
        if (moreLoadingChat == chat || messagesLoadingChat == chat || endedChats.contains(chat)) {
            return
        }

        val oldMessages = messagesByChat[chat].orEmpty()
        val lastId = oldMessages.firstOrNull()?.id ?: MAX_ID
        moreLoadingChat = chat
        messagesState.value = messagesState.value.orEmpty().copy(loadingMore = true)

        api.getMessages(chat, MESSAGE_LIMIT, lastId, true).enqueue(object : Callback<List<ChatMessage>> {
            override fun onResponse(call: Call<List<ChatMessage>>, response: Response<List<ChatMessage>>) {
                moreLoadingChat = null
                if (response.code() == HTTP_UNAUTHORIZED) {
                    handleUnauthorized()
                    return
                }

                if (response.isSuccessful) {
                    val newMessages = response.body().orEmpty()
                    if (newMessages.size < MESSAGE_LIMIT) {
                        endedChats.add(chat)
                    }

                    val merged = normalizeMessages(oldMessages + newMessages)
                    messagesByChat[chat] = merged
                    if (navigation.value?.selectedChat == chat) {
                        messagesState.value = MessagesState(
                            chatName = chat,
                            items = merged,
                            endReached = endedChats.contains(chat)
                        )
                    }
                } else {
                    messagesState.value = messagesState.value.orEmpty().copy(loadingMore = false)
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<List<ChatMessage>>, t: Throwable) {
                moreLoadingChat = null
                messagesState.value = messagesState.value.orEmpty().copy(loadingMore = false)
                sendError(AppError.NETWORK)
            }
        })
    }

    fun sendMessage(text: String) {
        val chat = navigation.value?.selectedChat ?: return
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            sendError(AppError.EMPTY_MESSAGE)
            return
        }

        if (token.isBlank()) {
            handleUnauthorized()
            return
        }

        val message = SendMessage(
            from = username,
            to = chat,
            data = MessageData(text = TextData(cleanText))
        )

        api.sendMessage(token, message).enqueue(object : Callback<ResponseBody> {
            override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) {
                if (response.code() == HTTP_UNAUTHORIZED) {
                    handleUnauthorized()
                    return
                }

                if (response.isSuccessful) {
                    val id = response.body()?.string().orEmpty().trim().trim('"')
                    appendOwnMessage(chat, cleanText, id)
                } else {
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<ResponseBody>, t: Throwable) {
                sendError(AppError.NETWORK)
            }
        })
    }

    fun logout() {
        val oldToken = token
        username = ""
        password = ""
        token = ""
        prefs.edit().clear().apply()
        channelsLoaded = false
        channelsLoading = false
        messagesByChat.clear()
        endedChats.clear()
        channelsState.value = ChannelsState()
        messagesState.value = MessagesState()
        navigation.value = NavigationState()

        if (oldToken.isNotBlank()) {
            api.logout(oldToken).enqueue(object : Callback<ResponseBody> {
                override fun onResponse(call: Call<ResponseBody>, response: Response<ResponseBody>) = Unit
                override fun onFailure(call: Call<ResponseBody>, t: Throwable) = Unit
            })
        }
    }

    fun clearError(id: Long) {
        if (errorEvent.value?.id == id) {
            errorEvent.value = null
        }
    }

    private fun loadFirstMessages(chat: String) {
        if (messagesLoadingChat == chat) {
            return
        }

        messagesLoadingChat = chat
        api.getMessages(chat, MESSAGE_LIMIT, MAX_ID, true).enqueue(object : Callback<List<ChatMessage>> {
            override fun onResponse(call: Call<List<ChatMessage>>, response: Response<List<ChatMessage>>) {
                messagesLoadingChat = null
                if (response.code() == HTTP_UNAUTHORIZED) {
                    handleUnauthorized()
                    return
                }

                if (response.isSuccessful) {
                    val messages = normalizeMessages(response.body().orEmpty())
                    if (messages.size < MESSAGE_LIMIT) {
                        endedChats.add(chat)
                    }
                    messagesByChat[chat] = messages
                    if (navigation.value?.selectedChat == chat) {
                        messagesState.value = MessagesState(
                            chatName = chat,
                            items = messages,
                            endReached = endedChats.contains(chat)
                        )
                    }
                } else {
                    if (navigation.value?.selectedChat == chat) {
                        messagesState.value = MessagesState(chatName = chat)
                    }
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<List<ChatMessage>>, t: Throwable) {
                messagesLoadingChat = null
                if (navigation.value?.selectedChat == chat) {
                    messagesState.value = MessagesState(chatName = chat)
                }
                sendError(AppError.NETWORK)
            }
        })
    }

    private fun appendOwnMessage(chat: String, text: String, serverId: String) {
        val id = serverId.ifBlank { System.currentTimeMillis().toString() }
        val message = ChatMessage(
            id = id,
            from = username,
            to = chat,
            data = MessageData(text = TextData(text)),
            time = (System.currentTimeMillis() / 1000L).toString()
        )
        val newMessages = normalizeMessages(messagesByChat[chat].orEmpty() + message)
        messagesByChat[chat] = newMessages

        if (navigation.value?.selectedChat == chat) {
            messagesState.value = MessagesState(
                chatName = chat,
                items = newMessages,
                endReached = endedChats.contains(chat)
            )
        }
    }

    private fun handleUnauthorized() {
        token = ""
        prefs.edit().remove(KEY_TOKEN).apply()
        channelsLoaded = false
        channelsLoading = false
        messagesByChat.clear()
        endedChats.clear()
        channelsState.value = ChannelsState()
        messagesState.value = MessagesState()
        navigation.value = NavigationState()
        sendError(AppError.NEED_LOGIN)
    }

    private fun normalizeMessages(messages: List<ChatMessage>): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        for (message in messages) {
            val id = message.id
            val alreadyAdded = id != null && result.any { it.id == id }
            if (!alreadyAdded) {
                result.add(message)
            }
        }
        return result.sortedBy { messageIdValue(it) }
    }

    private fun messageIdValue(message: ChatMessage): Long {
        return message.id?.toLongOrNull() ?: Long.MAX_VALUE
    }

    private fun sendError(error: AppError) {
        errorId += 1
        errorEvent.value = ErrorEvent(errorId, error)
    }

    private fun ChannelsState?.orEmpty(): ChannelsState = this ?: ChannelsState()

    private fun MessagesState?.orEmpty(): MessagesState = this ?: MessagesState()

    private fun NavigationState?.orEmpty(): NavigationState = this ?: NavigationState()

    private companion object {
        const val PREFS_NAME = "chat_prefs"
        const val KEY_NAME = "name"
        const val KEY_PASSWORD = "password"
        const val KEY_TOKEN = "token"
        const val MESSAGE_LIMIT = 20
        const val MAX_ID = "281474976710655"
        const val HTTP_UNAUTHORIZED = 401
    }
}
