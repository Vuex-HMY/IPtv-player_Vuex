package com.iptv.player.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

fun Context.activityOf(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/**
 * Terms of use. [readOnly] = opened from Settings (read only); acceptance is required on first launch.
 */
@Composable
fun TermsScreen(
    readOnly: Boolean,
    onAccept: () -> Unit,
    onClose: () -> Unit,
    onLangChange: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val lang = LocalLang.current
    var checked by rememberSaveable { mutableStateOf(false) }
    var langOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        if (!readOnly) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedButton(onClick = { langOpen = true }, modifier = Modifier.align(Alignment.CenterEnd)) {
                    Text(APP_LANGUAGES.firstOrNull { it.first == lang }?.second ?: lang)
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(
                    expanded = langOpen,
                    onDismissRequest = { langOpen = false },
                    modifier = Modifier.align(Alignment.CenterEnd),
                ) {
                    APP_LANGUAGES.forEach { (code, name) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = { onLangChange(code); langOpen = false },
                            trailingIcon = if (code == lang) {
                                { Icon(Icons.Filled.Check, contentDescription = null) }
                            } else null,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(t("terms_title"), style = MaterialTheme.typography.headlineSmall)
            Text(t("terms_intro"), style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider()
            for (i in 1..6) {
                val raw = t("terms_p$i")
                val idx = raw.indexOf('|')
                val title = if (idx >= 0) raw.substring(0, idx) else ""
                val body = if (idx >= 0) raw.substring(idx + 1) else raw
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (title.isNotEmpty()) {
                        Text("$i. $title", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Project of Vuexhmy", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }

        HorizontalDivider()
        Column(Modifier.padding(16.dp)) {
            if (readOnly) {
                Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text(t("close")) }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = checked, onCheckedChange = { checked = it })
                    Text(t("terms_check"), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = onAccept, enabled = checked, modifier = Modifier.fillMaxWidth()) {
                    Text(t("terms_accept"))
                }
                OutlinedButton(
                    onClick = { context.activityOf()?.finish() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(t("terms_decline")) }
            }
        }
    }
}
