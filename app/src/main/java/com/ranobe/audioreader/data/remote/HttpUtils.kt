package com.ranobe.audioreader.data.remote

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import java.io.IOException
import java.net.URLEncoder
import kotlin.coroutines.resumeWithException

class HttpStatusException(val statusCode: Int) : IOException("HTTP $statusCode")
class NetworkIOException(message: String = "Ошибка сети при загрузке") : IOException(message)

private const val MAX_HTTP_RESPONSE_BYTES = 12L * 1024 * 1024
private class ResponseTooLargeException : IOException("Ответ сервера слишком большой")

val SourceJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

inline fun <reified T> String.parseJson(): T = SourceJson.decodeFromString(this)

fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

suspend fun OkHttpClient.fetchString(url: String, headers: Map<String, String> = emptyMap()): String =
    suspendCancellableCoroutine { continuation ->
        val request = try {
            Request.Builder().url(url).apply {
                headers.forEach { (key, value) -> header(key, value) }
            }.build()
        } catch (_: IllegalArgumentException) {
            continuation.resumeWithException(IOException("Некорректный HTTP-запрос"))
            return@suspendCancellableCoroutine
        }
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(NetworkIOException())
            }

            override fun onResponse(call: Call, response: Response) {
                if (!continuation.isActive) {
                    response.close()
                    return
                }
                val result: Result<String> = try {
                    response.use {
                        when {
                            !it.isSuccessful -> Result.failure(HttpStatusException(it.code))
                            it.body == null -> Result.failure(IOException("Пустой ответ сервера"))
                            else -> Result.success(it.body!!.readBoundedString())
                        }
                    }
                } catch (error: HttpStatusException) {
                    Result.failure(error)
                } catch (error: ResponseTooLargeException) {
                    Result.failure(error)
                } catch (_: IOException) {
                    Result.failure(NetworkIOException())
                }
                continuation.resumeWith(result)
            }
        })
    }

private fun ResponseBody.readBoundedString(): String {
    if (contentLength() > MAX_HTTP_RESPONSE_BYTES) throw ResponseTooLargeException()
    val source = source()
    val buffer = Buffer()
    var total = 0L
    while (true) {
        val count = source.read(buffer, minOf(8192L, MAX_HTTP_RESPONSE_BYTES + 1 - total))
        if (count == -1L) break
        if (count == 0L) continue
        total += count
        if (total > MAX_HTTP_RESPONSE_BYTES) throw ResponseTooLargeException()
    }
    val charset = contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
    return buffer.readString(charset).removePrefix("\uFEFF")
}
