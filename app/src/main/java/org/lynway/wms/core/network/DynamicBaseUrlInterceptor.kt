package org.lynway.wms.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import org.lynway.wms.core.storage.AppPreferences
import java.io.IOException

class DynamicNetworkInterceptor(
    private val preferences: AppPreferences
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val config = runBlocking { preferences.getConnectionSync() }
        val baseUrl = config.serverUrl.toHttpUrlOrNull()
            ?: throw IOException("Адрес сервера не настроен")

        val original = chain.request()
        val newUrl = original.url.newBuilder()
            .scheme(baseUrl.scheme)
            .host(baseUrl.host)
            .port(baseUrl.port)
            .build()

        val requestBuilder = original.newBuilder().url(newUrl)
        if (config.token.isNotBlank()) {
            requestBuilder.header("Authorization", "Bearer ${config.token}")
        }

        return chain.proceed(requestBuilder.build())
    }
}
