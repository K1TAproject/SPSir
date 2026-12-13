package com.spsir.ledger

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.YearMonth

class PaperUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun sample(): LedgerState {
        val month = YearMonth.now()
        val day = month.atDay(13).toString()
        val members = listOf(EventMember("me", "trip", "我", true, 0),
            EventMember("lin", "trip", "林夏", false, 1), EventMember("yuan", "trip", "阿远", false, 2))
        fun shared(id: String, payer: String, amount: Long, category: String, note: String, date: String = day) =
            SharedExpense(PublicExpense(id, "trip", payer, amount, "CNY", amount, category, date, note, "e$id"),
                members.map { ExpenseMember(id, it.id) })
        val trip = PublicBundle(PublicEvent("trip"), members, listOf(
            shared("1", "lin", 18000, "food.dinner", "西湖边晚餐"),
            shared("2", "yuan", 9000, "transport.taxi", "西湖返程"),
            shared("3", "me", 72000, "stay.hotel", "湖畔民宿", month.atDay(12).toString())),
            listOf(EventTransfer("t", "trip", "lin", "me", 5000, day, "")))
        val categories = presetCategories()
        fun row(entry: LedgerEntry): LedgerRow {
            val category = categories.single { it.id == entry.categoryId }
            return LedgerRow(entry, category.name, categories.find { it.id == category.parentId }?.name,
                if (entry.eventId == null) null else "杭州周末")
        }
        fun personal(date: Int, category: String, amount: Long, note: String) =
            row(LedgerEntry(category, if (category.startsWith("income.")) "income" else "expense", amount,
                "CNY", amount, category, null, month.atDay(date).toString(), note))
        val rows = trip.expenses.map { row(trip.personalEntry(it, it.expense.entryId!!)!!) } + listOf(
            personal(13, "food.coffee", 1800, "燕麦拿铁"), personal(12, "transport.subway", 400, "龙翔桥"),
            personal(11, "food.lunch", 3450, "午餐"), personal(10, "stay.hotel", 90000, "出差住宿"),
            personal(9, "income.salary", 300000, "工资"))
        return LedgerState(loading = false, rows = rows.sortedByDescending { it.entry.occurredOn },
            categories = categories, events = listOf(LedgerEvent("trip", "杭州周末")), publicEvents = listOf(trip))
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        Thread.sleep(400)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val dir = File(instrumentation.targetContext.getExternalFilesDir(null), "paper").apply { mkdirs() }
        val image = requireNotNull(instrumentation.uiAutomation.takeScreenshot())
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }

    @Test fun personalShareAndSettlement() {
        val initial = sample()
        val trip = initial.publicEvents.single()
        val state = mutableStateOf(initial)
        val dark = mutableStateOf(false)
        val activity = compose.activity
        compose.setContent {
            val style = if (dark.value) SystemBarStyle.dark(0) else SystemBarStyle.light(0, android.graphics.Color.DKGRAY)
            SideEffect { activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style) }
            LedgerTheme(dark.value) {
                LedgerScreen(state.value, deleteTransfer = { event, id, done ->
                    check(event == "trip" && id == "t")
                    state.value = initial.copy(publicEvents = listOf(trip.copy(transfers = emptyList())))
                    done()
                })
            }
        }
        compose.onNodeWithTag("total-本月支出").assertTextContains("¥ 1286.50")
        capture("ledger")
        compose.runOnIdle { dark.value = true }
        capture("dark")
        compose.runOnIdle { dark.value = false }
        compose.onNodeWithText("事件", useUnmergedTree = true).performClick()
        compose.onNodeWithText("杭州周末").performClick()
        compose.onNodeWithText("¥ 330.00", useUnmergedTree = true).assertIsDisplayed()
        capture("event")
        compose.onNodeWithTag("public-expense-1").performScrollTo().performClick()
        compose.onNode(hasAnyAncestor(hasTestTag("personal-addition")) and hasText("¥ 60.00"), true).assertExists()
        if (activity.resources.configuration.screenHeightDp < 700) {
            compose.onNodeWithTag("participant-yuan").performScrollTo()
        }
        capture("split")
        fun toggle(id: String) = compose.onNodeWithTag("participant-$id").performScrollTo().performClick()
        toggle("yuan")
        compose.onNode(hasAnyAncestor(hasTestTag("personal-addition")) and hasText("¥ 90.00"), true).assertExists()
        toggle("me")
        compose.onNodeWithText("不计入我的流水").assertExists()
        toggle("lin")
        compose.onNodeWithTag("save-entry").assertIsNotEnabled()
        compose.onNodeWithText("全选").performScrollTo().performClick()
        if (activity.resources.configuration.screenHeightDp < 440) {
            compose.onNodeWithText("编辑公共开支").performScrollTo()
        }
        compose.onNodeWithContentDescription("取消").performClick()
        compose.onNodeWithTag("ledger-list").performScrollToIndex(0)
        compose.onNodeWithText("结算").performClick()
        compose.onNodeWithText("¥ 340.00").assertIsDisplayed()
        capture("settlement")
        compose.onNodeWithTag("ledger-list").performScrollToNode(hasTestTag("transfer-t"))
        compose.onNodeWithTag("transfer-t").performClick()
        compose.onNodeWithText("删除转账").performScrollTo().performClick()
        compose.onNodeWithText("确认删除").performClick()
        compose.onNodeWithTag("ledger-list").performScrollToIndex(0)
        compose.onNodeWithText("¥ 390.00").assertIsDisplayed()
        compose.onNode(hasAnyAncestor(hasTestTag("ledger-list")) and hasText("¥ 990.00")).assertExists()
        compose.onNodeWithText("¥ 330.00").assertExists()
        compose.runOnIdle { state.value = initial }
        compose.onNodeWithText("¥ 340.00").assertIsDisplayed()
    }

    @Test fun ordinaryExpenseUsesTheSelectedCategoryAndSavesOnce() {
        val state = sample()
        val saved = mutableListOf<EntryDraft>()
        compose.setContent {
            LedgerTheme { LedgerScreen(state, onSave = { draft, done -> saved.add(draft); done() }) }
        }
        compose.onNodeWithText("＋ 记一笔").performClick()
        compose.onNodeWithText("金额（人民币）").performTextReplacement("18")
        compose.onNode(hasText("咖啡") and isSelectable()).performScrollTo().performClick()
        capture("coffee")
        compose.onNodeWithTag("save-entry").performClick()
        compose.onNodeWithText("保存支出").assertDoesNotExist()
        compose.runOnIdle {
            val entry = saved.single()
            check(entry.amount == "18" && entry.categoryId == "food.coffee")
            check(entry.kind == "expense" && entry.currency == "CNY" && entry.eventId == null)
        }
    }

    @Test fun searchScopeAndStatisticsAnchorAreIndependent() {
        val state = mutableStateOf(sample())
        val activity = compose.activity
        compose.setContent {
            SideEffect {
                val style = SystemBarStyle.light(0, android.graphics.Color.DKGRAY)
                activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LedgerTheme { LedgerScreen(state.value, onScopeChange = { state.value = state.value.copy(statisticsScope = it) }) }
        }
        compose.onNodeWithContentDescription("搜索与筛选").performClick()
        compose.onNodeWithText("备注关键词").performTextReplacement("西湖")
        compose.onNodeWithText("查找").performClick()
        capture("search")
        compose.onNodeWithText("筛选结果 · 2 笔").assertIsDisplayed()
        compose.onNodeWithTag("total-筛选结果支出").assertTextContains("¥ 90.00")
        compose.onNodeWithTag("statistics-scope").performClick()
        compose.onNodeWithTag("scope-mode-exclude").performScrollTo().performClick()
        compose.onNodeWithTag("scope-event-trip").performScrollTo().performClick()
        compose.onNodeWithText("应用").performClick()
        compose.onNodeWithTag("total-筛选结果支出").assertTextContains("¥ 0.00").assertTextContains("计入统计 0 笔")
        capture("excluded")
        compose.onNodeWithTag("entry-e1").assertTextContains("− ¥ 60.00").assertTextContains("不计入统计")
        compose.onNodeWithTag("ledger-list").performScrollToNode(hasTestTag("entry-e2"))
        compose.onNodeWithTag("entry-e2").assertTextContains("− ¥ 30.00")
        compose.onNodeWithTag("ledger-list").performScrollToIndex(0)
        compose.onNodeWithTag("statistics-scope").performClick()
        compose.onNodeWithText("恢复全部").performScrollTo().performClick()
        compose.onNodeWithText("应用").performClick()
        compose.onNodeWithTag("total-筛选结果支出").assertTextContains("¥ 90.00")
        compose.onNodeWithText("统计").performClick()
        capture("statistics")
        compose.onNodeWithText("上一月").performClick()
        val lastMonth = YearMonth.now().minusMonths(1)
        compose.onNodeWithText("流水").performClick()
        compose.onNodeWithTag("total-筛选结果支出").assertTextContains("¥ 90.00")
        compose.onNodeWithText("统计").performClick()
        compose.onNodeWithTag("stat-range").assertTextContains(lastMonth.toString(), substring = true)
    }
}
