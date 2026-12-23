/*
 * Ported from BitChord (com.music.bitchord.data.Http), GPL-3.0-or-later.
 */
package com.example.neotune.data

import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * One shared OkHttp transport for the whole app.
 *
 * Sharing matters: googlevideo binds a stream URL to the connection context of
 * the `player` request that minted it. If Innertube and ExoPlayer used
 * separate HTTP stacks they could resolve to different addresses (v4 vs v6)
 * and the media fetch would come back 403. Sharing the transport keeps DNS,
 * address family and connection pooling identical for both.
 */
object Http {
    /** Closing an idle TLS socket can perform network I/O, so never do it on the caller's thread. */
    private val connectionEvictor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "NeoTune-connection-evictor").apply { isDaemon = true }
    }

    /**
     * Ktor's OkHttp engine shuts down the dispatcher executor of the client it
     * derives from `preconfigured` when an `HttpClient` closes. Since derived
     * clients share this app-wide dispatcher, ignoring shutdown keeps the pool
     * alive for the lifetime of the process (idle threads still expire after 60s).
     */
    private class ProcessLifetimeExecutor(
        private val delegate: ExecutorService,
    ) : AbstractExecutorService() {
        override fun execute(command: Runnable) = delegate.execute(command)
        override fun shutdown() = Unit
        override fun shutdownNow(): MutableList<Runnable> = mutableListOf()
        override fun isShutdown() = false
        override fun isTerminated() = false
        override fun awaitTermination(timeout: Long, unit: TimeUnit) = false
    }

    private val dispatcherExecutor: ExecutorService = ProcessLifetimeExecutor(
        ThreadPoolExecutor(0, Int.MAX_VALUE, 60, TimeUnit.SECONDS, SynchronousQueue()) { task ->
            Thread(task, "OkHttp Dispatcher").apply { isDaemon = false }
        },
    )

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .dispatcher(Dispatcher(dispatcherExecutor).apply { maxRequestsPerHost = 16 })
        .connectionPool(ConnectionPool(16, 5, TimeUnit.MINUTES))
        .dns(YouTubeAddressFamily.dns)
        .addInterceptor(YouTubeAddressFamily.connectGuard)
        .build()

    val transportClient: OkHttpClient = baseClient
    val client: OkHttpClient = baseClient

    /** Drops pooled connections so subsequent requests pick up a new address family. */
    fun evictConnections() {
        connectionEvictor.execute { client.connectionPool.evictAll() }
    }
}
