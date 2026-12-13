package com.spsir.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun Modifier.ledgerFocus(): Modifier {
    var focused by remember { mutableStateOf(false) }
    val ring = if (focused) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier
    return this.onFocusChanged { focused = it.isFocused }.then(ring)
}

@Composable
fun LedgerAction(icon: String, label: String, enabled: Boolean = true, action: () -> Unit) {
    IconButton(action, Modifier.ledgerFocus().semantics { contentDescription = label }, enabled = enabled) { LedgerIcon(icon) }
}

@Composable
fun MainButton(text: String, enabled: Boolean, modifier: Modifier = Modifier, action: () -> Unit) {
    Button(action, modifier.heightIn(min = 52.dp), enabled, shape = MaterialTheme.shapes.small,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant)) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun LedgerTabs(labels: List<String>, selected: Int, enabled: Boolean = true,
    tags: List<String> = emptyList(), choose: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        labels.forEachIndexed { index, title ->
            val active = index == selected
            val color = if (!enabled) colors.onSurfaceVariant else if (active) colors.primary else colors.onSurface
            Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 50.dp)
                .then(if (tags.isEmpty()) Modifier else Modifier.testTag(tags[index]))
                .ledgerFocus().selectable(active, enabled, Role.Tab) { choose(index) }, contentAlignment = Alignment.Center) {
                Text(title, Modifier.padding(vertical = 10.dp), color,
                    style = if (active) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                HorizontalDivider(Modifier.align(Alignment.BottomCenter), if (active) 2.dp else 1.dp,
                    if (active) color else colors.outlineVariant)
            }
        }
    }
}

@Composable
fun FieldRow(label: String, value: String, enabled: Boolean, modifier: Modifier = Modifier,
    icon: String? = null, click: () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp).ledgerFocus().clickable(enabled = enabled, role = Role.Button, onClick = click)
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (icon != null) LedgerIcon(icon, 21.dp)
        Text(label)
        Text(value, Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
        if (enabled) LedgerIcon("next", 16.dp)
    }
    HorizontalDivider()
}

