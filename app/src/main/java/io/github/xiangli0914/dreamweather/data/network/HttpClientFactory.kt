package io.github.xiangli0914.dreamweather.data.network

import android.util.Log
import io.github.xiangli0914.dreamweather.BuildConfig
import io.github.xiangli0914.dreamweather.core.result.AppError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

object HttpClientFactory {
    /** HTTP 磁盘缓存严格封顶 4 MB（与天气快照缓存合计不超过 8 MB）。 */
    const val HTTP_CACHE_MAX_BYTES: Long = 4L * 1024 * 1024

    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    val userAgent: String = "DreamWeather/${BuildConfig.VERSION_NAME} (${BuildConfig.CONTACT})"

    fun create(isDebug: Boolean = BuildConfig.DEBUG, cacheDir: File? = null): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false) // 由自定义 RetryInterceptor 统一控制
            .addInterceptor(UserAgentInterceptor(userAgent))
            .addInterceptor(RetryInterceptor(maxRetries = 1))

        if (cacheDir != null) {
            builder.cache(Cache(File(cacheDir, "dw_http_cache"), HTTP_CACHE_MAX_BYTES))
        }
        if (isDebug) {
            builder.addInterceptor(RedactingLogInterceptor())
        }
        return builder.build()
    }
}

private class UserAgentInterceptor(private val userAgent: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request().newBuilder()
            .header("User-Agent", userAgent)
            .build()
        return chain.proceed(req)
    }
}

/** 仅对网络 IO 异常与 5xx 最多重试 1 次；绝不重试 429。 */
private class RetryInterceptor(private val maxRetries: Int) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        var attempt = 0
        while (true) {
            try {
                val resp = chain.proceed(req)
                if (resp.code in 500..599 && attempt < maxRetries) {
                    resp.close()
                    attempt++
                    Thread.sleep(600L * attempt)
                    continue
                }
                return resp
            } catch (e: IOException) {
                if (attempt >= maxRetries) throw e
                attempt++
                try {
                    Thread.sleep(600L * attempt)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    throw e
                }
            }
        }
    }
}

/** 仅在 Debug 生效的脱敏日志拦截器：严禁打印 API Key / Token / Authorization 头。 */
internal class RedactingLogInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val req = chain.request()
        val safeUrl = redactUrl(req.url)
        val startMs = System.currentTimeMillis()
        return try {
            val resp = chain.proceed(req)
            val costMs = System.currentTimeMillis() - startMs
            Log.d(TAG, "${req.method} $safeUrl -> ${resp.code} (${costMs}ms)")
            resp
        } catch (e: Exception) {
            val costMs = System.currentTimeMillis() - startMs
            Log.d(TAG, "${req.method} $safeUrl -> ERR ${e.javaClass.simpleName} (${costMs}ms)")
            throw e
        }
    }

    companion object {
        private const val TAG = "DreamWeatherHttp"
        private val SENSITIVE_PARAMS = setOf("key", "apikey", "api_key", "token", "appid", "secret", "access_token")

        fun redactUrl(url: HttpUrl): String {
            if (url.querySize == 0) return url.toString()
            val b = url.newBuilder().query(null)
            for (i in 0 until url.querySize) {
                val name = url.queryParameterName(i)
                val value = url.queryParameterValue(i)
                if (name.lowercase() in SENSITIVE_PARAMS) {
                    b.addQueryParameter(name, "***")
                } else {
                    b.addQueryParameter(name, value)
                }
            }
            return b.build().toString()
        }
    }
}

/** 在 IO 线程执行请求并返回文本响应体；统一将 429 / 非 2xx 映射为 [AppError]。 */
suspend fun OkHttpClient.executeText(request: Request): String = withContext(Dispatchers.IO) {
    newCall(request).execute().use { resp ->
        when {
            resp.code == 429 -> {
                val retryAfter = resp.header("Retry-After")?.trim()?.toLongOrNull()
                throw AppError.RateLimited(retryAfter)
            }
            !resp.isSuccessful -> throw AppError.Http(resp.code)
            else -> resp.body.string()
        }
    }
}
