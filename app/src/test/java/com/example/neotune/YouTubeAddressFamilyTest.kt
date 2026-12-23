package com.example.neotune

import com.example.neotune.data.YouTubeAddressFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.InetAddress

class YouTubeAddressFamilyTest {

    private var saved: String? = null

    @Before
    fun setUp() {
        YouTubeAddressFamily.reset()
        saved = null
        YouTubeAddressFamily.install(object : YouTubeAddressFamily.Store {
            override fun read(): String? = saved
            override fun write(value: String) {
                saved = value
            }
        })
        YouTubeAddressFamily.networkKey = { "wifi-home-123" }
    }

    @Test
    fun `identifies youtube hosts accurately`() {
        assertTrue(YouTubeAddressFamily.isYouTubeHost("rr1---sn-abcd.googlevideo.com"))
        assertTrue(YouTubeAddressFamily.isYouTubeHost("music.youtube.com"))
        assertTrue(YouTubeAddressFamily.isYouTubeHost("youtubei.googleapis.com"))
        assertFalse(YouTubeAddressFamily.isYouTubeHost("api.github.com"))
        assertFalse(YouTubeAddressFamily.isYouTubeHost("notyoutube.com"))
    }

    @Test
    fun `pins and persists IPv4 when trial succeeds and cools down when it fails`() {
        val v4 = InetAddress.getByName("142.250.1.1")
        val v6 = InetAddress.getByName("2607:f8b0:4005:805::200e")

        assertEquals(listOf(v6, v4), YouTubeAddressFamily.addressesFor("music.youtube.com", listOf(v6, v4)))

        val trialKey = YouTubeAddressFamily.beginTrial()
        assertNotNull(trialKey)
        assertTrue(YouTubeAddressFamily.ipv4Only())
        assertEquals(listOf(v4), YouTubeAddressFamily.addressesFor("music.youtube.com", listOf(v6, v4)))
        assertEquals(listOf(v6, v4), YouTubeAddressFamily.addressesFor("api.github.com", listOf(v6, v4)))

        YouTubeAddressFamily.endTrial(trialKey!!, played = true)
        assertEquals("wifi-home-123", saved)

        // Switching networks starts unpinned; failing a trial cools down that network.
        YouTubeAddressFamily.networkKey = { "cell-other-456" }
        assertFalse(YouTubeAddressFamily.ipv4Only())
        val cellTrial = YouTubeAddressFamily.beginTrial()
        assertNotNull(cellTrial)
        YouTubeAddressFamily.endTrial(cellTrial!!, played = false)
        assertFalse(YouTubeAddressFamily.ipv4Only())
        assertNull(YouTubeAddressFamily.beginTrial())
    }
}
