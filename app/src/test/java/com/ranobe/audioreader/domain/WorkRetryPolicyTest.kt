package com.ranobe.audioreader.domain

import com.ranobe.audioreader.data.remote.HttpStatusException
import com.ranobe.audioreader.data.remote.NetworkIOException
import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkRetryPolicyTest {
    @Test fun retriesTransientNetworkFailures() {
        assertTrue(WorkRetryPolicy.shouldRetry(NetworkIOException()))
    }

    @Test fun retriesOnlyTransientHttpStatuses() {
        listOf(408, 429, 500, 503, 599).forEach { assertTrue(WorkRetryPolicy.shouldRetry(HttpStatusException(it))) }
        listOf(400, 401, 403, 404, 409, 499).forEach { assertFalse(WorkRetryPolicy.shouldRetry(HttpStatusException(it))) }
    }

    @Test fun doesNotRetryParsingStorageOrConfigurationFailures() {
        assertFalse(WorkRetryPolicy.shouldRetry(IOException("corrupt zip")))
        assertFalse(WorkRetryPolicy.shouldRetry(IllegalArgumentException("invalid model")))
        assertFalse(WorkRetryPolicy.shouldRetry(IllegalStateException("invalid response")))
    }
}
