package io.github.xiangli0914.dreamweather.core.result

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException

/** 统一的错误类型，UI 层据此映射为友好提示。 */
sealed class AppError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    class Network(cause: Throwable? = null) : AppError("network", cause)
    class RateLimited(val retryAfterSec: Long?) : AppError("rate limited")
    class Http(val code: Int) : AppError("HTTP $code")
    class Parse(cause: Throwable? = null) : AppError("parse", cause)
    class LocationUnavailable : AppError("location unavailable")
    class LocationDisabled : AppError("location disabled")
    class PermissionDenied : AppError("permission denied")
    class MissingCredentials(val providerId: String) : AppError("missing credentials: $providerId")
    class ProviderNotFound(val id: String) : AppError("provider not found: $id")
    class Unknown(cause: Throwable? = null) : AppError("unknown", cause)

    companion object {
        fun from(t: Throwable): AppError = when (t) {
            is AppError -> t
            is SerializationException, is IllegalArgumentException -> Parse(t)
            is IOException -> Network(t)
            else -> Unknown(t)
        }
    }
}

/** 与 runCatching 类似，但不会吞掉协程取消，并把异常统一转换为 [AppError]。 */
suspend inline fun <T> appResult(crossinline block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(AppError.from(e))
}
