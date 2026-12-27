package com.example.neotune.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.neotune.LocalStorage
import java.util.Locale

fun chartCountryName(code: String): String =
    if (code == "ZZ") "Worldwide" else Locale.Builder().setRegion(code).build().displayCountry

@Composable
fun ChartCountryDialog(
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    var filter by rememberSaveable { mutableStateOf("") }
    val locale = Locale.getDefault()
    val countries = remember(locale) {
        LocalStorage.chartCountries
            .map { code -> code to chartCountryName(code) }
            .sortedWith(compareBy({ it.first != "ZZ" }, { it.second }))
    }
    NeotuneDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chart country") },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    singleLine = true,
                    label = { Text("Find a country") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                val matches = remember(countries, filter) {
                    val q = filter.trim()
                    if (q.isEmpty()) countries
                    else countries.filter { (code, name) ->
                        name.contains(q, true) || code.equals(q, true)
                    }
                }
                if (matches.isEmpty()) {
                    Text("No matching countries", Modifier.padding(vertical = 16.dp))
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(matches, key = { it.first }) { (code, name) ->
                        ListItem(
                            headlineContent = { Text(name) },
                            trailingContent = {
                                if (code == selected) Icon(Icons.Default.Check, "Selected")
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier.clickable { onSelect(code) },
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
