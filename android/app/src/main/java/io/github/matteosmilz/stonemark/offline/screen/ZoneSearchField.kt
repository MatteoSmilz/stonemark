package io.github.matteosmilz.stonemark.offline.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import io.github.matteosmilz.stonemark.catalog.Zone
import io.github.matteosmilz.stonemark.ui.theme.Spacing
import java.text.Normalizer

@Composable
fun ZoneSearchField(zones: List<Zone>, onPick: (Zone) -> Unit) {
    var query by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val wanted = plain(query)
    val results = if (wanted.length < MIN_LETTERS) {
        emptyList()
    } else {
        zones.filter { wanted in plain(it.name) }.sortedBy { plain(it.name).indexOf(wanted) }.take(MAX_RESULTS)
    }
    Surface(shape = MaterialTheme.shapes.medium, shadowElevation = 6.dp) {
        Column {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cerca un gruppo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            results.forEach { zone ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    zone.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            query = ""
                            focusManager.clearFocus()
                            onPick(zone)
                        }
                        .padding(horizontal = Spacing.m, vertical = Spacing.m),
                )
            }
        }
    }
}

private fun plain(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

private const val MIN_LETTERS = 2
private const val MAX_RESULTS = 5
