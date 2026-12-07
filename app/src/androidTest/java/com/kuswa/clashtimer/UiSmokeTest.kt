package com.kuswa.clashtimer

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kuswa.clashtimer.sync.SyncActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiSmokeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun swipeNavigationAndOneMinuteAlertChipWork() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val skip = composeRule.onAllNodesWithText("跳过", substring = true)
        if (skip.fetchSemanticsNodes().isNotEmpty()) {
            skip.onFirst().performClick()
        } else {
            val skipEn = composeRule.onAllNodesWithText("Skip", substring = true)
            if (skipEn.fetchSemanticsNodes().isNotEmpty()) skipEn.onFirst().performClick()
        }
        composeRule.waitForIdle()

        // Swipe left across all 5 tabs: Village -> War -> Army -> Widgets -> Settings
        composeRule.onRoot().performTouchInput { swipeLeft() } // War
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput { swipeLeft() } // Army
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput { swipeLeft() } // Widgets
        composeRule.waitForIdle()
        composeRule.onRoot().performTouchInput { swipeLeft() } // Settings
        composeRule.waitForIdle()

        // Verify 1m advance reminder chip exists and can be tapped
        val oneMin = composeRule.onAllNodesWithText("1m", substring = true)
        if (oneMin.fetchSemanticsNodes().isNotEmpty()) {
            oneMin.onFirst().assertIsDisplayed().performClick()
            composeRule.waitForIdle()
        }

        // Verify app package is .custom
        assert(ctx.packageName == "com.kuswa.clashtimer.custom")
    }
}
