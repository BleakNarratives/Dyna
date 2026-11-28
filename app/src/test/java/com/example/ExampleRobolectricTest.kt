package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Automated Robolectric UI & Context CUJ tests for Dyna & Pet Rock 2027.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name matches Dyna Pet Rock`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Dyna Pet Rock", context.getString(R.string.app_name))
    }

    @Test
    fun `pet rock switchboard, sherpa vault, draft share, long-press delete, and forge controls work`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pet_rock_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("nl_command_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("terminal_cursor_pulse_bar").performScrollTo().assertIsDisplayed()

        // Tap Sherpa Vault directly (no simulator SAF popup) & test Draft Message Share button
        composeRule.onNodeWithTag("chip_sherpa_scout").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nl_command_input").performScrollTo().performTextInput("draft a reply running late")
        composeRule.onNodeWithTag("send_nl_command_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onNodeWithTag("switchboard_lazy_column").performScrollToIndex(4)
            composeRule.onAllNodesWithTag("ai_response_card").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("ai_response_card").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_response_share_button").assertIsDisplayed()

        // Open Forged Glass Ring radial menu, dismiss, recall at last spot, and collapse cleanly
        composeRule.onNodeWithTag("forged_ring_center_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ring_petal_dismiss_ring").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("summon_forged_ring_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("forged_glass_ring_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("forged_ring_center_button").performClick()
        composeRule.waitForIdle()

        // Tap Docs tab, commit a NAT snapshot, long-press it to open Copy/Share/Delete menu, and delete it
        composeRule.onNodeWithTag("nav_docs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sync_all_docs_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vector_search_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("docs_lazy_column").performScrollToNode(hasTestTag("nat_intent_input"))
        composeRule.onNodeWithTag("nat_intent_input").performScrollTo().performTextInput("Temp Robolectric Snap")
        composeRule.onNodeWithTag("commit_nat_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            runCatching {
                composeRule.onNodeWithTag("docs_lazy_column").performScrollToNode(hasText("Temp Robolectric Snap"))
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Temp Robolectric Snap").performTouchInput { longClick() }
        composeRule.waitUntil(timeoutMillis = 3000L) {
            composeRule.onAllNodesWithTag("block_action_delete").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("block_action_copy").assertExists()
        composeRule.onNodeWithTag("block_action_share").assertExists()
        composeRule.onNodeWithTag("block_action_delete").performClick()
        composeRule.waitUntil(timeoutMillis = 5000L) {
            composeRule.onAllNodesWithText("Temp Robolectric Snap").fetchSemanticsNodes().isEmpty()
        }

        // Tap Forge tab, verify CI suite, switch palette, toggle Auto-Calm, and test Stop Audio
        composeRule.onNodeWithTag("nav_forge").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("run_ci_suite_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_palette_WORKSITE_TIMBER"))
        composeRule.onNodeWithTag("forge_palette_WORKSITE_TIMBER").performScrollTo().performClick()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_auto_calm_switch"))
        composeRule.onNodeWithTag("forge_auto_calm_switch").performClick()
        composeRule.onNodeWithTag("forge_lazy_column").performScrollToNode(hasTestTag("forge_stop_audio_button"))
        composeRule.onNodeWithTag("forge_stop_audio_button").performClick()
        composeRule.waitForIdle()
    }
}
