package com.railtrace.mailimporter

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun showsAccountAndPrivacyEntryPoints() {
        composeRule.onNodeWithText("铁路邮件导入器").assertIsDisplayed()
        composeRule.onNodeWithText("添加邮箱").assertIsDisplayed()
        composeRule.onNodeWithText("诊断日志").assertDoesNotExist()
    }

    @Test
    fun navigatesBetweenImportStepsAndOpensAccountSheet() {
        composeRule.onNode(hasText("审核行程") and hasClickAction()).performClick()
        composeRule.onNodeWithText("暂无行程").assertIsDisplayed()

        composeRule.onNode(hasText("导出 XML") and hasClickAction()).performClick()
        composeRule.onNodeWithText("生成 XML").assertIsNotEnabled()

        composeRule.onNode(hasText("邮箱扫描") and hasClickAction()).performClick()
        composeRule.onNodeWithText("添加邮箱").performClick()
        composeRule.onNodeWithText("Gmail").performClick()
        composeRule.onNodeWithText("Google 应用专用密码").assertExists()
        composeRule.onNodeWithText("取消").performClick()
        composeRule.onNodeWithText("Google 应用专用密码").assertDoesNotExist()
    }
}
