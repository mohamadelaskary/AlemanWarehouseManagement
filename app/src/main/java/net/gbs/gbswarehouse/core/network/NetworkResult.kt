package net.gbs.gbswarehouse.core.network

import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.domain.model.Message

sealed class NetworkResult<out T> {

    data class Success<T>(
        val data: T,
        val message: String? = null
    ) : NetworkResult<T>()

    data class BusinessError(
        val message: String
    ) : NetworkResult<Nothing>()

    data class HttpError(
        val code: Int,
        val message: String
    ) : NetworkResult<Nothing>()

    data class NetworkError(
        val message: String
    ) : NetworkResult<Nothing>()

    data class UnknownError(
        val message: String
    ) : NetworkResult<Nothing>()

    object Loading : NetworkResult<Nothing>()

    fun <R> map(mapper: (T) -> R): NetworkResult<R> {
        return when (this) {
            is Success -> Success(mapper(data), message)
            is BusinessError -> BusinessError(message)
            is HttpError -> HttpError(code, message)
            is NetworkError -> NetworkError(message)
            is UnknownError -> UnknownError(message)
            is Loading -> Loading
        }
    }
}

/**
 * Returns [Message.Real] with [message] for [NetworkResult.BusinessError],
 * and [Message.Resource] pointing to [R.string.error_in_connection] for all non-business API errors
 * (HttpError, NetworkError, UnknownError).
 */
val NetworkResult<*>.errorMessage: Message
    get() = when (this) {
        is NetworkResult.BusinessError -> Message.real(message)
        is NetworkResult.HttpError -> Message.res(R.string.error_in_connection)
        is NetworkResult.NetworkError -> Message.res(R.string.error_in_connection)
        is NetworkResult.UnknownError -> Message.res(R.string.error_in_connection)
        is NetworkResult.Success -> Message.real(message ?: "")
        is NetworkResult.Loading -> Message.real("")
    }

/**
 * String version of the error message for places using raw String error state.
 * Returns [message] for [NetworkResult.BusinessError], and "خطأ في الاتصال" for non-business API errors.
 */
val NetworkResult<*>.errorString: String
    get() = when (this) {
        is NetworkResult.BusinessError -> message
        else -> "خطأ في الاتصال"
    }
