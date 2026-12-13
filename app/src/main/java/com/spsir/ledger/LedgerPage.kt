package com.spsir.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun LedgerDock(tab: Int, saving: Boolean, action: String?, select: (Int) -> Unit, add: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    HorizontalDivider()
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        val stack = maxWidth / LocalDensity.current.fontScale < 283.dp
        val tabs = @Composable {
            Row(Modifier.fillMaxWidth()) {
                listOf("流水", "事件", "统计").forEachIndexed { i, title ->
                    val tint = if (tab == i) colors.primary else colors.onSurface
                    Column(Modifier.weight(1f).ledgerFocus().selectable(tab == i, !saving, Role.Tab) { select(i) }.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        LedgerIcon(listOf("ledger", "calendar", "stats")[i], tint = tint)
                        Text(title, style = MaterialTheme.typography.labelMedium, color = tint)
                    }
                }
            }
        }
        if (stack && action != null) Column {
            MainButton(action, !saving, Modifier.fillMaxWidth(), add)
            tabs()
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { tabs() }
            if (action != null) MainButton(action, !saving, action = add)
        }
    }
}

@Composable
fun MonthTitle(month: String, change: (String) -> Unit) {
    val value = YearMonth.parse(month)
    var open by rememberSaveable { mutableStateOf(false) }
    Row(Modifier.heightIn(min = 48.dp).ledgerFocus().clickable { open = true }, verticalAlignment = Alignment.CenterVertically) {
        Text("${value.year}年${value.monthValue}月", style = MaterialTheme.typography.headlineSmall)
        LedgerIcon("down", 18.dp)
    }
    if (open) {
        var year by rememberSaveable { mutableIntStateOf(value.year) }
        fun jump(date: YearMonth) { open = false; change(date.toString()) }
        AlertDialog(onDismissRequest = { open = false }, title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LedgerAction("back", "上一年", year > 1) { year-- }
                Text("${year}年", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                LedgerAction("next", "下一年", year < 9999) { year++ }
            }
        }, text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for (row in 0..3) Row {
                    for (col in 1..3) {
                        val date = YearMonth.of(year, row * 3 + col)
                        TextButton({ jump(date) }, Modifier.weight(1f), shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.textButtonColors(containerColor = if (date == value)
                                MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent)) {
                            Text("${date.monthValue}月")
                        }
                    }
                }
            }
        }, confirmButton = {
            TextButton({ jump(value.minusMonths(1)) }, enabled = value > YearMonth.of(1, 1)) { Text("上月") }
            TextButton({ jump(YearMonth.now()) }) { Text("本月") }
            TextButton({ jump(value.plusMonths(1)) }, enabled = value < YearMonth.of(9999, 12)) { Text("下月") }
        })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountHeader(rows: List<LedgerRow>, title: String, scope: @Composable (() -> Unit)? = null) {
    val totals = remember(rows) { incomeExpense(rows) }
    Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (scope != null) Box(Modifier.widthIn(max = 190.dp)) { scope() }
        }
        Column(Modifier.fillMaxWidth().testTag("total-$title").semantics(mergeDescendants = true) {}) {
            Text("¥ ${Money.format(totals.expense)}", style = MaterialTheme.typography.headlineLarge)
            if (scope != null) {
                FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text("收入 ¥ ${Money.format(totals.income)}")
                    Text("收支差额 ¥ ${Money.format(totals.net)}")
                }
                Text("计入统计 ${rows.size} 笔", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        }
        HorizontalDivider(Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayHeading(date: String, total: String = "") {
    val today = LocalDate.now()
    val day = LocalDate.parse(date)
    val label = when (day) {
        today -> "今天  "
        today.minusDays(1) -> "昨天  "
        else -> if (day.year == today.year) "" else "${day.year}年"
    }
    FlowRow(Modifier.fillMaxWidth().testTag("daily-$date").semantics(mergeDescendants = true) {}.padding(top = 14.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween) {
        Text("$label${day.monthValue}月${day.dayOfMonth}日", style = MaterialTheme.typography.titleMedium)
        if (total.isNotEmpty()) Text(total, style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerLine(icon: String, title: String, amount: String, modifier: Modifier = Modifier,
    detail: String? = null, note: String? = null, secondary: String? = null, excluded: Boolean = false,
    onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).ledgerFocus().clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        LedgerIcon(icon, 28.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(amount, style = MaterialTheme.typography.titleMedium)
            }
            if (!detail.isNullOrEmpty() || secondary != null) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(detail.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                if (secondary != null) Text(secondary, style = MaterialTheme.typography.bodySmall)
            }
            if (!note.isNullOrBlank()) Text(note, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (excluded) Text("不计入统计", style = MaterialTheme.typography.labelMedium, color = colors.primary)
        }
    }
    HorizontalDivider()
}

@Composable
fun EntryLine(row: LedgerRow, shared: Boolean = false, excluded: Boolean = false, dated: Boolean = false, click: () -> Unit) {
    val e = row.entry
    val detail = listOfNotNull(e.occurredOn.takeIf { dated }, row.groupName.takeUnless { shared }, row.eventName, "分摊".takeIf { shared })
    LedgerLine(e.categoryId, row.categoryName, "${if (e.kind == "expense") "−" else "+"} ¥ ${Money.format(e.rmbMinor)}",
        Modifier.testTag("entry-${e.id}"), detail.joinToString(" · "), e.note,
        if (e.currency != "CNY") "${e.currency} ${Money.format(e.originalMinor, MoneyCurrency.valueOf(e.currency).digits)}" else null,
        excluded, click)
}
