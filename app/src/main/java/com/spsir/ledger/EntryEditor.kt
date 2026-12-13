package com.spsir.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp

val entryDraftSaver = listSaver<EntryDraft, String>(
    save = { listOf(it.id, it.kind, it.amount, it.currency, it.rmb, it.categoryId, it.eventId.orEmpty(), it.date, it.note) },
    restore = { EntryDraft(it[0], it[1], it[2], it[3], it[4], it[5], it[6].ifEmpty { null }, it[7], it[8]) },
)

// Release text focus before another window takes focus, so closing a picker
// cannot reopen the keyboard over the form's action buttons.
@Composable
fun rememberPrepareSelection(): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return { focus.clearFocus(force = true); keyboard?.hide() }
}

// Shared by the existing forms so cancel, outside taps and system back agree.
@Composable
fun rememberDiscardChanges(changed: Boolean, saving: Boolean, close: () -> Unit): () -> Unit {
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (confirming) AlertDialog(
        onDismissRequest = { if (!saving) confirming = false },
        title = { Text("放弃修改？") },
        text = { Text("未保存的内容将丢失。") },
        confirmButton = { TextButton(enabled = !saving, onClick = { confirming = false; close() }) { Text("放弃修改") } },
        dismissButton = { TextButton(enabled = !saving, onClick = { confirming = false }) { Text("继续编辑") } },
    )
    return { if (!saving) { if (changed) confirming = true else close() } }
}

@Composable
fun EntryEditor(initial: EntryDraft, editing: Boolean, state: LedgerState, dismiss: () -> Unit, save: (EntryDraft) -> Unit, delete: (String) -> Unit, openPublic: (EntryDraft) -> Unit) {
    val archived = state.events.find { it.id == initial.eventId }?.archived == true
    val canEdit = !state.saving && !archived
    val baseline by rememberSaveable(stateSaver = entryDraftSaver) { mutableStateOf(initial) }
    val id by rememberSaveable { mutableStateOf(initial.id) }
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    var amount by rememberSaveable { mutableStateOf(initial.amount) }
    var currency by rememberSaveable { mutableStateOf(initial.currency) }
    var rmb by rememberSaveable { mutableStateOf(initial.rmb) }
    var categoryId by rememberSaveable { mutableStateOf(initial.categoryId) }
    var eventId by rememberSaveable { mutableStateOf(initial.eventId) }
    var date by rememberSaveable { mutableStateOf(initial.date) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val category = state.categories.find { it.id == categoryId }
    var selectingCategory by rememberSaveable { mutableStateOf(false) }
    val recent = remember(state.rows, state.categories, state.hiddenCategories) { recentCategories(state) }
    val defaultCategory = recent.firstOrNull()?.id ?: visibleExpenseCategories(state).firstOrNull()?.id.orEmpty()

    val draft = EntryDraft(id, kind, amount, currency, rmb, categoryId, eventId, date, note)
    val requestClose = rememberDiscardChanges(draft != baseline, state.saving, dismiss)
    EditPage(if (editing) "编辑记录" else "记一笔", requestClose, canEdit, state.saving,
        error = state.error, save = { save(draft) }, saveText = if (editing) "保存" else if (kind == "income") "保存收入" else "保存支出") {
        val prepareSelection = rememberPrepareSelection()
        if (archived) Text("事件已归档，请先取消归档")
        LedgerTabs(listOf("支出", "收入"), if (kind == "expense") 0 else 1, canEdit) { index ->
            val key = if (index == 0) "expense" else "income"
            if (key != kind) {
                kind = key
                categoryId = if (key == "income") "income" else defaultCategory
                if (key == "income") eventId = null
            }
        }
        AmountFields(amount, currency, rmb, canEdit, false, !editing && amount.isEmpty(),
            { amount = it }, { currency = it }, { rmb = it })
        if (kind == "income") {
            ChoiceField("收入分类", category?.name ?: "请选择", state.categories.filter { it.kind == "income" }
                .map { it.id to it.name }, canEdit) { categoryId = it }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(if (recent.isEmpty()) "支出分类" else "常用分类", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(enabled = canEdit, onClick = { prepareSelection(); selectingCategory = true }) { Text("全部分类 ›") }
            }
            if (recent.isNotEmpty()) CommonCategories(recent, categoryId, canEdit) { categoryId = it }
            if (recent.none { it.id == categoryId }) {
                val parent = state.categories.find { it.id == category?.parentId }
                FieldRow("分类", if (category == null) "请选择" else "${parent?.name} / ${category.name}",
                    canEdit, Modifier.testTag("entry-category"), categoryId) { prepareSelection(); selectingCategory = true }
            }
        }
        LedgerDateField("记账日期", date, canEdit) { date = it }
        if (kind == "expense") {
            ChoiceField("关联事件", state.events.find { it.id == eventId }?.name ?: "无事件", listOf("" to "无事件") +
                state.events.filter { e -> !e.archived && (!editing || state.publicEvents.none { it.event.eventId == e.id }) }
                    .map { it.id to it.name }, canEdit) {
                if (state.publicEvents.any { b -> b.event.eventId == it }) openPublic(draft.copy(eventId = it))
                else eventId = it.ifEmpty { null }
            }
        }
        NoteField(note, canEdit) { note = it }
        if (editing && !archived) TextButton(enabled = canEdit, onClick = { confirmDelete = true }) {
            Text("删除这笔记录", color = MaterialTheme.colorScheme.error)
        }
    }
    if (selectingCategory) CategoryPicker(state, categoryId, if (editing) initial.categoryId else null,
        { selectingCategory = false }, { categoryId = it })
    if (confirmDelete) AlertDialog(
        onDismissRequest = { if (!state.saving) confirmDelete = false },
        title = { Text("删除这笔记录？") },
        text = { Text("删除后无法恢复。") },
        confirmButton = { TextButton(enabled = canEdit, onClick = { delete(id) }) { Text("确认删除") } },
        dismissButton = { TextButton(enabled = canEdit, onClick = { confirmDelete = false }) { Text("保留") } },
    )
}
