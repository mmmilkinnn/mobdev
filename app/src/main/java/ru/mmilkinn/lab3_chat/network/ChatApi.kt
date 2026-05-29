package ru.mmilkinn.lab3_chat.network

import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import ru.mmilkinn.lab3_chat.model.ChatMessage
import ru.mmilkinn.lab3_chat.model.LoginRequest
import ru.mmilkinn.lab3_chat.model.SendMessage

interface ChatApi {
    @POST("login")
    fun login(@Body request: LoginRequest): Call<ResponseBody>

    @GET("channels")
    fun getChannels(): Call<List<String>>

    @GET("channel/{name}")
    fun getMessages(
        @Path("name") name: String,
        @Query("limit") limit: Int,
        @Query("lastKnownId") lastKnownId: String,
        @Query("reverse") reverse: Boolean
    ): Call<List<ChatMessage>>

    @POST("messages")
    fun sendMessage(
        @Header("X-Auth-Token") token: String,
        @Body message: SendMessage
    ): Call<ResponseBody>

    @POST("logout")
    fun logout(@Header("X-Auth-Token") token: String): Call<ResponseBody>
}
