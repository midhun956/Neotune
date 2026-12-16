/*
 * Ported from BitChord (com.music.bitchord.data.innertube.Innertube), GPL-3.0-or-later.
 * Account/cookie/authenticated library endpoints omitted to keep NeoTune strictly account-free.
 */
package com.example.neotune.data.innertube

import com.example.neotune.data.DebugLog as Log
import com.example.neotune.data.Http
import com.example.neotune.data.LocaleTags
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.IOException
import java.util.Base64
import java.util.Locale

/**
 * Anonymous YouTube Music Innertube (youtubei) client.
 * Stream URLs are resolved separately by [StreamResolver] / [InnerTubeXResolver].
 */
object Innertube {
    @Volatile
    var appLanguage: () -> String? = { null }

    val currentLocaleTag: String
        get() {
            val raw = appLanguage()?.ifEmpty { null }
                ?: Locale.getDefault().toLanguageTag().ifEmpty { "en" }
            return LocaleTags.normalizeAppTag(raw)
        }

    val currentLanguage: String
        get() = LocaleTags.ytHl(currentLocaleTag)

    val currentRegion: String
        get() = LocaleTags.ytGl(currentLocaleTag)

    private val searchRegion: String?
        get() = LocaleTags.ytSearchGl(currentLocaleTag)

    private val acceptLanguageHeader: String
        get() = LocaleTags.acceptLanguage(currentLocaleTag)

    private const val MUSIC_BASE = "https://music.youtube.com/youtubei/v1"
    private const val MUSIC_ORIGIN = "https://music.youtube.com"
    private const val YOUTUBE_ORIGIN = "https://www.youtube.com"

    private const val WEB_REMIX_VERSION = "1.20260707.12.00"
    private const val WEB_REMIX_CLIENT_ID = "67"

    private const val WEB_CLIENT_VERSION = "2.20260708.00.00"
    private const val WEB_CLIENT_ID = "1"

    private const val ANDROID_MUSIC_CLIENT_ID = "21"
    private const val ANDROID_MUSIC_VERSION = "7.21.50"

    private const val TAG = "NeoTune"

    private const val WEB_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

    @Volatile
    private var visitorData: String? = null

    suspend fun ensureVisitorData(refresh: Boolean = false): String? {
        if (!refresh && visitorData != null) return visitorData
        runCatching { fetchVisitorData() }
            .onFailure { Log.w(TAG, "could not mint a visitor id: ${it.message}") }
            .getOrNull()
            ?.let { visitorData = it }
        return visitorData
    }

    private suspend fun fetchVisitorData(): String? {
        val body = client.get("https://www.youtube.com/sw.js_data") {
            header("User-Agent", WEB_USER_AGENT)
        }.bodyAsText()
        val payload = Json.parseToJsonElement(body.substringAfter("\n", body.drop(5)))
        return findVisitorData(payload)
    }

    private fun findVisitorData(element: JsonElement): String? = when (element) {
        is JsonArray -> element.firstNotNullOfOrNull { findVisitorData(it) }
        is JsonPrimitive -> element.contentOrNull?.takeIf { VISITOR_DATA.matches(it) }
        else -> null
    }

    private val VISITOR_DATA = Regex("""Cg[A-Za-z0-9_%-]{40,}""")

    private val json = Json { ignoreUnknownKeys = true }

