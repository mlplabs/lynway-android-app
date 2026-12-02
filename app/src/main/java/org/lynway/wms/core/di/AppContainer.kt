package org.lynway.wms.core.di

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.lynway.wms.core.network.DynamicNetworkInterceptor
import org.lynway.wms.core.network.WmsApi
import org.lynway.wms.core.storage.AppPreferences
import org.lynway.wms.core.storage.LocalHistoryFeedRepository
import org.lynway.wms.domain.home.HomeFeedRepository
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit
import coil.ImageLoader

class AppContainer(context: Context) {

    val preferences = AppPreferences(context.applicationContext)

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }


    val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(DynamicNetworkInterceptor(preferences))
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        })
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val retrofit = Retrofit.Builder()
        // Плейсхолдер, реальный хост и порт подставляет DynamicNetworkInterceptor
        .baseUrl("http://localhost/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val api: WmsApi = retrofit.create(WmsApi::class.java)

    val imageLoader: ImageLoader = ImageLoader.Builder(context.applicationContext)
        .okHttpClient(okHttpClient)
        .build()

    val homeFeed: HomeFeedRepository = LocalHistoryFeedRepository(context.applicationContext, json)
}
