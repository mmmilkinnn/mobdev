package ru.mmilkinn.lab3_chat

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import com.google.gson.Gson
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
    private val gson = Gson()
    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val messagesByChat = mutableMapOf<String, List<ChatMessage>>()
    private val endedChats = mutableSetOf<String>()
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            mainHandler.post {
                if (token.isNotBlank()) {
                    channelsLoaded = false
                    loadChannelsOnce()
                    navigation.value?.selectedChat?.let { loadFirstMessages(it) }
                }
            }
        }
    }

    private var started = false
    private var channelsLoaded = false
    private var channelsLoading = false
    private var messagesLoadingChat: String? = null
    private var moreLoadingChat: String? = null
    private var errorId = 0L

    private var username = prefs.getString(KEY_NAME, "").orEmpty()
    private var password = prefs.getString(KEY_PASSWORD, "").orEmpty()
    private var token = prefs.getString(KEY_TOKEN, "").orEmpty()

    init {
        loadCache()
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
    }

    fun start() {
        if (started) {
            return
        }
        started = true

        if (token.isNotBlank()) {
            navigation.value = NavigationState(isLoggedIn = true)
            loadChannelsOnce()
        } else if (username.isNotBlank() && password.isNotBlank()) {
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

                    saveLogin(cleanName, pwd, newToken)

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
                    saveChannels(channels)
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

        if (messagesByChat[chat] == null) {
            messagesState.value = MessagesState(chatName = chat, loading = true)
        } else {
            showMessages(chat)
        }
        loadFirstMessages(chat)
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

                    setMessages(chat, oldMessages + newMessages)
                    if (navigation.value?.selectedChat == chat) {
                        showMessages(chat)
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

        if (!isOnline()) {
            sendError(AppError.NETWORK)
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
        clearData()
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
                    val oldMessages = messagesByChat[chat].orEmpty()
                    val messages = setMessages(chat, oldMessages + response.body().orEmpty())
                    if (messages.size < MESSAGE_LIMIT) {
                        endedChats.add(chat)
                    }
                    if (navigation.value?.selectedChat == chat) {
                        showMessages(chat)
                    }
                } else {
                    if (navigation.value?.selectedChat == chat) {
                        showMessages(chat)
                    }
                    sendError(AppError.SERVER)
                }
            }

            override fun onFailure(call: Call<List<ChatMessage>>, t: Throwable) {
                messagesLoadingChat = null
                if (navigation.value?.selectedChat == chat) {
                    showMessages(chat)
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
        setMessages(chat, messagesByChat[chat].orEmpty() + message)

        if (navigation.value?.selectedChat == chat) {
            showMessages(chat)
        }
    }

    private fun handleUnauthorized() {
        token = ""
        prefs.edit().remove(KEY_TOKEN).apply()
        clearData()
        navigation.value = NavigationState()
        sendError(AppError.NEED_LOGIN)
    }

    override fun onCleared() {
        super.onCleared()
        connectivityManager.unregisterNetworkCallback(networkCallback)
    }

    private fun normalizeMessages(messages: List<ChatMessage>): List<ChatMessage> {
        val result = mutableListOf<ChatMessage>()
        for (message in messages) {
            val id = message.id
            val alreadyAdded = if (id != null) {
                result.any { it.id == id }
            } else {
                result.any {
                    it.from == message.from &&
                        it.to == message.to &&
                        it.time == message.time &&
                        it.data?.text?.text == message.data?.text?.text
                }
            }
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

    private fun saveLogin(name: String, pwd: String, newToken: String) {
        username = name
        password = pwd
        token = newToken
        prefs.edit()
            .putString(KEY_NAME, username)
            .putString(KEY_PASSWORD, password)
            .putString(KEY_TOKEN, token)
            .apply()
    }

    private fun clearData() {
        channelsLoaded = false
        channelsLoading = false
        messagesByChat.clear()
        endedChats.clear()
        channelsState.value = ChannelsState()
        messagesState.value = MessagesState()
    }

    private fun showMessages(chat: String) {
        messagesState.value = MessagesState(
            chatName = chat,
            items = messagesByChat[chat].orEmpty(),
            endReached = endedChats.contains(chat)
        )
    }

    private fun setMessages(chat: String, messages: List<ChatMessage>): List<ChatMessage> {
        val newMessages = normalizeMessages(messages)
        messagesByChat[chat] = newMessages
        saveMessages(chat, newMessages)
        return newMessages
    }

    private fun loadCache() {
        val channels = readChannels()
        if (channels.isNotEmpty()) {
            channelsState.value = ChannelsState(items = channels)
        }

        for (chat in channels) {
            val messages = readMessages(chat)
            if (messages.isNotEmpty()) {
                messagesByChat[chat] = messages
            }
        }
    }

    private fun readChannels(): List<String> {
        val json = prefs.getString(KEY_CHANNELS, "").orEmpty()
        if (json.isBlank()) {
            return emptyList()
        }
        return try {
            gson.fromJson(json, Array<String>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun readMessages(chat: String): List<ChatMessage> {
        val json = prefs.getString(KEY_MESSAGES + chat, "").orEmpty()
        if (json.isBlank()) {
            return emptyList()
        }
        return try {
            gson.fromJson(json, Array<ChatMessage>::class.java).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveChannels(channels: List<String>) {
        prefs.edit().putString(KEY_CHANNELS, gson.toJson(channels)).apply()
    }

    private fun saveMessages(chat: String, messages: List<ChatMessage>) {
        prefs.edit().putString(KEY_MESSAGES + chat, gson.toJson(messages)).apply()
    }

    private fun isOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val info = connectivityManager.getNetworkCapabilities(network) ?: return false
        return info.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun ChannelsState?.orEmpty(): ChannelsState = this ?: ChannelsState()

    private fun MessagesState?.orEmpty(): MessagesState = this ?: MessagesState()

    private fun NavigationState?.orEmpty(): NavigationState = this ?: NavigationState()

    private companion object {
        const val PREFS_NAME = "chat_prefs"
        const val KEY_NAME = "name"
        const val KEY_PASSWORD = "password"
        const val KEY_TOKEN = "token"
        const val KEY_CHANNELS = "channels"
        const val KEY_MESSAGES = "messages_"
        const val MESSAGE_LIMIT = 20
        const val MAX_ID = "281474976710655"
        const val HTTP_UNAUTHORIZED = 401
    }
}
