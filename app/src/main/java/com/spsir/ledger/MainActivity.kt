package com.spsir.ledger

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.DKGRAY),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.DKGRAY),
        )
        setContent {
            val preferences = remember { getSharedPreferences("appearance", MODE_PRIVATE) }
            var dark by rememberDarkAppearance(preferences)
            SideEffect {
                val style = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.DKGRAY)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            LedgerTheme(dark = dark) {
                val vm: LedgerViewModel = viewModel()
                val state by vm.state.collectAsStateWithLifecycle()
                val updates: UpdateViewModel = viewModel()
                val updateState by updates.state.collectAsStateWithLifecycle()
                LaunchedEffect(updates) { updates.check() }
                LedgerScreen(state, vm::save, vm::createEvent, vm::delete, vm::clearError, vm::setCategoryHidden,
                    createPublic = vm::createPublic, savePublic = vm::savePublic, deletePublic = vm::deletePublic,
                    saveMember = vm::saveMember, deleteMember = vm::deleteMember, renameEvent = vm::renameEvent, archiveEvent = vm::archiveEvent,
                    saveTransfer = vm::saveTransfer, deleteTransfer = vm::deleteTransfer, onScopeChange = vm::setStatisticsScope, backupTools = {
                        AppearanceSettings(dark) { dark = it }
                        BackupTools(state, vm)
                        UpdateTools(updateState, updates::automatic) { updates.check(manual = true) }
                    })
                UpdatePrompt(updateState.available, updates::dismiss)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerScreen(
    state: LedgerState,
    onSave: (EntryDraft, () -> Unit) -> Unit = { _, done -> done() },
    onCreateEvent: (String, () -> Unit) -> Unit = { _, done -> done() },
    onDelete: (String, () -> Unit) -> Unit = { _, done -> done() },
    clearError: () -> Unit = {},
    setCategoryHidden: (String, Boolean) -> Unit = { _, _ -> },
    createPublic: (String, List<String>, () -> Unit) -> Unit = { _, _, done -> done() },
    savePublic: (PublicDraft, () -> Unit) -> Unit = { _, done -> done() },
    deletePublic: (String, String, () -> Unit) -> Unit = { _, _, done -> done() },
    saveMember: (String, String?, String, () -> Unit) -> Unit = { _, _, _, done -> done() },
    deleteMember: (String, String) -> Unit = { _, _ -> },
    backupTools: @Composable () -> Unit = {},
    renameEvent: (String, String, () -> Unit) -> Unit = { _, _, done -> done() },
    archiveEvent: (String, Boolean, Boolean, () -> Unit) -> Unit = { _, _, _, done -> done() },
    saveTransfer: (TransferDraft, Boolean, () -> Unit) -> Unit = { _, _, done -> done() },
    deleteTransfer: (String, String, () -> Unit) -> Unit = { _, _, done -> done() },
    onScopeChange: (StatisticsScope) -> Unit = {},
) {
    var categoryTools by rememberSaveable { mutableStateOf(false) }
    var scopeOpen by rememberSaveable { mutableStateOf(false) }
    val scope = state.statisticsScope
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var eventMenu by remember { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var archiving by rememberSaveable { mutableStateOf(false) }
    var sharingBill by rememberSaveable { mutableStateOf(false) }
    var transferOpen by rememberSaveable { mutableStateOf(false) }
    var transferEditing by rememberSaveable { mutableStateOf(false) }
    var transferInitial by rememberSaveable(stateSaver = transferDraftSaver) {
        mutableStateOf(TransferDraft(eventId = "", fromId = "", toId = ""))
    }
    var toolsOpen by rememberSaveable { mutableStateOf(false) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var filterOpen by rememberSaveable { mutableStateOf(false) }
    var criteria by rememberSaveable(stateSaver = listSaver(
        save = { listOf(it.query, it.start, it.end, it.kind, it.categoryId, it.eventId) },
        restore = { LedgerFilter(it[0], it[1], it[2], it[3], it[4], it[5]) },
    )) { mutableStateOf(LedgerFilter()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selectedEvent by rememberSaveable { mutableStateOf<String?>(null) }
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var initialEvent by rememberSaveable { mutableStateOf<String?>(null) }
    var creatingEvent by rememberSaveable { mutableStateOf(false) }
    var publicEventId by rememberSaveable { mutableStateOf<String?>(null) }
    var publicExpenseId by rememberSaveable { mutableStateOf<String?>(null) }
    var publicInitial by rememberSaveable(stateSaver = listSaver(
        save = { listOf(it.id, it.amount, it.currency, it.rmb, it.categoryId, it.eventId.orEmpty(), it.date, it.note) },
        restore = { EntryDraft(id = it[0], amount = it[1], currency = it[2], rmb = it[3], categoryId = it[4], eventId = it[5].ifEmpty { null }, date = it[6], note = it[7]) },
    )) { mutableStateOf(EntryDraft()) }
    var managingMembers by rememberSaveable { mutableStateOf(false) }
    var settlementTab by rememberSaveable(selectedEvent) { mutableStateOf(false) }
    val publicBundle = state.publicEvents.find { it.event.eventId == selectedEvent }
    fun startPublic(bundle: PublicBundle, row: SharedExpense? = null, carried: EntryDraft? = null) {
        clearError()
        publicEventId = bundle.event.eventId
        publicExpenseId = row?.expense?.id
        publicInitial = row?.expense?.let { e -> EntryDraft(e.id, "expense", Money.format(e.originalMinor, MoneyCurrency.valueOf(e.currency).digits), e.currency, Money.format(e.rmbMinor), e.categoryId, e.eventId, e.occurredOn, e.note) }
            ?: carried?.copy(eventId = bundle.event.eventId)
            ?: EntryDraft(eventId = bundle.event.eventId, categoryId = recentCategories(state).firstOrNull()?.id ?: visibleExpenseCategories(state).firstOrNull()?.id.orEmpty())
        editorOpen = false
    }
    val event = state.events.find { it.id == selectedEvent }
    val listedEvents = state.events.filter { it.archived == showArchived }
    val monthRows = remember(state.rows, month) { state.rows.filter { it.entry.occurredOn.startsWith(month) } }
    // Read the filter and the rows in the same composition before the lazy list builds its items.
    val filtering = searchActive
    val filter = criteria
    val displayRows = if (filtering) {
        remember(state.rows, state.categories, filter) { filterRows(state.rows, state.categories, filter) }
    } else monthRows
    val monthStatisticsRows = remember(monthRows, scope) { statisticsEventRows(monthRows, scope.mode, scope.eventId) }
    val displayStatisticsRows = remember(displayRows, scope) { statisticsEventRows(displayRows, scope.mode, scope.eventId) }
    val countedIds = remember(displayStatisticsRows) { displayStatisticsRows.map { it.entry.id }.toSet() }
    val rowsByEvent = remember(state.rows) { state.rows.groupBy { it.entry.eventId } }
    val eventRows = if (selectedEvent == null) emptyList() else rowsByEvent[selectedEvent].orEmpty()
    val publicBalances = remember(state.publicEvents) { state.publicEvents.associate { it.event.eventId to it.balances() } }
    val dailyRows = remember(displayRows) { displayRows.groupBy { it.entry.occurredOn }.toSortedMap(reverseOrder()) }
    val editorStates = rememberSaveableStateHolder()
    BackHandler(enabled = toolsOpen || (tab == 1 && selectedEvent != null) || tab != 0 || filtering) {
        if (!state.saving) {
            when {
                toolsOpen -> { if (categoryTools) categoryTools = false else toolsOpen = false; clearError() }
                tab == 1 && selectedEvent != null -> selectedEvent = null
                tab != 0 -> tab = 0
                filtering -> { searchActive = false; criteria = LedgerFilter() }
            }
        }
    }

    fun startEntry(row: LedgerRow? = null) {
        val source = state.publicEvents.firstOrNull { b -> b.expenses.any { it.expense.entryId == row?.entry?.id && row != null } }
        if (source != null) { startPublic(source, source.expenses.single { it.expense.entryId == row!!.entry.id }); return }
        if (row == null && tab == 1 && publicBundle != null) { startPublic(publicBundle); return }
        clearError()
        editingId = row?.entry?.id
        initialEvent = if (tab == 1) selectedEvent else null
        editorOpen = true
    }

    val sharedIds = remember(state.publicEvents) {
        state.publicEvents.flatMap { event -> event.expenses.mapNotNull { it.expense.entryId } }.toSet()
    }
    val detail = tab == 1 && event != null && !toolsOpen
    val ready = !state.loading && !state.saving
    val listKey = when {
        toolsOpen -> "tools-$categoryTools"
        detail -> "event-$selectedEvent-$settlementTab"
        else -> "other"
    }
    val monthlyList = rememberLazyListState()
    val searchList = rememberLazyListState()
    val statisticsList = rememberLazyListState()
    val periodStates = rememberSaveableStateHolder()
    val eventList = rememberLazyListState()
    val listState = when {
        !toolsOpen && tab == 0 -> if (filtering) searchList else monthlyList
        !toolsOpen && tab == 2 -> statisticsList
        !toolsOpen && tab == 1 && !detail -> eventList
        else -> key(listKey) { rememberLazyListState() }
    }
    val navigation = rememberCoroutineScope()
    fun beginTransfer(existing: EventTransfer?, suggestion: Settlement?) {
        val members = publicBundle?.members?.sortedBy { it.position } ?: return
        clearError()
        transferEditing = existing != null
        transferInitial = existing?.toDraft() ?: TransferDraft(eventId = publicBundle.event.eventId,
            fromId = suggestion?.from ?: members.first().id, toId = suggestion?.to ?: members.getOrNull(1)?.id.orEmpty(),
            amount = suggestion?.amount?.let { Money.format(it) }.orEmpty())
        transferOpen = true
    }

    val wide = LocalWindowInfo.current.containerSize.width >= with(LocalDensity.current) { 840.dp.roundToPx() }
    val editingPane = wide && (editorOpen || publicEventId != null || transferOpen || creatingEvent || filterOpen || managingMembers)
    val eventCatalog: LazyListScope.() -> Unit = {
        item {
            LedgerTabs(listOf("进行中", "已归档"), if (showArchived) 1 else 0) { showArchived = it == 1; selectedEvent = null }
            TextButton(onClick = { clearError(); creatingEvent = true }, enabled = ready) { Text("＋ 新建事件") }
        }
        if (listedEvents.isEmpty()) item { EmptyText(if (showArchived) "暂无已归档事件" else "暂无事件") }
        items(listedEvents, key = { it.id }) { item ->
            val rows = rowsByEvent[item.id].orEmpty()
            val shared = state.publicEvents.find { it.event.eventId == item.id }
            val balances = publicBalances[item.id].orEmpty()
            val total = if (shared != null) balances.fold(0L) { sum, b -> Math.addExact(sum, b.paid) } else expenseTotal(rows)
            LedgerLine(if (shared == null) "ledger" else "person", item.name, "¥ ${Money.format(total)}",
                modifier = if (item.id == selectedEvent) Modifier.background(MaterialTheme.colorScheme.primaryContainer) else Modifier,
                detail = if (shared == null) "个人 · ${rows.size} 笔" else "公共 · ${shared.members.size} 人 · ${shared.expenses.size} 笔",
                secondary = if (shared == null) null else "我 ¥ ${Money.format(balances.single { it.member.isSelf }.share)}") { selectedEvent = item.id }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxWidth(if (editingPane) .48f else 1f),
        topBar = {
            TopAppBar(colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background), title = {
                if (!toolsOpen && tab == 0 && !filtering) MonthTitle(month) { month = it; navigation.launch { monthlyList.scrollToItem(0) } }
                else Text(when {
                    toolsOpen -> if (categoryTools) "分类显示" else "账本工具"
                    detail -> event.name
                    tab == 0 -> "查找流水"
                    tab == 1 -> "事件"
                    else -> "统计"
                }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }, navigationIcon = {
                if (toolsOpen || detail || (tab == 0 && filtering)) LedgerAction("back", "返回", !state.saving) {
                    when {
                        toolsOpen && categoryTools -> categoryTools = false
                        toolsOpen -> toolsOpen = false
                        detail -> selectedEvent = null
                        else -> { searchActive = false; criteria = LedgerFilter() }
                    }
                    clearError()
                }
            }, actions = {
                    if (!toolsOpen && tab == 0) LedgerAction("search", "搜索与筛选", ready) { filterOpen = true }
                    if (detail) Box {
                        TextButton(enabled = !state.saving, onClick = { eventMenu = true }) { Text("更多") }
                        DropdownMenu(eventMenu, { eventMenu = false }) {
                            DropdownMenuItem(text = { Text("改名") }, onClick = { eventMenu = false; clearError(); renaming = true })
                            DropdownMenuItem(text = { Text(if (event.archived) "取消归档" else "归档") }, onClick = {
                                eventMenu = false; clearError()
                                if (event.archived) archiveEvent(event.id, false, false) {} else archiving = true
                            })
                        }
                    }
                    if (!toolsOpen) LedgerAction("settings", "工具", ready) { toolsOpen = true; clearError() }
                })
        },
        bottomBar = {
            val bar = if (wide && detail && !editingPane) {
                Modifier.fillMaxWidth().wrapContentWidth(Alignment.End).fillMaxWidth(.62f)
            } else Modifier
            if (!toolsOpen) Column(bar.navigationBarsPadding()) {
                when {
                    detail && publicBundle != null && settlementTab -> {
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton({ sharingBill = true }, Modifier.weight(1f).heightIn(min = 52.dp),
                                shape = MaterialTheme.shapes.small) { Text("分享账单") }
                            if (event?.archived == false) MainButton("记录转账", ready && publicBundle.members.size >= 2, Modifier.weight(1f)) {
                                beginTransfer(null, null)
                            }
                        }
                    }
                    detail -> if (event?.archived == false) MainButton(if (publicBundle == null) "＋ 记一笔" else "＋ 记开支",
                        ready, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) { startEntry() }
                    else -> LedgerDock(tab, state.saving, if (!state.loading && state.categories.isNotEmpty()) "＋ 记一笔" else null,
                        { tab = it }) { startEntry() }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding), horizontalArrangement = Arrangement.Center) {
            if (wide && detail && !editingPane) {
                LazyColumn(state = eventList, modifier = Modifier.fillMaxWidth(.38f),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp), content = eventCatalog)
                VerticalDivider()
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("ledger-list"),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            ) {
                if (!toolsOpen && tab == 1 && event?.archived == true) item { Text("已归档 · 取消归档后可编辑", style = MaterialTheme.typography.bodySmall) }
                if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                if (state.error != null && !editorOpen && !creatingEvent) item { ErrorText(state.error) }
                state.message?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.primary) } }
                if (toolsOpen) {
                    if (categoryTools) item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { CategoryManager(state, setCategoryHidden) } }
                    else {
                        item { FieldRow("分类显示", "", !state.saving) { categoryTools = true } }
                        item { backupTools() }
                    }
                }
                if (!toolsOpen && !state.loading) when (tab) {
                    0 -> {
                        if (filtering) {
                            item { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("筛选结果 · ${displayRows.size} 笔", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = { searchActive = false; criteria = LedgerFilter() }) { Text("清除筛选") }
                            } }
                            item { Text(listOfNotNull(
                                if (filter.start.isNotEmpty() || filter.end.isNotEmpty()) "${filter.start.ifEmpty { "不限" }} — ${filter.end.ifEmpty { "不限" }}" else null,
                                filter.query.takeIf { it.isNotBlank() }?.let { "备注：$it" },
                                if (filter.kind == "expense") "支出" else if (filter.kind == "income") "收入" else null,
                                state.categories.find { it.id == filter.categoryId }?.name,
                                if (filter.eventId == "none") "无事件" else state.events.find { it.id == filter.eventId }?.name,
                            ).joinToString(" · ").ifEmpty { "全部流水" }, style = MaterialTheme.typography.bodySmall) }
                        }
                        item {
                            AccountHeader(if (filtering) displayStatisticsRows else monthStatisticsRows, if (filtering) "筛选结果支出" else "本月支出") {
                                StatisticsScopeControl(scope, state.events, ready) { scopeOpen = true }
                            }
                            if (!filtering && displayRows.size != displayStatisticsRows.size) Text("本月流水 · ${displayRows.size} 笔", style = MaterialTheme.typography.bodySmall)
                        }
                        if (filtering) {
                            if (displayRows.isNotEmpty() && displayStatisticsRows.isEmpty()) item {
                                Text("当前结果未计入统计，可调整统计范围。", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (displayRows.isEmpty()) item { EmptyText(if (filtering) "无匹配流水" else "本月暂无流水") }
                        dailyRows.forEach { (date, rows) ->
                            item(key = "date-$date") { DayHeading(date, "${if (scope.mode != "all") "当日统计" else if (filtering) "筛选内" else ""}支出 ¥ ${Money.format(expenseTotal(rows.filter { it.entry.id in countedIds }))}") }
                            items(rows, key = { "entry-${it.entry.id}" }) { row -> EntryLine(row, row.entry.id in sharedIds, row.entry.id !in countedIds) { startEntry(row) } }
                        }
                        if (filtering) item {
                            var expanded by rememberSaveable { mutableStateOf(false) }
                            TextButton({ expanded = !expanded }) { Text("$month 月度汇总 ${if (expanded) "−" else "＋"}") }
                            if (expanded) AccountHeader(monthStatisticsRows, "本月支出") {
                                Text(scope.label(state.events), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    1 -> if (event == null) eventCatalog() else if (publicBundle != null) {
                        publicEventContent(publicBundle, publicBalances.getValue(publicBundle.event.eventId), state, settlementTab,
                            { settlementTab = it }, { clearError(); managingMembers = true }, ::beginTransfer) { startPublic(publicBundle, it) }
                    } else {
                        item { AccountHeader(eventRows, "事件累计支出") }
                        item { CategoryBreakdown(eventRows, state.categories, allowIncome = false) }
                        item { Text("事件流水", style = MaterialTheme.typography.titleMedium) }
                        if (eventRows.isEmpty()) item { EmptyText("暂无流水") }
                        items(eventRows, key = { it.entry.id }) { row -> EntryLine(row, dated = true) { startEntry(row) } }
                    }
                    2 -> {
                        item { periodStates.SaveableStateProvider("statistics") { StatisticsPanel(state.rows, state.categories, scope) {
                            StatisticsScopeControl(scope, state.events, !state.loading && !state.saving) { scopeOpen = true }
                        } } }
                    }
                }
            }
        }
    }

    if (scopeOpen && !state.loading && !state.saving) StatisticsScopeDialog(scope, state.events,
        state.publicEvents.map { it.event.eventId }.toSet(), { scopeOpen = false }, { onScopeChange(it); scopeOpen = false })

    if (event != null && !state.loading) {
        if (renaming) editorStates.SaveableStateProvider("rename-${event.id}") {
            RenameEventDialog(event, state,
                { renaming = false; editorStates.removeState("rename-${event.id}"); clearError() },
                { name -> renameEvent(event.id, name) { renaming = false; editorStates.removeState("rename-${event.id}") } })
        }
        if (archiving) AlertDialog(onDismissRequest = { if (!state.saving) archiving = false },
            title = { Text(if (publicBalances[event.id]?.any { it.balance != 0L } == true) "尚未结清，仍要归档？" else "归档事件？") },
            text = { Column { Text("归档后保留统计，编辑前需取消归档。"); state.error?.let { ErrorText(it) } } },
            confirmButton = { TextButton(enabled = !state.saving, onClick = { archiveEvent(event.id, true, true) { archiving = false } }) { Text("确认归档") } },
            dismissButton = { TextButton(enabled = !state.saving, onClick = { archiving = false }) { Text("取消") } })
        if (sharingBill && publicBundle != null) EventBillDialog(event, publicBundle, state.categories) { sharingBill = false }
    }
    val transferBundle = state.publicEvents.find { it.event.eventId == transferInitial.eventId }
    if (transferOpen && transferBundle != null && !state.loading) editorStates.SaveableStateProvider("transfer-${transferInitial.id}") {
        fun closeTransfer() { transferOpen = false; editorStates.removeState("transfer-${transferInitial.id}"); clearError() }
        TransferEditor(transferInitial, transferEditing, transferBundle, state,
            close = { if (!state.saving) closeTransfer() },
            save = { draft, confirmed -> saveTransfer(draft, confirmed) { closeTransfer() } },
            delete = { deleteTransfer(transferInitial.eventId, transferInitial.id) { closeTransfer() } })
    }
    if (filterOpen) FilterDialog(filter, state, { filterOpen = false }) {
        criteria = it
        searchActive = true
        navigation.launch { searchList.scrollToItem(0) }
    }
    if (editorOpen && !state.loading) editorStates.SaveableStateProvider("entry") {
        val existing = state.rows.find { it.entry.id == editingId }?.entry
        EntryEditor(
            initial = existing?.toDraft() ?: EntryDraft(eventId = initialEvent, categoryId = recentCategories(state).firstOrNull()?.id ?: visibleExpenseCategories(state).firstOrNull()?.id.orEmpty()),
            editing = editingId != null,
            state = state,
            dismiss = { if (!state.saving) { editorOpen = false; editorStates.removeState("entry"); clearError() } },
            save = { draft -> onSave(draft) { editorOpen = false; editorStates.removeState("entry") } },
            delete = { onDelete(it) { editorOpen = false; editorStates.removeState("entry") } },
            openPublic = { draft -> editorStates.removeState("entry"); startPublic(state.publicEvents.single { it.event.eventId == draft.eventId }, carried = draft) },
        )
    }
    val editingBundle = state.publicEvents.find { it.event.eventId == publicEventId }
    if (editingBundle != null && !state.loading) editorStates.SaveableStateProvider("public-${publicInitial.id}") {
        PublicExpenseEditor(publicInitial, editingBundle.expenses.find { it.expense.id == publicExpenseId }, editingBundle, state,
            close = { if (!state.saving) { publicEventId = null; editorStates.removeState("public-${publicInitial.id}"); clearError() } },
            save = { draft -> savePublic(draft) { publicEventId = null; editorStates.removeState("public-${publicInitial.id}") } },
            delete = { deletePublic(editingBundle.event.eventId, publicInitial.id) { publicEventId = null; editorStates.removeState("public-${publicInitial.id}") } })
    }
    if (managingMembers && publicBundle != null) PublicMembersDialog(publicBundle, state,
        { if (!state.saving) { managingMembers = false; clearError() } },
        { id, name, done -> saveMember(publicBundle.event.eventId, id, name, done) },
        { id -> deleteMember(publicBundle.event.eventId, id) })
    if (creatingEvent) {
        var shared by rememberSaveable { mutableStateOf(false) }
        var names by rememberSaveable { mutableStateOf(listOf<String>()) }
        var memberName by rememberSaveable { mutableStateOf("") }
        var memberError by rememberSaveable { mutableStateOf<String?>(null) }
        var name by rememberSaveable { mutableStateOf("") }
        val closeEvent = rememberDiscardChanges(name.isNotEmpty() || names.isNotEmpty() || memberName.isNotEmpty(), state.saving) {
            creatingEvent = false; clearError()
        }
        EditPage("新建事件", closeEvent, !state.saving, state.saving, saveText = "创建", error = state.error, save = {
            if (shared) createPublic(name, names + listOfNotNull(memberName.trim().takeIf { it.isNotEmpty() })) { creatingEvent = false }
            else onCreateEvent(name) { creatingEvent = false }
        }) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("事件名称") }, modifier = Modifier.fillMaxWidth(), singleLine = true, enabled = !state.saving)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!shared, { shared = false }, enabled = !state.saving, label = { Text("个人事件") })
                    FilterChip(shared, { shared = true }, enabled = !state.saving, label = { Text("公共事件") })
                }
                if (shared) {
                    Text("本机记录，多人分摊", style = MaterialTheme.typography.bodySmall)
                    Text("我")
                    names.forEach { n -> TextButton(enabled = !state.saving, onClick = { names = names - n }) { Text("$n ×") } }
                    OutlinedTextField(memberName, { memberName = it; memberError = null }, label = { Text("同行者昵称") }, enabled = !state.saving, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    TextButton(enabled = !state.saving, onClick = {
                        val n = memberName.trim()
                        if (n.length !in 1..20 || n == "我" || n in names) memberError = "昵称须为 1～20 字且不能重复"
                        else { names = names + n; memberName = ""; memberError = null }
                    }) { Text("添加同行者") }
                    memberError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        LedgerIcon("ledger", 32.dp, MaterialTheme.colorScheme.primary)
        Text(text, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

@Composable
fun ChoiceField(label: String, value: String, choices: List<Pair<String, String>>, enabled: Boolean = true, choose: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val prepareSelection = rememberPrepareSelection()
    Box {
        FieldRow(label, value, enabled, icon = when (label) {
            "付款人", "转出人", "收款人" -> "person"
            "关联事件" -> "calendar"
            else -> null
        }) { prepareSelection(); open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            choices.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { open = false; choose(id) })
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true, name = "空白账本", locale = "zh")
@Composable
fun EmptyLedgerPreview() {
    LedgerTheme { LedgerScreen(LedgerState(loading = false, categories = presetCategories())) }
}

@Preview(showBackground = true, showSystemUi = true, name = "示例流水（不写入数据库）", locale = "zh")
@Composable
fun PopulatedLedgerPreview() {
    val sample = LedgerEntry("preview", "expense", 12000, "NOK", 8100, "food.lunch", "trip", LocalDate.now().toString(), "旅行午餐")
    LedgerTheme {
        LedgerScreen(LedgerState(loading = false, categories = presetCategories(), events = listOf(LedgerEvent("trip", "北欧旅行")), rows = listOf(LedgerRow(sample, "午餐", "餐饮", "北欧旅行"))))
    }
}
