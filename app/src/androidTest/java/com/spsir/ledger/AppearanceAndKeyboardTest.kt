package com.spsir.ledger

import android.content.Context
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

class AppearanceAndKeyboardTest {
    @get:Rule val compose = createComposeRule()
    private var hardwareKeyboardSetting = "0"
    @Before fun showSoftwareKeyboard() {
        hardwareKeyboardSetting = shell("settings get secure show_ime_with_hard_keyboard").trim()
        shell("settings put secure show_ime_with_hard_keyboard 1")
    }
    @After fun restoreKeyboardSetting() {
        if (hardwareKeyboardSetting == "null") shell("settings delete secure show_ime_with_hard_keyboard")
        else shell("settings put secure show_ime_with_hard_keyboard $hardwareKeyboardSetting")
    }
    private val state = LedgerState(loading = false, categories = presetCategories(),
        events = listOf(LedgerEvent("trip", "北欧旅行")),
        rows = listOf(LedgerRow(LedgerEntry("lunch", "expense", 2500, "CNY", 2500,
            "food.lunch", null, LocalDate.now().toString(), "午餐"), "午餐", "饮食", null)))

    @Test fun lightEditorKeepsSaveAvailableAfterKeyboardAndPickers() = editor(false)
    @Test fun darkEditorKeepsSaveAvailableAfterKeyboardAndPickers() = editor(true)

    private fun editor(dark: Boolean) {
        var saved: EntryDraft? = null
        compose.setContent { LedgerTheme(dark) {
            EntryEditor(EntryDraft(categoryId = "food.breakfast"), false, state, {}, { saved = it }, {}, {})
        } }
        val amount = compose.onNodeWithText("金额（人民币）")
        amount.performClick().performTextInput("25")
        awaitKeyboard(true)
        capture(if (dark) "05-dark-keyboard" else "01-light-keyboard")
        compose.onNodeWithText("分类：饮食 / 早餐").performScrollTo().performClick()
        compose.onNodeWithTag("choose-food.lunch").performClick()
        awaitKeyboard(false)
        amount.assertIsNotFocused()
        compose.onNodeWithText("保存", substring = false).assertIsDisplayed()
        amount.performScrollTo().performClick()
        awaitKeyboard(true)
        compose.onNodeWithTag("date-记账日期").performScrollTo().performClick()
        capture(if (dark) "06-dark-calendar" else "02-light-calendar")
        compose.onNodeWithText("确定日期").performClick()
        awaitKeyboard(false)
        amount.assertIsNotFocused()
        compose.onNodeWithText("保存", substring = false).assertIsDisplayed()
        amount.performScrollTo().performClick()
        awaitKeyboard(true)
        compose.onNodeWithText("CNY · 人民币").performScrollTo().performClick()
        compose.onAllNodesWithText("CNY · 人民币").onLast().performClick()
        awaitKeyboard(false)
        amount.assertIsNotFocused()
        capture(if (dark) "07-dark-editor-return" else "03-light-editor-return")
        compose.onNodeWithText("保存", substring = false).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("25", saved!!.amount); assertEquals("food.lunch", saved!!.categoryId) }
    }

    @Test fun appearanceSwitchPersistsAndMainPagesStayAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("appearance-test", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        var generation by mutableIntStateOf(0)
        var background = 1f
        compose.setContent { key(generation) {
            var dark by rememberDarkAppearance(preferences)
            LedgerTheme(dark) {
                background = MaterialTheme.colorScheme.background.luminance()
                LedgerScreen(state, backupTools = { AppearanceSettings(dark) { dark = it } })
            }
        } }
        compose.onNodeWithText("工具", substring = false).performClick()
        compose.onNodeWithTag("dark-theme").assertIsOff().performClick().assertIsOn()
        compose.runOnIdle { assertTrue(background < 0.01f); assertTrue(preferences.getBoolean("dark", false)); generation++ }
        compose.onNodeWithText("工具", substring = false).performClick()
        compose.onNodeWithTag("dark-theme").assertIsOn()
        capture("08-dark-settings")
        compose.onNodeWithText("返回", substring = false).performClick()
        capture("09-dark-ledger")
        compose.onNodeWithText("事件", substring = false).performClick()
        compose.onNodeWithText("北欧旅行", substring = false).assertIsDisplayed()
        capture("10-dark-events")
        compose.onNodeWithText("统计", substring = false).performClick()
        compose.onNodeWithTag("stat-expense").performScrollTo().assertTextContains("¥ 25.00")
        capture("11-dark-statistics")
        compose.onNodeWithText("工具", substring = false).performClick()
        compose.onNodeWithTag("dark-theme").performScrollTo().performClick().assertIsOff()
        compose.runOnIdle { assertTrue(background > 0.8f); assertFalse(preferences.getBoolean("dark", true)) }
        preferences.edit().clear().commit()
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val instrument = InstrumentationRegistry.getInstrumentation()
        val directory = File(instrument.targetContext.getExternalFilesDir(null), "v048").apply { mkdirs() }
        val bitmap = requireNotNull(instrument.uiAutomation.takeScreenshot())
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun awaitKeyboard(shown: Boolean) {
        compose.waitUntil(10_000) {
            val state = shell("dumpsys input_method")
            state.contains("mInputShown=$shown") && (!shown || state.contains("mIsInputViewShown=true"))
        }
        // IME window animations run outside Compose's test clock.
        Thread.sleep(700)
    }

    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(output).bufferedReader().use { it.readText() }
    }
}
