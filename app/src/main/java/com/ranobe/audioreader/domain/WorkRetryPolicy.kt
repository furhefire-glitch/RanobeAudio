package com.ranobe.audioreader.domain

import com.ranobe.audioreader.data.remote.HttpStatusException
import com.ranobe.audioreader.data.remote.NetworkIOException

object WorkRetryPolicy {
    fun shouldRetry(error: Throwable): Boolean = when (error) {
        is NetworkIOException -> true
        is HttpStatusException -> error.statusCode == 408 || error.statusCode == 429 || error.statusCode in 500..599
        else -> false
    }
}
