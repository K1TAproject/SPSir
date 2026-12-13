package com.spsir.ledger

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

fun LazyListScope.publicEventContent(bundle: PublicBundle, balances: List<MemberBalance>, state: LedgerState, settlement: Boolean,
    selectTab: (Boolean) -> Unit, members: () -> Unit, transfer: (EventTransfer?, Settlement?) -> Unit, edit: (SharedExpense) -> Unit) {
    val archived = state.events.find { it.id == bundle.event.eventId }?.archived == true
    val total = balances.fold(0L) { sum, b -> Math.addExact(sum, b.paid) }
    val self = balances.single { it.member.isSelf }
    val people = bundle.members.associateBy { it.id }
    item {
        Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("事件总额" to total, "我的支出" to self.share).forEach { (label, amount) ->
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.bodySmall)
                    Text("¥ ${Money.format(amount)}", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        LedgerTabs(listOf("开支", "结算", "成员（${bundle.members.size}）"), if (settlement) 1 else 0) {
            if (it == 2) members() else selectTab(it == 1)
        }
    }
    if (settlement) {
        val suggestions = settlements(balances)
        item {
            Spacer(Modifier.height(16.dp))
            if (self.balance != 0L) {
                Text(if (self.balance > 0) "我还应收" else "我还应付", style = MaterialTheme.typography.titleMedium)
                Text("¥ ${Money.format(kotlin.math.abs(self.balance))}", color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.headlineLarge)
            } else Text(if (suggestions.isEmpty()) bundle.settlementStatus() else "我已结清 · 其他成员待结算",
                style = MaterialTheme.typography.titleLarge)
            Text("转账建议", Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium)
        }
        if (suggestions.isEmpty()) item { Text("无需转账") }
        items(suggestions) { t ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = !archived && !state.saving) { transfer(null, t) },
                verticalAlignment = Alignment.CenterVertically) {
                Text("${people.getValue(t.from).name} → ${people.getValue(t.to).name}", Modifier.weight(1f))
                Text("¥ ${Money.format(t.amount)}", style = MaterialTheme.typography.titleMedium)
                if (!archived) LedgerIcon("next", 18.dp)
            }
            HorizontalDivider()
        }
        item { Text("实际转账", Modifier.padding(top = 20.dp, bottom = 6.dp), style = MaterialTheme.typography.titleMedium) }
        if (bundle.transfers.isEmpty()) item { Text("暂无转账", style = MaterialTheme.typography.bodySmall) }
        items(bundle.transfers.sortedWith(compareByDescending<EventTransfer> { it.occurredOn }.thenBy { it.id }), key = { "transfer-${it.id}" }) { t ->
            LedgerLine("person", "${people.getValue(t.fromId).name} → ${people.getValue(t.toId).name}",
                "¥ ${Money.format(t.amountMinor)}", Modifier.testTag("transfer-${t.id}"), t.occurredOn, t.note) { transfer(t, null) }
        }
        item {
            var expanded by rememberSaveable { mutableStateOf(false) }
            Column {
                FieldRow("成员明细", if (expanded) "收起" else "展开", true) { expanded = !expanded }
                if (expanded) balances.forEach { b ->
                    Text(b.member.name, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleMedium)
                    Text("应承担 ¥ ${Money.format(b.share)} · 费用实付 ¥ ${Money.format(b.paid)}")
                    Text("已转出 ¥ ${Money.format(b.sent)} · 已收到 ¥ ${Money.format(b.received)}")
                    Text(if (b.balance == 0L) "无需转账" else "${if (b.balance > 0) "应收" else "应付"} ¥ ${Money.format(kotlin.math.abs(b.balance))}",
                        color = MaterialTheme.colorScheme.primary)
                    HorizontalDivider(Modifier.padding(top = 12.dp))
                }
            }
        }
    } else {
        if (bundle.expenses.isEmpty()) item { Text("暂无开支", Modifier.padding(vertical = 16.dp)) }
        bundle.expenses.sortedWith(compareByDescending<SharedExpense> { it.expense.occurredOn }.thenBy { it.expense.id }).groupBy { it.expense.occurredOn }.forEach { (date, rows) ->
            item { DayHeading(date) }
            items(rows, key = { it.expense.id }) { row ->
                val e = row.expense
                val mine = row.shares(bundle)[self.member.id]
                LedgerLine(e.categoryId, state.categories.find { it.id == e.categoryId }?.name.orEmpty(),
                    "¥ ${Money.format(e.rmbMinor)}", Modifier.testTag("public-expense-${e.id}"),
                    "${people.getValue(e.payerId).name}付 · ${row.participants.size} 人分摊",
                    listOfNotNull(if (e.currency == "CNY") null else "${e.currency} ${Money.format(e.originalMinor, MoneyCurrency.valueOf(e.currency).digits)}",
                        e.note.takeIf { it.isNotBlank() }).joinToString(" · "),
                    if (mine == null) "我未参与" else "我 ¥ ${Money.format(mine)}") { edit(row) }
            }
        }
        if (bundle.expenses.isNotEmpty()) item {
            val rows = bundle.expenses.map { row ->
                val e = row.expense; val c = state.categories.single { it.id == e.categoryId }
                LedgerRow(LedgerEntry(e.id, "expense", e.originalMinor, e.currency, e.rmbMinor, e.categoryId, e.eventId, e.occurredOn, e.note), c.name, state.categories.find { it.id == c.parentId }?.name, null)
            }
            var expanded by rememberSaveable { mutableStateOf(false) }
            Column {
                FieldRow("类别占比", if (expanded) "收起" else "", true) { expanded = !expanded }
                if (expanded) CategoryBreakdown(rows, state.categories, allowIncome = false, title = "事件类别占比")
            }
        }
    }
}

