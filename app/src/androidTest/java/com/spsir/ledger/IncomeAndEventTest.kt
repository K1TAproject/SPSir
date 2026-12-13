package com.spsir.ledger

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.util.UUID

class IncomeAndEventTest {
    @get:Rule val compose = createComposeRule()

    @Test fun incomeCategorySurvivesFormRestorationAndSave() {
        var saved: EntryDraft? = null
        val restore = StateRestorationTester(compose)
        restore.setContent { LedgerTheme { EntryEditor(EntryDraft(kind = "income", categoryId = "income", amount = "100"),
            false, LedgerState(loading = false, categories = presetCategories()), {}, { saved = it }, {}, {}) } }
        compose.onAllNodesWithText("收入", substring = false).onLast().performScrollTo().performClick()
        compose.onNodeWithText("家教费", substring = false).performClick()
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("家教费").assertExists()
        compose.onNodeWithTag("save-entry").performClick()
        compose.runOnIdle { assertEquals("income.tutoring", saved!!.categoryId) }
    }

    @Test fun incomeBackupAndOldPresetUpgradeKeepHistoricalRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "income-test-${UUID.randomUUID()}"
        val db = LedgerDatabase.open(context, name)
        try {
            val old = presetCategories().filterNot { it.id.startsWith("income.") }
            db.dao().seed(old)
            val repo = LedgerRepository(db.dao())
            repo.save(EntryDraft(id = "old", kind = "income", categoryId = "income", amount = "50"))
            db.dao().seed(presetCategories())
            repo.save(EntryDraft(id = "new", kind = "income", categoryId = "income.cashback", amount = "12.50"))
            assertEquals("income", db.dao().entry("old")!!.categoryId)
            assertEquals("income.cashback", db.dao().entry("new")!!.categoryId)
            val data = LedgerBackup("2026-10-11T00:00:00Z", presetCategories(), emptyList(),
                listOf(db.dao().entry("old")!!, db.dao().entry("new")!!), emptyList())
            assertEquals(data, BackupJson.decode(BackupJson.encode(data)))
            val legacy = data.copy(categories = old, entries = data.entries.take(1))
            for (version in 1..3) {
                val json = JSONObject(BackupJson.encode(legacy)).put("version", version)
                assertEquals(legacy, BackupJson.decode(json.toString()))
            }
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun newTransportAndRefundCategoriesAreSelectable() {
        var saved: EntryDraft? = null
        compose.setContent { LedgerTheme(dark = true) { EntryEditor(EntryDraft(categoryId = "transport.bus", amount = "30"),
            false, LedgerState(loading = false, categories = presetCategories()), {}, { saved = it }, {}, {}) } }
        compose.onNodeWithText("交通 / 公车").performScrollTo().performClick()
        compose.onNodeWithTag("choose-transport.airport_bus").performScrollTo().performClick()
        compose.onNodeWithTag("save-entry").performClick()
        compose.runOnIdle { assertEquals("transport.airport_bus", saved!!.categoryId) }
        compose.onNodeWithText("交通 / 机场巴士").performScrollTo().performClick()
        compose.onNodeWithTag("choose-transport.shared_ebike").performScrollTo().performClick()
        compose.onNodeWithTag("save-entry").performClick()
        compose.runOnIdle { assertEquals("transport.shared_ebike", saved!!.categoryId) }
        compose.onNodeWithText("收入", substring = false).performScrollTo().performClick()
        compose.onAllNodesWithText("收入", substring = false).onLast().performScrollTo().performClick()
        compose.onNodeWithText("退款", substring = false).performScrollTo().performClick()
        compose.onNodeWithTag("save-entry").performClick()
        compose.runOnIdle { assertEquals("income.refund", saved!!.categoryId); assertEquals("income", saved!!.kind) }
    }

    @Test fun newPresetsKeepOldEntriesAndRoundTripInBackup() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "presets-049-${UUID.randomUUID()}"
        val db = LedgerDatabase.open(context, name)
        val added = setOf("transport.airport_bus", "transport.shared_ebike", "income.refund")
        try {
            db.dao().seed(presetCategories().filterNot { it.id in added })
            val repo = LedgerRepository(db.dao())
            repo.save(EntryDraft(id = "old", categoryId = "transport.bus", amount = "2"))
            val old = db.dao().entry("old")!!
            db.dao().seed(presetCategories())
            db.dao().seed(presetCategories())
            assertEquals(old, db.dao().entry("old"))
            added.forEach { id -> repo.save(EntryDraft(id = id, kind = if (id.startsWith("income")) "income" else "expense", categoryId = id, amount = "10")) }
            val entries = listOf(old) + added.map { db.dao().entry(it)!! }
            assertEquals(2200L, entries.filter { it.kind == "expense" }.sumOf { it.rmbMinor })
            assertEquals(1000L, entries.filter { it.kind == "income" }.sumOf { it.rmbMinor })
            val data = LedgerBackup("2026-11-26T00:00:00Z", presetCategories(), emptyList(), entries, emptyList())
            assertEquals(data, BackupJson.decode(BackupJson.encode(data)))
        } finally { db.close(); context.deleteDatabase(name) }
    }

}
