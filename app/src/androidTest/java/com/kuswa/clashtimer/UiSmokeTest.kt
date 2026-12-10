package com.kuswa.clashtimer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomDockNavigationAndHorizontalSwipeDisabled() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val skipText = ctx.getString(R.string.btn_skip)
        val skipNodes = composeRule.onAllNodesWithText(skipText, substring = true)
        if (skipNodes.fetchSemanticsNodes().isNotEmpty()) {
            skipNodes.onFirst().performClick()
        }
        composeRule.waitForIdle()

        // Horizontal swipe must NOT switch away from Village tab
        composeRule.onRoot().performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val warSubLive = composeRule.onAllNodesWithText(ctx.getString(R.string.war_sub_live))
        assert(warSubLive.fetchSemanticsNodes().isEmpty())

        // Switch via bottom dock buttons across all 5 tabs: War -> Army -> Tactics -> Settings
        composeRule.onAllNodesWithText(ctx.getString(R.string.nav_war)).onFirst().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(ctx.getString(R.string.nav_army)).onFirst().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(ctx.getString(R.string.nav_library)).onFirst().performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodesWithText(ctx.getString(R.string.nav_settings)).onFirst().performClick()
        composeRule.waitForIdle()

        val oneMin = composeRule.onAllNodesWithText("1m", substring = true)
        if (oneMin.fetchSemanticsNodes().isNotEmpty()) {
            oneMin.onFirst().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
        }

        assert(ctx.packageName == "com.kuswa.clashtimer.custom")
    }
}