@Composable
fun EditPage(title: String, dismiss: () -> Unit, enabled: Boolean, saving: Boolean,
    save: () -> Unit, subtitle: String? = null, saveText: String = "保存",
    error: String? = null, footer: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.background.luminance() > .5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                val bars = WindowCompat.getInsetsController(window, view)
                bars.isAppearanceLightStatusBars = light
                bars.isAppearanceLightNavigationBars = light
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
            val wide = maxWidth >= 840.dp
            Surface(Modifier.fillMaxHeight().fillMaxWidth(if (wide) .52f else 1f), color = MaterialTheme.colorScheme.background) {
                BoxWithConstraints(Modifier.systemBarsPadding().imePadding().padding(horizontal = 16.dp), contentAlignment = Alignment.TopCenter) {
                    val short = maxHeight / LocalDensity.current.fontScale < 340.dp
                    val scroll = rememberScrollState()
                    Column(Modifier.widthIn(max = 560.dp).fillMaxSize()
                        .then(if (short) Modifier.verticalScroll(scroll) else Modifier)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            LedgerAction("close", "取消", !saving, dismiss)
                            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Spacer(Modifier.width(48.dp))
                        }
                        Column(Modifier.fillMaxWidth().then(if (short) Modifier else Modifier.weight(1f).verticalScroll(scroll))
                            .padding(bottom = 12.dp)) {
                            if (subtitle != null) Text(subtitle, Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                color = MaterialTheme.colorScheme.primary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            content()
                        }
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            if (error != null) ErrorText(error)
                            footer()
                            MainButton(if (saving) "保存中…" else saveText, enabled, Modifier.fillMaxWidth().testTag("save-entry"), save)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AmountFields(amount: String, currency: String, rmb: String, enabled: Boolean, shared: Boolean, focus: Boolean,
    setAmount: (String) -> Unit, setCurrency: (String) -> Unit, setRmb: (String) -> Unit) {
    val cny = currency == "CNY"
    val label = if (shared) { if (cny) "项目总额" else "原币总额" }
        else if (cny) "金额（人民币）" else "原币金额（$currency）"
    var open by remember { mutableStateOf(false) }
    val prepare = rememberPrepareSelection()
    val request = remember { FocusRequester() }
    val colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent)
    val focusManager = LocalFocusManager.current
    val done = KeyboardActions(onDone = { focusManager.clearFocus() })
    var amountFocused by remember { mutableStateOf(false) }
    var rmbFocused by remember { mutableStateOf(false) }
    fun problem(value: String, digits: Int, focused: Boolean): String? {
        if (focused || value.isBlank()) return null
        return try { Money.parse(value, digits); null } catch (e: IllegalArgumentException) { e.message }
    }
    val amountError = problem(amount, MoneyCurrency.valueOf(currency).digits, amountFocused)
    val rmbError = problem(rmb, 2, rmbFocused)
    val keyboard = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    Column(Modifier.padding(vertical = 10.dp)) {
        Box {
            TextField(amount, setAmount, Modifier.fillMaxWidth().focusRequester(request).onFocusChanged { amountFocused = it.isFocused },
                isError = amountError != null, keyboardActions = done, enabled = enabled,
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                textStyle = MaterialTheme.typography.headlineLarge, keyboardOptions = keyboard, singleLine = true,
                prefix = { if (cny) Text("¥ ", style = MaterialTheme.typography.headlineLarge) },
                colors = colors, trailingIcon = {
                    TextButton(enabled = enabled, onClick = { prepare(); open = true }) {
                        Text(currency)
                        LedgerIcon("down", 16.dp)
                        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 360.dp)) {
                            MoneyCurrency.entries.forEach { c ->
                                DropdownMenuItem(text = { Text("${c.name} · ${c.label}") }, onClick = { setCurrency(c.name); open = false })
                            }
                        }
                    }
                })
        }
        if (amountError != null) ErrorText(amountError)
        if (!cny) TextField(rmb, setRmb, Modifier.fillMaxWidth().onFocusChanged { rmbFocused = it.isFocused },
            isError = rmbError != null, keyboardActions = done, enabled = enabled,
            label = { Text(if (shared) "人民币总额" else "人民币金额") }, prefix = { Text("¥ ") },
            textStyle = MaterialTheme.typography.headlineSmall, keyboardOptions = keyboard, singleLine = true, colors = colors)
        if (!cny && rmbError != null) ErrorText(rmbError)
    }
    var firstOpen by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        if (firstOpen && focus && enabled) request.requestFocus()
        firstOpen = false
    }
}

@Composable
fun NoteField(note: String, enabled: Boolean, change: (String) -> Unit) {
    TextField(note, change, Modifier.fillMaxWidth(), enabled = enabled, label = { Text("备注（可选）") }, maxLines = 3,
        leadingIcon = { LedgerIcon("note", 21.dp) }, colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent))
}

@Composable
fun CommonCategories(items: List<Category>, selected: String, enabled: Boolean, pick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
        val columns = if (maxWidth / scale >= 310.dp) 3 else if (maxWidth / scale >= 196.dp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.forEach { c ->
                        val active = selected == c.id
                        Column(Modifier.weight(1f).fillMaxHeight().clip(MaterialTheme.shapes.small)
                            .background(if (active) colors.primaryContainer else Color.Transparent)
                            .selectable(active, enabled, Role.RadioButton) { pick(c.id) }.padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                LedgerIcon(c.id, 28.dp, if (active) colors.primary else colors.onSurface)
                                if (active) Box(Modifier.align(Alignment.TopEnd).padding(end = 6.dp)) {
                                    LedgerIcon("check", 16.dp, colors.primary)
                                }
                            }
                            Text(c.name, color = if (active) colors.primary else colors.onSurface, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
