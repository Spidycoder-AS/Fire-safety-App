package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BundledChapterCatalog
import com.example.data.remote.AuthenticatedMediaLoader
import com.example.data.remote.PlayableVideoSource
import com.example.ui.components.VideoPlaybackGuard
import com.example.ui.components.VideoPlayerComponent
import com.example.ui.theme.FireSafetyTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VideoPlayerComponentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AuthenticatedMediaLoader.resetForTests()
        AuthenticatedMediaLoader.setApplicationContext(context)
    }

    @After
    fun tearDown() {
        AuthenticatedMediaLoader.resetForTests()
    }

    @Test
    fun `VideoPlaybackGuard blocks all YouTube domains and allows local bundled and HTTPS streams`() {
        assertFalse(VideoPlaybackGuard.isAllowedPlayableUri("https://www.youtube.com/watch?v=IQc-jfA0JyI"))
        assertFalse(VideoPlaybackGuard.isAllowedPlayableUri("https://youtu.be/IQc-jfA0JyI"))
        assertFalse(VideoPlaybackGuard.isAllowedPlayableUri("https://www.youtube-nocookie.com/embed/IQc-jfA0JyI"))
        assertFalse(VideoPlaybackGuard.isAllowedPlayableUri("javascript:alert(1)"))

        assertTrue(VideoPlaybackGuard.isAllowedPlayableUri("android.resource://${context.packageName}/2131886080"))
        assertTrue(VideoPlaybackGuard.isAllowedPlayableUri("file:///data/user/0/app/cache/topic1.mp4"))
        assertTrue(VideoPlaybackGuard.isAllowedPlayableUri("https://cdn.example.org/videos/topic1.mp4"))
        assertTrue(VideoPlaybackGuard.isAllowedPlayableUri("http://127.0.0.1:8080/r2/topic1.mp4"))

        assertFalse(
            VideoPlaybackGuard.hasPlayableVideoSource(
                storagePath = null,
                externalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI"
            )
        )
        assertTrue(
            VideoPlaybackGuard.hasPlayableVideoSource(
                storagePath = BundledChapterCatalog.BUNDLED_TOPIC_1_VIDEO_PATH,
                externalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI"
            )
        )
    }

    @Test
    fun `VideoPlayerComponent refuses standalone YouTube URL and never mounts ExoPlayer surface`() {
        var resolverCalls = 0
        composeRule.setContent {
            FireSafetyTheme {
                VideoPlayerComponent(
                    lessonId = "lesson_yt_only",
                    durationLabel = "10 min",
                    fallbackDurationMinutes = 10,
                    videoStoragePath = null,
                    videoExternalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI",
                    sourceResolver = { _, _, _, _ ->
                        resolverCalls++
                        Result.success(PlayableVideoSource(Uri.parse("https://www.youtube.com/watch?v=IQc-jfA0JyI")))
                    }
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals(0, resolverCalls)
        composeRule.onNodeWithTag("lesson_video_slot").assertIsDisplayed()
        composeRule.onNodeWithText("Video Pending Upload • 10 min").assertIsDisplayed()
        composeRule.onNodeWithTag("exoplayer_surface_view").assertDoesNotExist()
    }

    @Test
    fun `VideoPlayerComponent blocks resolved YouTube URI returned by resolver and renders safe error state`() {
        composeRule.setContent {
            FireSafetyTheme {
                VideoPlayerComponent(
                    lessonId = "lesson_blocked_resolved_yt",
                    durationLabel = "10 min",
                    fallbackDurationMinutes = 10,
                    videoStoragePath = "courses/course_1/videos/topic1.mp4",
                    videoExternalUrl = null,
                    isOnlineProvider = { true },
                    sourceResolver = { _, _, _, _ ->
                        Result.success(
                            PlayableVideoSource(
                                uri = Uri.parse("https://www.youtube.com/watch?v=IQc-jfA0JyI"),
                                isExternalUrl = true
                            )
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_error_state").assertIsDisplayed()
        composeRule.onNodeWithTag("exoplayer_surface_view").assertDoesNotExist()
    }

    @Test
    fun `VideoPlayerComponent mounts ExoPlayer controls for bundled Guest video`() {
        AuthenticatedMediaLoader.setGuestMode(true)
        var resolvedSource: PlayableVideoSource? = null

        composeRule.setContent {
            FireSafetyTheme {
                VideoPlayerComponent(
                    lessonId = "lesson_guest_bundled",
                    durationLabel = "12 min",
                    fallbackDurationMinutes = 12,
                    videoStoragePath = BundledChapterCatalog.BUNDLED_TOPIC_1_VIDEO_PATH,
                    videoExternalUrl = "https://www.youtube.com/watch?v=IQc-jfA0JyI",
                    sourceResolver = { path, external, forceRefresh, ctx ->
                        AuthenticatedMediaLoader.resolvePlayableVideoSource(
                            storagePath = path,
                            externalUrl = external,
                            forceRefresh = forceRefresh,
                            context = ctx
                        ).also { res ->
                            resolvedSource = res.getOrNull()
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue(resolvedSource?.uri?.scheme == "android.resource")
        composeRule.onNodeWithTag("lesson_video_slot").assertIsDisplayed()
        composeRule.onNodeWithTag("video_controls_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("video_play_pause_button").assertIsDisplayed()
        composeRule.onNodeWithTag("video_rewind_button").assertIsDisplayed()
        composeRule.onNodeWithTag("video_forward_button").assertIsDisplayed()
        composeRule.onNodeWithTag("video_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("video_time_readout").assertIsDisplayed()
        composeRule.onNodeWithTag("video_speed_button").assertIsDisplayed()
        composeRule.onNodeWithText("1x").assertIsDisplayed()
        composeRule.onNodeWithTag("video_speed_button").performClick()
        composeRule.onNodeWithText("1.25x").assertIsDisplayed()
    }

    @Test
    fun `VideoPlayerComponent mounts ExoPlayer with authenticated HTTPS headers for signed-in student stream`() {
        AuthenticatedMediaLoader.setGuestMode(false)
        var resolvedSource: PlayableVideoSource? = null

        composeRule.setContent {
            FireSafetyTheme {
                VideoPlayerComponent(
                    lessonId = "lesson_auth_stream",
                    durationLabel = "14 min",
                    fallbackDurationMinutes = 14,
                    videoStoragePath = "courses/course_1/videos/topic2.mp4",
                    videoExternalUrl = null,
                    isOnlineProvider = { true },
                    sourceResolver = { _, _, _, _ ->
                        val source = PlayableVideoSource(
                            uri = Uri.parse("https://firebasestorage.googleapis.com/v0/b/demo/o/topic2.mp4?alt=media"),
                            headers = mapOf("Authorization" to "Firebase test-id-token"),
                            isExternalUrl = false
                        )
                        resolvedSource = source
                        Result.success(source)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        assertEquals("https", resolvedSource?.uri?.scheme)
        assertEquals("Firebase test-id-token", resolvedSource?.headers?.get("Authorization"))
        composeRule.onNodeWithTag("lesson_video_slot").assertIsDisplayed()
        composeRule.onNodeWithTag("exoplayer_surface_view").assertExists()
        composeRule.onNodeWithTag("video_controls_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("video_play_pause_button").assertIsDisplayed()
    }
}
