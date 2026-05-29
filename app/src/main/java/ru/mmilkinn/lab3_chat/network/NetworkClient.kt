package ru.mmilkinn.lab3_chat.network

import android.net.Uri
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object NetworkClient {
    private const val BASE_URL = "https://faerytea.name/"

    private val client = OkHttpClient.Builder()
        .build()

    val api: ChatApi = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(ChatApi::class.java)

    fun thumbUrl(path: String): String {
        return BASE_URL + "thumb/" + encodePath(path)
    }

    fun imageUrl(path: String): String {
        return BASE_URL + "img/" + encodePath(path)
    }

    private fun encodePath(path: String): String {
        return Uri.encode(path.trimStart('/'), "/")
    }
}
