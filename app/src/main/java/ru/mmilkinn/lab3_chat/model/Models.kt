package ru.mmilkinn.lab3_chat.model

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val name: String,
    val pwd: String
)

data class ChatMessage(
    val id: String? = null,
    val from: String? = null,
    val to: String? = null,
    val data: MessageData? = null,
    val time: String? = null
)

data class SendMessage(
    val from: String,
    val to: String,
    val data: MessageData
)

data class MessageData(
    @SerializedName("Text")
    val text: TextData? = null,
    @SerializedName("Image")
    val image: ImageData? = null
)

data class TextData(
    val text: String = ""
)

data class ImageData(
    val link: String? = null
)

data class NavigationState(
    val isLoggedIn: Boolean = false,
    val autoLoginLoading: Boolean = false,
    val selectedChat: String? = null,
    val imageLink: String? = null
)

data class ChannelsState(
    val loading: Boolean = false,
    val items: List<String> = emptyList()
)

data class MessagesState(
    val chatName: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<ChatMessage> = emptyList(),
    val endReached: Boolean = false
)

data class ErrorEvent(
    val id: Long,
    val error: AppError
)

enum class AppError {
    BAD_LOGIN,
    EMPTY_MESSAGE,
    NETWORK,
    NEED_LOGIN,
    SERVER,
    UNKNOWN
}