@Composable
fun PublicExpenseEditor(initial: EntryDraft, existing: SharedExpense?, bundle: PublicBundle, state: LedgerState,
    close: () -> Unit, save: (PublicDraft) -> Unit, delete: () -> Unit) {
    val archived = state.events.find { it.id == bundle.event.eventId }?.archived == true
    val canEdit = !state.saving && !archived
    var amount by rememberSaveable { mutableStateOf(initial.amount) }
    var currency by rememberSaveable { mutableStateOf(initial.currency) }
    var rmb by rememberSaveable { mutableStateOf(initial.rmb) }
    var category by rememberSaveable { mutableStateOf(initial.categoryId) }
    var date by rememberSaveable { mutableStateOf(initial.date) }
    var note by rememberSaveable { mutableStateOf(initial.note) }
    var payer by rememberSaveable { mutableStateOf(existing?.expense?.payerId ?: bundle.members.single { it.isSelf }.id) }
    var selected by rememberSaveable { mutableStateOf(existing?.participants?.map { it.memberId } ?: bundle.members.sortedBy { it.position }.map { it.id }) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val participants = bundle.members.filter { it.id in selected }.sortedBy { it.position }
    val preview = runCatching {
        val original = splitAmount(Money.parse(amount, MoneyCurrency.valueOf(currency).digits), participants)
        val yuan = splitAmount(if (currency == "CNY") Money.parse(amount) else Money.parse(rmb), participants)
        original to yuan
    }.getOrNull()
    val baseline by rememberSaveable(stateSaver = entryDraftSaver) { mutableStateOf(initial) }
    val initialPayer by rememberSaveable { mutableStateOf(payer) }
    val initialPeople by rememberSaveable { mutableStateOf(selected) }
    val draft = initial.copy(amount = amount, currency = currency, rmb = rmb, categoryId = category, date = date, note = note)
    val requestClose = rememberDiscardChanges(draft != baseline || payer != initialPayer || selected.toSet() != initialPeople.toSet() || (existing == null && amount.isNotBlank()), state.saving, close)
    val self = bundle.members.single { it.isSelf }
    val digits = MoneyCurrency.valueOf(currency).digits
    val members = bundle.members.sortedBy { it.position }
    val valid = participants.isNotEmpty()
    EditPage(if (existing == null) "记开支" else "编辑公共开支", requestClose, canEdit && valid, state.saving,
        save = { save(PublicDraft(draft.copy(kind = "expense", eventId = bundle.event.eventId), payer, selected.toSet())) },
        subtitle = state.events.find { it.id == bundle.event.eventId }?.name, saveText = "保存开支",
        error = if (valid) state.error else "至少选择一位参与者",
        footer = {
            val mine = preview?.second?.get(self.id)
            val original = preview?.first?.get(self.id)
            val excluded = self.id !in selected || (mine == 0L && original == 0L)
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.small)
                .testTag("personal-addition").padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(if (excluded) "不计入我的流水" else "计入我的流水", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(if (!valid || preview == null) "—" else "¥ ${Money.format(mine ?: 0L)}",
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                    if (currency != "CNY" && original != null) Text("$currency ${Money.format(original, digits)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }) {
        val prepareSelection = rememberPrepareSelection()
        if (archived) Text("事件已归档，请先取消归档")
        AmountFields(amount, currency, rmb, canEdit, true, existing == null && amount.isEmpty(),
            { amount = it }, { currency = it }, { rmb = it })
        FieldRow("分类", state.categories.find { it.id == category }?.name ?: "请选择", canEdit, icon = category) {
            prepareSelection(); picking = true
        }
        LedgerDateField("日期", date, canEdit) { date = it }
        ChoiceField("付款人", members.find { it.id == payer }?.name.orEmpty(), members.map { it.id to it.name }, canEdit) { payer = it }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("参与分摊", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            TextButton(onClick = { selected = members.map { it.id } }, enabled = canEdit) { Text("全选") }
        }
        members.forEach { m ->
            val checked = m.id in selected
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("participant-${m.id}")
                .ledgerFocus().toggleable(checked, canEdit, Role.Checkbox) { selected = if (it) selected + m.id else selected - m.id }
                .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked, null, enabled = canEdit)
                Text(m.name, Modifier.weight(1f).padding(horizontal = 12.dp))
                Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                    if (!checked) Text("未参与", style = MaterialTheme.typography.bodySmall)
                    else if (preview == null) Text("—")
                    else {
                        Text("¥ ${Money.format(preview.second.getValue(m.id))}")
                        if (currency != "CNY") Text("$currency ${Money.format(preview.first.getValue(m.id), digits)}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            HorizontalDivider()
        }
        if (preview != null && (preview.second.values.distinct().size > 1 || preview.first.values.distinct().size > 1))
            Text("尾差已分配", style = MaterialTheme.typography.bodySmall)
        NoteField(note, canEdit) { note = it }
        if (existing != null && !archived) TextButton(onClick = { confirming = true }, enabled = canEdit) {
            Text("删除公共开支", color = MaterialTheme.colorScheme.error)
        }
    }
    if (picking) CategoryPicker(state, category, initial.categoryId, { picking = false }) { category = it }
    if (confirming) AlertDialog(onDismissRequest = { if (!state.saving) confirming = false }, title = { Text("删除整笔公共开支？") }, text = { Text("将重新计算所有人的分摊，并移除对应的个人流水。") },
        confirmButton = { TextButton(enabled = canEdit, onClick = delete) { Text("确认删除") } }, dismissButton = { TextButton(enabled = canEdit, onClick = { confirming = false }) { Text("取消") } })
}

@Composable
fun PublicMembersDialog(bundle: PublicBundle, state: LedgerState, close: () -> Unit,
    save: (String?, String, () -> Unit) -> Unit, delete: (String) -> Unit) {
    val archived = state.events.find { it.id == bundle.event.eventId }?.archived == true
    val canEdit = !state.saving && !archived
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val requestClose = rememberDiscardChanges(name.isNotEmpty(), state.saving, close)
    EditPage("成员", requestClose, !state.saving, state.saving, error = state.error,
        saveText = if (archived) "完成" else if (editing == null) "添加" else "保存昵称", save = {
            if (archived) close() else save(editing, name) { name = ""; editing = null }
        }) {
        if (!archived) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text(if (editing == null) "同行者昵称" else "新昵称") },
                singleLine = true, enabled = canEdit)
            if (editing != null) TextButton(enabled = canEdit, onClick = { editing = null; name = "" }) { Text("取消改名") }
        }
        bundle.members.sortedBy { it.position }.forEach { m ->
            val expense = bundle.expenses.any { row -> row.expense.payerId == m.id || row.participants.any { it.memberId == m.id } }
            val transfer = bundle.transfers.any { it.fromId == m.id || it.toId == m.id }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(m.name, style = MaterialTheme.typography.titleMedium)
                    if (!m.isSelf && !archived && (expense || transfer)) {
                        Text(if (expense) "已有开支关联" else "已有转账关联", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (!m.isSelf && !archived) {
                    TextButton(enabled = canEdit, onClick = { editing = m.id; name = m.name }) { Text("改名") }
                    TextButton(enabled = canEdit && !expense && !transfer, onClick = { removing = m.id }) { Text("移除") }
                }
            }
            HorizontalDivider()
        }
    }
    removing?.let { id ->
        AlertDialog(onDismissRequest = { removing = null }, title = { Text("移除同行者？") },
            text = { Text(bundle.members.find { it.id == id }?.name.orEmpty()) },
            confirmButton = { TextButton(onClick = {
                delete(id)
                if (editing == id) { editing = null; name = "" }
                removing = null
            }) { Text("确认移除", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("取消") } })
    }
}
