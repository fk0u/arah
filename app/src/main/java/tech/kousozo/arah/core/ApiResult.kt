package tech.kousozo.arah.core

/** Hasil panggilan jaringan. Pesan [Err.message] sudah siap ditampilkan ke pengguna. */
sealed interface ApiResult<out T> {
    data class Ok<out T>(val value: T) : ApiResult<T>
    data class Err(val message: String, val cause: Throwable? = null) : ApiResult<Nothing>
}
