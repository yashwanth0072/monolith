package com.monolith.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonolithNavigationTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fiveBottomDestinationsNavigateToRealScreens() {
        rule.onNodeWithText("Home").assertIsDisplayed()
        rule.onNodeWithText("Goals").assertIsDisplayed()
        rule.onNodeWithText("Add").assertIsDisplayed()
        rule.onNodeWithText("Reports").assertIsDisplayed()
        rule.onNodeWithText("More").assertIsDisplayed()

        rule.onNodeWithText("Goals").performClick()
        rule.onNodeWithText("Your financial goals").assertIsDisplayed()
        rule.onNodeWithText("Set a goal").assertIsDisplayed()

        rule.onNodeWithText("Reports").performClick()
        rule.onNodeWithText("Your financial history").assertIsDisplayed()

        rule.onNodeWithText("More").performClick()
        rule.onNodeWithText("Personalise & manage").assertIsDisplayed()
        rule.onNodeWithText("Accounts & wallets").assertIsDisplayed()

        rule.onNodeWithContentDescription("Add transaction").performClick()
        rule.onNodeWithText("New entry").assertIsDisplayed()
        rule.onNodeWithText("Expense").assertIsDisplayed()
    }
}
