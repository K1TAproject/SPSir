package com.spsir.ledger

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun BackupTools(state: LedgerState, vm: LedgerViewModel) {
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { uri -> vm.exportBackup(uri) } }
    val exportSafety = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { uri -> vm.exportBackup(uri, true) } }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::inspectBackup) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column {
        FieldRow("备份与恢复", if (expanded) "收起" else "JSON", !state.saving) { expanded = !expanded }
        if (expanded) Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton("导出完整备份", !state.saving, Modifier.fillMaxWidth()) { export.launch("SPSir-${LocalDate.now()}.json") }
            FieldRow("选择备份恢复", "", !state.saving) { restore.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
            Text("覆盖前副本", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
            Text("仅保留最近一次副本，卸载后丢失。", style = MaterialTheme.typography.bodySmall)
            FieldRow("导出副本", "", !state.saving) { exportSafety.launch("SPSir-before-restore-${LocalDate.now()}.json") }
            FieldRow("恢复副本", "", !state.saving) { vm.inspectSafety() }
        }
        if (state.saving) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    state.backupPreview?.let { backup ->
        AlertDialog(onDismissRequest = vm::dismissBackup, title = { Text("确认覆盖账本？") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("备份时间：${backup.exportedAt}\n${backup.entries.size} 笔流水 · ${backup.events.size} 个事件\n${backup.hidden.size} 个隐藏分类")
                if (backup.publicEvents.isNotEmpty()) Text("${backup.publicEvents.size} 个公共事件 · ${backup.publicEvents.sumOf { it.expenses.size }} 笔公共开支 · ${backup.publicEvents.sumOf { it.transfers.size }} 笔转账")
                if (backup.events.any { it.archived }) Text("${backup.events.count { it.archived }} 个已归档事件")
                Text("将覆盖当前账本，不合并。覆盖前会保存副本。")
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            } },
            confirmButton = { Button(enabled = !state.saving, onClick = vm::restoreBackup) { Text(if (state.saving) "恢复中…" else "确认覆盖恢复") } },
            dismissButton = { TextButton(enabled = !state.saving, onClick = vm::dismissBackup) { Text("取消") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerDateField(label: String, value: String, enabled: Boolean = true, onChange: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val prepareSelection = rememberPrepareSelection()
    FieldRow(label, value.ifEmpty { "不限" }, enabled, Modifier.testTag("date-$label"), "calendar") {
        prepareSelection()
        open = true
    }
    if (open) {
        val date = runCatching { LocalDate.parse(value) }.getOrDefault(LocalDate.now())
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(), yearRange = 1..9999)
        DatePickerDialog(onDismissRequest = { open = false },
            confirmButton = { TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                onChange(Instant.ofEpochMilli(picker.selectedDateMillis!!).atOffset(ZoneOffset.UTC).toLocalDate().toString()); open = false
            }) { Text("确定日期") } },
            dismissButton = { Row {
                TextButton(onClick = { onChange(LocalDate.now().toString()); open = false }) { Text("今天") }
                TextButton(onClick = { open = false }) { Text("取消") }
            } },
        ) { DatePicker(picker, title = { Text(label, Modifier.padding(16.dp)) }) }
    }
}

@Composable
fun CategoryPicker(state: LedgerState, selected: String, original: String?, close: () -> Unit, choose: (String) -> Unit) {
    val available = visibleExpenseCategories(state).let { list -> list + state.categories.filter { it.id == original && it !in list } }
    var group by rememberSaveable { mutableStateOf(state.categories.find { it.id == selected }?.parentId ?: available.firstOrNull()?.parentId) }
    val groups = state.categories.filter { c -> c.parentId == null && available.any { it.parentId == c.id } }
    AlertDialog(onDismissRequest = close, title = { Text("选择支出分类") },
        text = {
            if (groups.isEmpty()) Text("暂无可用分类，请在工具中恢复显示。")
            else Row(Modifier.fillMaxWidth().heightIn(max = 400.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyColumn(Modifier.weight(1f)) { items(groups) { c ->
                    FilterChip(selected = group == c.id, onClick = { group = c.id }, label = { Text(c.name) })
                } }
                LazyColumn(Modifier.weight(1.3f)) { items(available.filter { it.parentId == group }) { c ->
                    FilterChip(selected = selected == c.id, onClick = { choose(c.id); close() }, label = { Text(c.name) }, modifier = Modifier.testTag("choose-${c.id}"))
                } }
            }
        }, confirmButton = { TextButton(onClick = close) { Text("完成") } },
    )
}

@Composable
fun CategoryManager(state: LedgerState, setHidden: (String, Boolean) -> Unit) {
    val groups = state.categories.filter { it.kind == "expense" && it.parentId == null }
    var group by rememberSaveable { mutableStateOf(groups.firstOrNull()?.id.orEmpty()) }
    Text("隐藏不影响历史记录。", style = MaterialTheme.typography.bodyMedium)
    ChoiceField("管理大类", groups.find { it.id == group }?.name ?: "选择分类", groups.map { it.id to it.name }) { group = it }
    state.categories.filter { it.id == group || (it.parentId == group && it.id !in legacyCategoryIds) }.forEach { c ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (c.id == group) "显示${c.name}" else c.name, modifier = Modifier.weight(1f).padding(top = 12.dp))
            Switch(checked = c.id !in state.hiddenCategories, enabled = !state.saving,
                onCheckedChange = { setHidden(c.id, !it) }, modifier = Modifier.testTag("visible-${c.id}"))
        }
    }
    if (group in state.hiddenCategories) Text("该大类已隐藏", style = MaterialTheme.typography.bodySmall)
}

@Composable
fun FilterDialog(initial: LedgerFilter, state: LedgerState, close: () -> Unit, apply: (LedgerFilter) -> Unit) {
    var query by rememberSaveable { mutableStateOf(initial.query) }
    var start by rememberSaveable { mutableStateOf(initial.start) }
    var end by rememberSaveable { mutableStateOf(initial.end) }
    var kind by rememberSaveable { mutableStateOf(initial.kind) }
    var category by rememberSaveable { mutableStateOf(initial.categoryId) }
    var event by rememberSaveable { mutableStateOf(initial.eventId) }
    var error by remember { mutableStateOf<String?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    EditPage("查找全部流水", close, true, false, saveText = "查找", error = error, save = {
        if (start.isNotEmpty() && end.isNotEmpty() && start > end) error = "起始日期不能晚于结束日期"
        else { apply(LedgerFilter(query, start, end, kind, category, event)); close() }
    }) {
        val prepare = rememberPrepareSelection()
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("备注关键词") }, singleLine = true)
        LedgerDateField("起始日期", start) { start = it; error = null }
        LedgerDateField("结束日期", end) { end = it; error = null }
        TextButton(onClick = { start = ""; end = ""; error = null }) { Text("不限日期") }
        val kinds = listOf("" to "全部", "expense" to "支出", "income" to "收入")
        ChoiceField("收支类型", kinds.first { it.first == kind }.second, kinds) { kind = it; category = "" }
        FieldRow("大类或细类", state.categories.find { it.id == category }?.name ?: "全部分类", true) {
            prepare(); picking = true
        }
        ChoiceField("事件", if (event == "none") "无事件" else state.events.find { it.id == event }?.name ?: "全部事件",
            listOf("" to "全部事件", "none" to "无事件") + state.events.map { it.id to it.name }) { event = it }
    }
    if (picking) {
        val categories = state.categories.filter { kind.isEmpty() || it.kind == kind }
        val selected = categories.find { it.id == category }
        var expanded by rememberSaveable { mutableStateOf(selected?.parentId ?: category) }
        fun choose(id: String) { category = id; picking = false }
        AlertDialog(onDismissRequest = { picking = false }, title = { Text("筛选分类") }, text = {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                item { TextButton({ choose("") }) { Text("全部分类") } }
                categories.filter { it.parentId == null }.forEach { group ->
                    val children = categories.filter { it.parentId == group.id }
                    item {
                        if (children.isEmpty()) TextButton({ choose(group.id) }) { Text(group.name) }
                        else FieldRow(group.name, if (expanded == group.id) "收起" else "", true, icon = group.id) {
                            expanded = if (expanded == group.id) "" else group.id
                        }
                    }
                    if (expanded == group.id && children.isNotEmpty()) {
                        item { TextButton({ choose(group.id) }) { Text("全部${group.name}") } }
                        items(children) { child -> TextButton({ choose(child.id) }) { Text(child.name) } }
                    }
                }
            }
        }, confirmButton = { TextButton({ picking = false }) { Text("取消") } })
    }
}