    private val client = HttpClient(OkHttp) {
        engine { preconfigured = Http.client }
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 20_000
        }
        expectSuccess = true
    }

    private suspend fun <T> withRetry(attempts: Int = 3, block: suspend () -> T): T {
        var backoff = 500L
        repeat(attempts - 1) {
            try {
                return block()
            } catch (e: HttpRequestTimeoutException) {
                Log.d(TAG, "not retrying, request timed out: ${e.message}")
                throw e
            } catch (e: IOException) {
                Log.d(TAG, "retrying: ${e.message}")
            }
            delay(backoff)
            backoff *= 2
        }
        return block()
    }

    // ---- Public API ---------------------------------------------------------

    suspend fun browse(
        browseId: String,
        params: String? = null,
        region: String? = currentRegion,
        language: String? = null,
        useVisitorData: Boolean = true,
    ): JsonObject =
        postMusic("browse", region = region, language = language, useVisitorData = useVisitorData) {
            put("browseId", browseId)
            params?.let { put("params", it) }
        }

    suspend fun charts(country: String): JsonObject =
        postMusic(
            endpoint = "browse",
            region = country.takeUnless { it == "ZZ" },
            language = "en",
            useVisitorData = false,
        ) {
            put("browseId", "FEmusic_charts")
            putJsonObject("formData") { put("selectedValues", JsonArray(listOf(JsonPrimitive(country)))) }
        }

    suspend fun browseMobile(browseId: String, params: String? = null): JsonObject =
        postMusicAnonymous(
            endpoint = "browse",
            clientId = ANDROID_MUSIC_CLIENT_ID,
            clientName = "ANDROID_MUSIC",
            clientVersion = ANDROID_MUSIC_VERSION,
        ) {
            put("browseId", browseId)
            params?.let { put("params", it) }
        }

    suspend fun browseContinuation(token: String): JsonObject = postMusic(
        endpoint = "browse",
        query = mapOf("ctoken" to token, "continuation" to token, "type" to "next"),
    ) {
        put("continuation", token)
    }

    suspend fun next(videoId: String, region: String? = currentRegion): JsonObject = postMusic("next", region = region) {
        put("videoId", videoId)
        put("playlistId", "RDAMVM$videoId")
        put("isAudioOnly", true)
    }

    suspend fun nextContinuation(token: String): JsonObject = postMusic(
        endpoint = "next",
        query = mapOf("ctoken" to token, "continuation" to token, "type" to "next"),
    ) {
        put("continuation", token)
    }

    suspend fun webNext(videoId: String): JsonObject = withRetry(attempts = 2) {
        client.post("$YOUTUBE_ORIGIN/youtubei/v1/next") {
            contentType(ContentType.Application.Json)
            parameter("prettyPrint", "false")
            header("User-Agent", WEB_USER_AGENT)
            header("Origin", YOUTUBE_ORIGIN)
            header("Referer", "$YOUTUBE_ORIGIN/")
            header("X-YouTube-Client-Name", WEB_CLIENT_ID)
            header("X-YouTube-Client-Version", WEB_CLIENT_VERSION)
            header("Accept-Language", acceptLanguageHeader)
            setBody(
                buildJsonObject {
                    putJsonObject("context") {
                        putJsonObject("client") {
                            put("clientName", "WEB")
                            put("clientVersion", WEB_CLIENT_VERSION)
                            put("hl", currentLanguage)
                            put("gl", currentRegion)
                        }
                    }
                    put("videoId", videoId)
                },
            )
        }.body<JsonObject>()
    }

    suspend fun nextPlaylist(playlistId: String, videoId: String? = null, params: String? = null): JsonObject =
        postMusic("next") {
            videoId?.let { put("videoId", it) }
            put("playlistId", playlistId)
            params?.let { put("params", it) }
            put("isAudioOnly", true)
        }

    suspend fun transcript(videoId: String): JsonObject = postMusic("get_transcript") {
        val bytes = byteArrayOf(10, videoId.toByteArray().size.toByte()) + videoId.toByteArray()
        put("params", Base64.getEncoder().encodeToString(bytes))
    }

    suspend fun search(query: String, params: String? = null): JsonObject =
        postMusicAnonymous("search", region = searchRegion) {
            put("query", query)
            params?.let { put("params", it) }
        }

    suspend fun searchContinuation(token: String): JsonObject = postMusic(
        endpoint = "search",
        query = mapOf("ctoken" to token, "continuation" to token, "type" to "next"),
        region = searchRegion,
    ) {
        put("continuation", token)
    }

    suspend fun searchSuggestions(input: String): JsonObject =
        postMusicAnonymous("music/get_search_suggestions", region = searchRegion) {
            put("input", input)
        }

    suspend fun searchTypeahead(query: String): JsonObject =
        postMusicAnonymous("search", region = searchRegion) {
            put("query", query)
        }

    private suspend fun postMusic(
        endpoint: String,
        query: Map<String, String> = emptyMap(),
        region: String? = currentRegion,
        language: String? = null,
        useVisitorData: Boolean = true,
        bodyExtras: JsonObjectBuilder.() -> Unit,
    ): JsonObject {
        val hl = language ?: currentLanguage
        val activeVisitorData = if (useVisitorData) visitorData else null
        val response = withRetry {
            client.post("$MUSIC_BASE/$endpoint") {
                contentType(ContentType.Application.Json)
                parameter("prettyPrint", "false")
                parameter("hl", hl)
                header("Accept-Language", language ?: acceptLanguageHeader)
                query.forEach { (key, value) -> parameter(key, value) }
                header("X-Origin", MUSIC_ORIGIN)
                header("Origin", MUSIC_ORIGIN)
                header("Referer", "$MUSIC_ORIGIN/")
                header("X-YouTube-Client-Name", WEB_REMIX_CLIENT_ID)
                header("X-YouTube-Client-Version", WEB_REMIX_VERSION)
                activeVisitorData?.let { header("X-Goog-Visitor-Id", it) }
                setBody(
                    buildJsonObject {
                        putJsonObject("context") {
                            putJsonObject("client") {
                                put("clientName", "WEB_REMIX")
                                put("clientVersion", WEB_REMIX_VERSION)
                                put("hl", hl)
                                region?.let { put("gl", it) }
                                activeVisitorData?.let { put("visitorData", it) }
                            }
                            putJsonObject("user") {
                                put("lockedSafetyMode", false)
                            }
                            putJsonObject("request") { put("useSsl", true) }
                        }
                        bodyExtras()
                    },
                )
            }.body<JsonObject>()
        }

        if (useVisitorData && visitorData == null) {
            visitorData = response["responseContext"]?.jsonObject
                ?.get("visitorData")?.jsonPrimitive?.content
        }
        return response
    }

    private suspend fun postMusicAnonymous(
        endpoint: String,
        region: String? = currentRegion,
        clientId: String = WEB_REMIX_CLIENT_ID,
        clientName: String = "WEB_REMIX",
        clientVersion: String = WEB_REMIX_VERSION,
        bodyExtras: JsonObjectBuilder.() -> Unit,
    ): JsonObject {
        return withRetry {
            client.post("$MUSIC_BASE/$endpoint") {
                contentType(ContentType.Application.Json)
                parameter("prettyPrint", "false")
                header("X-Origin", MUSIC_ORIGIN)
                header("Origin", MUSIC_ORIGIN)
                header("Referer", "$MUSIC_ORIGIN/")
                header("X-YouTube-Client-Name", clientId)
                header("X-YouTube-Client-Version", clientVersion)
                header("Accept-Language", acceptLanguageHeader)
                parameter("hl", currentLanguage)
                visitorData?.let { header("X-Goog-Visitor-Id", it) }
                setBody(
                    buildJsonObject {
                        putJsonObject("context") {
                            putJsonObject("client") {
                                put("clientName", clientName)
                                put("clientVersion", clientVersion)
                                put("hl", currentLanguage)
                                region?.let { put("gl", it) }
                                visitorData?.let { put("visitorData", it) }
                            }
                            putJsonObject("user") {
                                put("lockedSafetyMode", false)
                            }
                            putJsonObject("request") { put("useSsl", true) }
                        }
                        bodyExtras()
                    },
                )
            }.body<JsonObject>()
        }
    }
}
