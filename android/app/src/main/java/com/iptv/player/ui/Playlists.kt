package com.iptv.player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.iptv.player.data.Playlist

/**
 * Wraps a text field's onValueChange: when several characters arrive at once (a pasted link),
 * the keyboard is closed automatically so the whole field stays visible.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun rememberPasteAwareChange(current: () -> String, onChange: (String) -> Unit): (String) -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return { new ->
        if (new.length - current().length > 1) {
            keyboard?.hide()
            focus.clearFocus()
        }
        onChange(new)
    }
}

/** Add / edit playlist dialog (name + M3U link). */
@Composable
fun PlaylistDialog(
    initial: Playlist?,
    onSave: (name: String, url: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var url by rememberSaveable { mutableStateOf(initial?.url ?: "") }
    var schemeError by rememberSaveable { mutableStateOf(false) }

    val onUrlChange = rememberPasteAwareChange({ url }) { url = it; schemeError = false }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t(if (initial == null) "add_playlist" else "edit_playlist")) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(t("playlist_name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = onUrlChange,
                    label = { Text(t("m3u_link")) },
                    placeholder = { Text("http://...") },
                    singleLine = true,
                    isError = schemeError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (schemeError) {
                    Text(
                        t("err_link_scheme"),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = url.isNotBlank(),
                onClick = {
                    val u = url.trim()
                    if (isHttpUrl(u)) onSave(name.trim(), u) else schemeError = true
                },
            ) { Text(t("save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("cancel")) } },
    )
}

fun isHttpUrl(u: String): Boolean =
    u.startsWith("http://", ignoreCase = true) || u.startsWith("https://", ignoreCase = true)

/** Quick playlist switcher dialog. */
@Composable
fun PlaylistSwitcherDialog(
    playlists: List<Playlist>,
    activeId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("switch_playlist")) },
        text = {
            Column {
                playlists.forEach { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(p.id) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = p.id == activeId, onClick = { onSelect(p.id) })
                        Text(p.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("close")) } },
    )
}
