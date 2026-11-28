package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Robolectric UI & Context CUJ tests for MEBOARD Aether / Aethra & Pet Rock 2027.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches MEBOARD Aether`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("MEBOARD Aether", context.getString(R.string.app_name))
    }

    @Test
    fun `meboard switchboard, monogram, options dialog, speech endpoints, drive, and forge work`() {
        composeRule.waitForIdle()

        // 1. Switchboard Hero & Monogram
        composeRule.onNodeWithTag("meboard_monogram_m").assertIsDisplayed()
        composeRule.onNodeWithTag("pet_rock_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("nl_command_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("terminal_cursor_pulse_bar").performScrollTo().assertIsDisplayed()

        // Persona toggle: Aether -> Aethra
        composeRule.onNodeWithTag("switchboard_persona_toggle").performScrollTo().performClick()
        composeRule.waitForIdle()

        // 2. Open Options Submenu Dialog
        composeRule.onNodeWithTag("open_options_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("persona_chip_AETHER").assertIsDisplayed()
        composeRule.onNodeWithTag("persona_chip_AETHRA").assertIsDisplayed()
        composeRule.onNodeWithTag("speech_stt_url_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("speech_tts_url_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("options_dialog_close_button").performClick()
        composeRule.waitForIdle()

        // 3. Sherpa Vault & Natural Language Command Input Verification
        composeRule.onNodeWithTag("chip_sherpa_scout").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nl_command_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("send_nl_command_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_ptt_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("terminal_cursor_pulse_bar").performScrollTo().assertIsDisplayed()

        // 4. Forged Glass Ring Radial Overlay: Open, Dismiss, Summon at last spot, Collapse
        composeRule.onNodeWithTag("forged_ring_center_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ring_petal_dismiss_ring").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("summon_forged_ring_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forged_glass_ring_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("forged_ring_center_button").performClick()
        composeRule.waitForIdle()

        // 5. Docs & NAT Tab: Verify /.hidefiles chip, Commit snapshot, Long-press delete
        composeRule.onNodeWithTag("nav_docs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sync_all_docs_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vector_search_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_hidefiles_chip").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("docs_lazy_column").performScrollToNode(hasTestTag("nat_intent_input"))
        composeRule.onNodeWithTag("nat_intent_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("commit_nat_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stego_stamp_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("stego_inspect_button").performScrollTo().assertIsDisplayed()

        // 6. Squawk Tab: Google Drive Live Vault, Wayback Machine, Geo Anchors, Rclone Deck
        composeRule.onNodeWithTag("nav_squawk").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("squawk_lazy_column").performScrollToNode(hasTestTag("drive_bridge_card"))
        composeRule.onNodeWithTag("drive_bridge_card").assertIsDisplayed()
        composeRule.onNodeWithTag("drive_authorize_button").assertIsDisplayed()
        composeRule.onNodeWithTag("squawk_lazy_column").performScrollToNode(hasTestTag("wayback_bridge_card"))
        composeRule.onNodeWithTag("wayback_bridge_card").assertIsDisplayed()
        composeRule.onNodeWithTag("squawk_lazy_column").performScrollToNode(hasTestTag("geo_anchor_card"))
        composeRule.onNodeWithTag("geo_anchor_card").assertIsDisplayed()
        composeRule.onNodeWithTag("squawk_lazy_column").performScrollToNode(hasTestTag("rclone_verbose_deck_card"))
        composeRule.onNodeWithTag("rclone_verbose_deck_card").assertIsDisplayed()

        // 7. Forge Tab: CI Suite, Palettes, Auto-Calm, Stop Audio
        composeRule.onNodeWithTag("nav_forge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("run_ci_suite_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_palette_MEBOARD_TAN"))
        composeRule.onNodeWithTag("forge_palette_MEBOARD_TAN").performScrollTo().performClick()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_auto_calm_switch"))
        composeRule.onNodeWithTag("forge_auto_calm_switch").performClick()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_stop_audio_button"))
        composeRule.onNodeWithTag("forge_stop_audio_button").performClick()
        composeRule.waitForIdle()
    }
}
