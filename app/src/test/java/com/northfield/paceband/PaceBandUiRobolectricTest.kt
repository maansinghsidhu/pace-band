package com.northfield.paceband

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaceBandUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun coldStart_rendersSplitCurveAndSplitsWithoutLoginWall() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("split_curve_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("split_curve_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_finish_time_text").assertIsDisplayed()
        composeRule.onNodeWithTag("splits_ledger_list").assertIsDisplayed()
    }

    @Test
    fun vdotPane_computesZonesAndTogglesUnit() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("pane_tab_vdot").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("pane_tab_vdot").performClick()
        composeRule.onNodeWithTag("vdot_dist_five_k").performClick()
        composeRule.onNodeWithTag("vdot_minutes_input").performTextReplacement("20")
        composeRule.onNodeWithTag("vdot_seconds_input").performTextReplacement("00")
        composeRule.onNodeWithTag("vdot_calculate_button").performClick()
        composeRule.onNodeWithTag("vdot_score_text").assertIsDisplayed()

        composeRule.onNodeWithTag("unit_toggle_button").performClick()
        composeRule.onNodeWithTag("vdot_zones_list").assertIsDisplayed()
    }

    @Test
    fun proPreviewSwitch_unlocksAiCourseScannerAndWristBandPrint() {
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("tier_badge_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("tier_badge_button").performClick()
        composeRule.onNodeWithTag("pro_preview_switch").performClick()
        composeRule.onNodeWithTag("pane_tab_ai").performClick()
        composeRule.onNodeWithTag("ai_analyze_sample_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("ai_apply_plan_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("ai_apply_plan_button").assertIsDisplayed()
    }
}
