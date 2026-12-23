package com.example.neotune

import com.example.neotune.data.innertube.PlayabilityLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayabilityLogTest {

    @Test
    fun `logs status reason client and video id for non-OK responses`() {
        val request = """{"videoId":"dQw4w9WgXcQ","context":{"client":{"clientName":"VISIONOS"}}}"""
        val response = """{"responseContext":{},"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm you\u0027re not a bot"}}"""
        val result = PlayabilityLog.describe(request, response)
        assertEquals("dQw4w9WgXcQ" to "player VISIONOS: LOGIN_REQUIRED — Sign in to confirm you're not a bot", result)
    }

    @Test
    fun `ignores OK responses`() {
        val request = """{"videoId":"dQw4w9WgXcQ","context":{"client":{"clientName":"WEB_REMIX"}}}"""
        val response = """{"playabilityStatus":{"status":"OK"}}"""
        assertNull(PlayabilityLog.describe(request, response))
    }

    @Test
    fun `handles missing reason and missing client cleanly`() {
        val result = PlayabilityLog.describe("{}", """{"playabilityStatus":{"status":"UNPLAYABLE"}}""")
        assertEquals(null to "player ?: UNPLAYABLE", result)
    }
}
