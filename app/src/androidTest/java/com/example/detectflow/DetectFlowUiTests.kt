package com.example.detectflow

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class DetectFlowUiTests {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun welcomeScreenNavigatesToPermissionsAndLibrary() {
        composeRule.onNodeWithText("Detect Flow").assertIsDisplayed()
        composeRule.onNodeWithText("Get Started").performClick()
        composeRule.onNodeWithText("My Scripts").assertIsDisplayed()
    }
}
