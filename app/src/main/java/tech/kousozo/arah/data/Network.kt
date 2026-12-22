package tech.kousozo.arah.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import tech.kousozo.arah.BuildConfig
import tech.kousozo.arah.core.ApiResult
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object ArahJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }
}

object Network {
    /**
     * Layanan publik (komoot Photon, FOSSGIS Valhalla) minta User-Agent yang jelas.
     * Isi `arah.contact` di gradle.properties supaya operatornya bisa menghubungi kalau ada masalah.
     */
    val userAgent: String = buildString {
        append("Arah/").append(BuildConfig.VERSION_NAME).append(" (Android; personal navigation")
        if (BuildConfig.CONTACT.isNotBlank()) append("; ").append(BuildConfig.CONTACT)
        append(')')
    }

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).build())
            }
            .build()
    }
}

internal suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    enqueue(object : Callback {
        override fun onResponse(call: Call, response: Response) {
            cont.resume(response)
        }

        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }
    })
    cont.invokeOnCancellation { runCatching { cancel() } }
}

/** Jalankan request dan ubah semua kegagalan umum jadi [ApiResult.Err] dengan pesan yang jelas. */
internal suspend fun <T> execute(
    client: OkHttpClient,
    request: Request,
    parse: (code: Int, body: String) -> ApiResult<T>,
): ApiResult<T> = withContext(Dispatchers.IO) {
    try {
        client.newCall(request).await().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.code == 429) {
                ApiResult.Err("Server sedang membatasi permintaan, coba lagi sebentar")
            } else {
                parse(response.code, body)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        ApiResult.Err("Koneksi gagal, cek internet HP", e)
    } catch (e: SerializationException) {
        ApiResult.Err("Respons server tidak bisa dibaca", e)
    } catch (e: IllegalArgumentException) {
        ApiResult.Err("Data dari server tidak valid", e)
    }
}
