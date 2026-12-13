package com.spsir.ledger

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.edit

@Composable
fun rememberDarkAppearance(preferences: SharedPreferences): MutableState<Boolean> {
    val dark = remember(preferences) { mutableStateOf(preferences.getBoolean("dark", false)) }
    LaunchedEffect(dark.value) { preferences.edit { putBoolean("dark", dark.value) } }
    return dark
}

@Composable
fun AppearanceSettings(dark: Boolean, change: (Boolean) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("暗色主题", Modifier.weight(1f))
            Switch(dark, change, Modifier.testTag("dark-theme"))
        }
        HorizontalDivider()
    }
}
