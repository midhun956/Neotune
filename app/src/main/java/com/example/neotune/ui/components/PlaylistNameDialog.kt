package com.example.neotune.ui.components

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
fun PlaylistNameDialog(
    existingNames: Set<String>,
    initialName: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by rememberSaveable(initialName) { mutableStateOf(initialName.orEmpty()) }
    val name = input.trim()
    val duplicate = name != initialName && name in existingNames
    NeotuneDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialName == null) "New playlist" else "Rename playlist") },
        text = {
            OutlinedTextField(
                value = input, onValueChange = { input = it }, singleLine = true,
                label = { Text("Playlist name") }, isError = duplicate,
                supportingText = if (duplicate) ({ Text("A playlist with this name already exists.") }) else null
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotEmpty() && !duplicate && name != initialName,
                onClick = { onConfirm(name) }
            ) { Text(if (initialName == null) "Create" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
