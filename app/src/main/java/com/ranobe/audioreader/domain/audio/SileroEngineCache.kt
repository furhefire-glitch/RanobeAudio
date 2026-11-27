package com.ranobe.audioreader.domain.audio

import android.annotation.SuppressLint
import android.content.Context
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal object SileroEngineCache {
    private data class Key(val modelPath: String, val sampleRate: Int)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var key: Key? = null
    @SuppressLint("StaticFieldLeak")
    private var engine: SileroTtsEngine? = null
    private var releaseJob: Job? = null

    suspend fun <T> use(
        context: Context,
        modelDir: File,
        sampleRate: Int,
        block: suspend (SileroTtsEngine) -> T,
    ): T {
        val requested = Key(modelDir.canonicalPath, sampleRate)
        return AudioWorkCoordinator.mutex.withLock {
            currentCoroutineContext().ensureActive()
            releaseJob?.cancel()
            releaseJob = null
            var active: SileroTtsEngine? = null
            try {
                val current = engine?.takeIf { key == requested } ?: run {
                    engine?.release()
                    engine = null
                    key = null
                    val created = SileroTtsEngine(context.applicationContext)
                    try {
                        created.load(modelDir, sampleRate)
                    } catch (error: Throwable) {
                        created.release()
                        throw error
                    }
                    engine = created
                    key = requested
                    created
                }
                active = current
                block(current)
            } catch (error: Throwable) {
                releaseLocked()
                throw error
            } finally {
                val cached = active
                if (cached != null && engine === cached) {
                    releaseJob = scope.launch {
                        delay(IDLE_RELEASE_MS)
                        AudioWorkCoordinator.mutex.withLock {
                            if (engine === cached && key == requested) releaseLocked()
                        }
                    }
                }
            }
        }
    }

    suspend fun release() = withContext(Dispatchers.IO) {
        AudioWorkCoordinator.mutex.withLock { releaseLocked() }
    }

    fun invalidateLocked(modelDir: File) {
        if (key?.modelPath == modelDir.canonicalPath) releaseLocked()
    }

    private fun releaseLocked() {
        val pending = releaseJob
        releaseJob = null
        pending?.cancel()
        val loaded = engine
        engine = null
        key = null
        loaded?.release()
    }

    private const val IDLE_RELEASE_MS = 120_000L
}
