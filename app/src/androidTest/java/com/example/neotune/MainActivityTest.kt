package com.example.neotune

import android.content.ComponentName
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.neotune.playback.PlaybackService
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun libraryTabOpensAndReturnsFromDownloads() {
        compose.onNodeWithText("Library").performClick()
        compose.onNodeWithText("Downloads").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("New playlist").assertIsDisplayed()
    }

    @Test
    fun searchTabFocusesTheFieldAndClearKeepsItReadyForInput() {
        compose.onNodeWithContentDescription("Search").performClick()
        val field = compose.onNode(hasSetTextAction())
        field.assertIsFocused().performTextInput("cello")
        compose.onNodeWithContentDescription("Clear").performClick()
        field.assertIsFocused()
        compose.onNodeWithContentDescription("Clear").assertDoesNotExist()
    }

    @Test
    fun appControllerCanSetAndPlayMusic() {
        val context = compose.activity.applicationContext
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = compose.runOnUiThread { MediaController.Builder(context, token).buildAsync() }
        try {
            val controller = future.get(10, TimeUnit.SECONDS)
            compose.runOnUiThread {
                assertTrue(controller.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS))
                assertTrue(controller.isCommandAvailable(Player.COMMAND_PREPARE))
                assertTrue(controller.isCommandAvailable(Player.COMMAND_PLAY_PAUSE))
            }
        } finally {
            compose.runOnUiThread { MediaController.releaseFuture(future) }
        }
    }
}
